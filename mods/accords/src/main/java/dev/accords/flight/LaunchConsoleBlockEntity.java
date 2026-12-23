package dev.accords.flight;

import dev.accords.AccordsConfig;
import dev.devce.rocketnautics.content.blocks.SputnikBlockEntity;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.simulated_team.simulated.content.blocks.physics_assembler.PhysicsAssemblerBlockEntity;
import dev.simulated_team.simulated.util.SimAssemblyHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class LaunchConsoleBlockEntity extends BlockEntity {

    enum State {IDLE, COUNTDOWN, READING_GROUND, SETTLING, FLYING, DOWN}

    private static final int REACH = 64, DEPTH = 160;
    private static final int[] COUNTDOWNS = {5, 10, 20, 0};

    /** One missile in reach: either still standing as blocks (its Sputnik's position) or already a ship. */
    private record Candidate(Missile.Parts parts, @Nullable BlockPos sputnik, @Nullable ServerSubLevel ship,
                             @Nullable PhysicsAssemblerBlockEntity assembler, Vec3 where, double distance) {

        String problem() {
            return this.parts.boosters.isEmpty() ? "no_booster" : this.parts.vectors.isEmpty() ? "no_vector"
                    : this.parts.burnSeconds() == 0 ? "no_coal" : this.parts.steeringFuel() == 0 ? "no_fuel" : "";
        }
    }

    private boolean hasTarget, groundTarget;
    private int targetX, targetY, targetZ;
    private int countdown = COUNTDOWNS[0];
    private int choice;

    private State state = State.IDLE;
    private int timer;
    private String message = "";
    private Missile missile;
    private UUID missileId;
    private Candidate launching;
    private final Set<UUID> readers = new HashSet<>();
    private List<Candidate> found = List.of();
    private long foundAt = -100;

    public LaunchConsoleBlockEntity(BlockPos pos, BlockState state) {
        super(FlightBlocks.LAUNCH_CONSOLE_BE.get(), pos, state);
    }

    private ServerLevel server() {
        return (ServerLevel) this.level;
    }

    // ---- what players and computers do with it

    void open(ServerPlayer player) {
        this.readers.add(player.getUUID());
        PacketDistributor.sendToPlayer(player, new ConsolePayloads.State(this.worldPosition, true, status()));
    }

    void act(ServerPlayer player, ConsolePayloads.Action action) {
        if (!this.readers.contains(player.getUUID())) {
            return; // Never opened it (a claim may have said no)
        }
        switch (action.what()) {
            case ConsolePayloads.CLOSE -> {
                this.readers.remove(player.getUUID());
                return;
            }
            case ConsolePayloads.TARGET -> setTarget(action.x(), action.hasY() ? action.y() : null, action.z());
            case ConsolePayloads.LAUNCH -> launch();
            case ConsolePayloads.ABORT -> abort();
            case ConsolePayloads.NEXT -> this.choice++;
            case ConsolePayloads.COUNTDOWN -> {
                int i = 0;
                while (i < COUNTDOWNS.length - 1 && COUNTDOWNS[i] != this.countdown) {
                    i++;
                }
                this.countdown = COUNTDOWNS[(i + 1) % COUNTDOWNS.length];
                setChanged();
            }
            default -> {
            }
        }
        PacketDistributor.sendToPlayer(player, new ConsolePayloads.State(this.worldPosition, false, status()));
    }

    void setTarget(int x, @Nullable Integer y, int z) {
        this.hasTarget = true;
        this.targetX = Mth.clamp(x, -29_000_000, 29_000_000);
        this.targetZ = Mth.clamp(z, -29_000_000, 29_000_000);
        this.groundTarget = y == null;
        this.targetY = y == null ? 0 : Mth.clamp(y, this.level.getMinBuildHeight(), this.level.getMaxBuildHeight() + 300);
        setChanged();
    }

    /** @return empty when the countdown started, else why not (a translation key ending) */
    String launch() {
        if (this.state != State.IDLE && this.state != State.DOWN) {
            return "busy";
        }
        this.foundAt = -100;
        Candidate c = chosen();
        String no = !AccordsConfig.MISSILES.get() ? "disabled" : !this.hasTarget ? "no_target" : c == null ? "no_missile" : c.problem();
        if (no.isEmpty() && Missiles.flying() >= AccordsConfig.MISSILES_AT_ONCE.get()) {
            no = "too_many";
        }
        this.message = no;
        if (no.isEmpty()) {
            this.launching = c;
            this.missile = null;
            this.missileId = null;
            this.state = State.COUNTDOWN;
            this.timer = this.countdown * 20;
            power(true);
        }
        return no;
    }

    boolean abort() {
        if (this.state != State.COUNTDOWN && this.state != State.READING_GROUND) {
            return false;
        }
        stop("aborted");
        return true;
    }

    private void stop(String why) {
        this.state = State.IDLE;
        this.message = why;
        this.launching = null;
        power(false);
    }

    // ---- launching

    void tick() {
        if (this.missile == null && this.missileId != null) {
            this.missile = Missiles.get(this.missileId); // After a restart, or when the chunk was unloaded meanwhile
            if (this.missile == null) {
                this.missileId = null;
            } else {
                this.state = State.FLYING;
            }
        }
        switch (this.state) {
            case COUNTDOWN -> {
                if (this.timer % 20 == 0 && this.timer > 0) {
                    beep(this.timer <= 60 ? 1.4F : 1F);
                }
                if (this.groundTarget) {
                    FlightLoader.peek(server(), this.targetX >> 4, this.targetZ >> 4);
                }
                if (this.timer-- <= 0) {
                    this.state = State.READING_GROUND;
                    this.timer = 600;
                }
            }
            case READING_GROUND -> {
                if (this.groundTarget) {
                    LevelChunk chunk = server().getChunkSource().getChunkNow(this.targetX >> 4, this.targetZ >> 4);
                    if (chunk == null) {
                        FlightLoader.peek(server(), this.targetX >> 4, this.targetZ >> 4);
                        if (this.timer-- <= 0) {
                            stop("no_ground");
                        }
                        return;
                    }
                    this.targetY = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, this.targetX & 15, this.targetZ & 15);
                }
                assemble();
            }
            case SETTLING -> {
                if (this.timer-- <= 0) {
                    ignite();
                }
            }
            case FLYING -> {
                if (this.missile == null) {
                    this.state = State.IDLE;
                    power(false);
                } else if (this.missile.over()) {
                    this.state = State.DOWN;
                    power(false);
                } else if (this.missile.phase > Missile.BOOST && this.missile.ticks > 100) {
                    power(false); // Out of the silo: the doors may close
                }
            }
            default -> {
            }
        }
    }

    private void assemble() {
        Candidate c = this.launching;
        if (c == null) {
            stop("no_missile");
            return;
        }
        if (c.ship() != null) {
            if (c.ship().isRemoved()) {
                stop("no_missile");
                return;
            }
        } else {
            if (!(this.level.getBlockEntity(c.sputnik()) instanceof SputnikBlockEntity)) {
                stop("no_missile");
                return;
            }
            Integer lid = obstacle(c.sputnik());
            if (lid != null) {
                stop("blocked");
                return;
            }
            ServerSubLevel ship = null;
            try {
                if (c.assembler() != null && !c.assembler().isRemoved()) {
                    c.assembler().assembleOrDisassemble();
                } else {
                    SimAssemblyHelper.assembleFromSingleBlock(this.level, c.sputnik(), c.sputnik(), true, true);
                }
                ship = shipAt(Vec3.atCenterOf(c.sputnik()));
            } catch (Exception e) {
                dev.accords.Accords.LOG.info("Missile at {} did not assemble: {}", c.sputnik(), e.toString());
            }
            if (ship == null || !Missile.parts(ship).complete()) {
                stop("not_assembled");
                return;
            }
            leavePad(ship, c.sputnik());
            this.launching = new Candidate(c.parts(), null, ship, null, c.where(), c.distance());
        }
        FlightLoader.follow(this.launching.ship(), 60);
        this.state = State.SETTLING;
        this.timer = 20;
    }

    /** Slime blocks also grab the pad they stand on. Whatever is lower than the engines goes back to where it was. */
    private void leavePad(ServerSubLevel ship, BlockPos sputnik) {
        Missile.Parts parts = Missile.parts(ship);
        int engines = Integer.MAX_VALUE;
        for (BlockEntity e : parts.boosters) {
            engines = Math.min(engines, e.getBlockPos().getY());
        }
        for (BlockEntity e : parts.vectors) {
            engines = Math.min(engines, e.getBlockPos().getY());
        }
        BlockPos back = sputnik.subtract(parts.sputnik.getBlockPos());
        var box = ship.getPlot().getBoundingBox();
        List<BlockPos> pad = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), engines - 1, box.maxZ())) {
            if (!this.level.getBlockState(p).isAir() && this.level.getBlockEntity(p) == null) {
                pad.add(p.immutable());
            }
        }
        for (BlockPos p : pad) {
            BlockState state = this.level.getBlockState(p);
            this.level.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            BlockPos home = p.offset(back);
            if (this.level.getBlockState(home).canBeReplaced()) {
                this.level.setBlock(home, state, Block.UPDATE_ALL);
            }
        }
    }

    private void ignite() {
        ServerSubLevel ship = this.launching.ship();
        this.launching = null;
        if (ship.isRemoved()) {
            stop("no_missile");
            return;
        }
        Missile m = new Missile(ship.getUniqueId());
        m.target.set(this.targetX + 0.5, this.targetY, this.targetZ + 0.5);
        Vector3d p = ship.logicalPose().position();
        m.clear = Math.max(40, surface(BlockPos.containing(p.x, p.y, p.z), 10) - p.y + 16);
        Missiles.launch(ship, m);
        this.missile = m;
        this.missileId = ship.getUniqueId();
        this.state = State.FLYING;
        setChanged();
    }

    /** The highest ground around the missile: it must be above that before it turns. */
    private int surface(BlockPos at, int radius) {
        int top = this.level.getMinBuildHeight();
        for (int x = -radius; x <= radius; x += 5) {
            for (int z = -radius; z <= radius; z += 5) {
                top = Math.max(top, this.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX() + x, at.getZ() + z));
            }
        }
        return top;
    }

    /** Looks up from the missile: its own blocks first, then air, and after that nothing may be in the way. */
    @Nullable
    private Integer obstacle(BlockPos sputnik) {
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                boolean outside = false;
                int top = this.level.getHeight(Heightmap.Types.MOTION_BLOCKING, sputnik.getX() + x, sputnik.getZ() + z);
                for (int y = sputnik.getY(); y < top; y++) {
                    BlockPos p = new BlockPos(sputnik.getX() + x, y, sputnik.getZ() + z);
                    boolean solid = !this.level.getBlockState(p).getCollisionShape(this.level, p).isEmpty();
                    if (!solid) {
                        outside = true;
                    } else if (outside) {
                        return y;
                    }
                }
            }
        }
        return null;
    }

    @Nullable
    private ServerSubLevel shipAt(Vec3 where) {
        for (SubLevel s : SubLevelContainer.getContainer(server()).getAllSubLevels()) {
            if (s instanceof ServerSubLevel ship && !ship.isRemoved()) {
                Missile.Parts parts = Missile.parts(ship);
                if (parts.sputnik != null && ship.logicalPose().transformPosition(Vec3.atCenterOf(parts.sputnik.getBlockPos())).distanceTo(where) < 3) {
                    return ship;
                }
            }
        }
        return null;
    }

    private void power(boolean on) {
        BlockState s = getBlockState();
        if (s.getValue(LaunchConsoleBlock.POWERED) != on) {
            this.level.setBlock(this.worldPosition, s.setValue(LaunchConsoleBlock.POWERED, on), Block.UPDATE_ALL);
        }
    }

    private void beep(float pitch) {
        this.level.playSound(null, this.worldPosition, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 1.5F, pitch);
        if (this.launching != null) {
            Vec3 w = this.launching.where();
            this.level.playSound(null, w.x, w.y, w.z, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 3F, pitch);
        }
    }

    // ---- finding missiles

    @Nullable
    private Candidate chosen() {
        if (this.level.getGameTime() - this.foundAt >= 20) {
            this.foundAt = this.level.getGameTime();
            this.found = search();
        }
        return this.found.isEmpty() ? null : this.found.get(Math.floorMod(this.choice, this.found.size()));
    }

    private List<Candidate> search() {
        ServerLevel level = server();
        Vec3 here = Sable.HELPER.projectOutOfSubLevel(level, Vec3.atCenterOf(this.worldPosition));
        List<BlockEntity> near = new ArrayList<>();
        int cx = Mth.floor(here.x) >> 4, cz = Mth.floor(here.z) >> 4, r = (REACH >> 4) + 1;
        for (int x = cx - r; x <= cx + r; x++) {
            for (int z = cz - r; z <= cz + r; z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk != null) {
                    near.addAll(chunk.getBlockEntities().values());
                }
            }
        }
        List<Candidate> all = new ArrayList<>();
        for (BlockEntity be : near) {
            if (be instanceof SputnikBlockEntity) {
                BlockPos s = be.getBlockPos();
                Vec3 w = Vec3.atCenterOf(s);
                if (Math.hypot(w.x - here.x, w.z - here.z) > REACH || Math.abs(w.y - here.y) > DEPTH) {
                    continue;
                }
                Missile.Parts parts = new Missile.Parts();
                PhysicsAssemblerBlockEntity assembler = null;
                for (BlockEntity other : near) {
                    BlockPos p = other.getBlockPos();
                    if (Math.abs(p.getX() - s.getX()) <= 4 && Math.abs(p.getZ() - s.getZ()) <= 4 && p.getY() <= s.getY() + 8 && p.getY() >= s.getY() - 48) {
                        if (other instanceof PhysicsAssemblerBlockEntity a) {
                            assembler = a;
                        } else if (!(other instanceof SputnikBlockEntity) || other == be) {
                            parts.add(other);
                        }
                    }
                }
                if (!parts.boosters.isEmpty() || !parts.vectors.isEmpty()) {
                    all.add(new Candidate(parts, s, null, assembler, w, w.distanceTo(here)));
                }
            }
        }
        for (SubLevel sub : SubLevelContainer.getContainer(level).getAllSubLevels()) {
            if (sub instanceof ServerSubLevel ship && !ship.isRemoved() && !Missiles.isFlying(ship.getUniqueId())) {
                Vector3d p = ship.logicalPose().position();
                Vec3 w = new Vec3(p.x, p.y, p.z);
                if (Math.hypot(w.x - here.x, w.z - here.z) <= REACH && Math.abs(w.y - here.y) <= DEPTH) {
                    Missile.Parts parts = Missile.parts(ship);
                    if (parts.complete()) {
                        all.add(new Candidate(parts, null, ship, null, w, w.distanceTo(here)));
                    }
                }
            }
        }
        // Complete ones first, then the nearest
        all.sort(Comparator.comparing((Candidate c) -> !c.problem().isEmpty()).thenComparingDouble(Candidate::distance));
        return all;
    }

    // ---- what the screen and computers get to see

    CompoundTag status() {
        CompoundTag t = new CompoundTag();
        t.putBoolean("hasTarget", this.hasTarget);
        t.putInt("x", this.targetX);
        t.putInt("y", this.targetY);
        t.putInt("z", this.targetZ);
        t.putBoolean("ground", this.groundTarget);
        t.putInt("countdown", this.countdown);
        t.putString("state", this.state.name().toLowerCase(java.util.Locale.ROOT));
        t.putInt("timer", Mth.ceil(Math.max(0, this.timer) / 20F));
        t.putString("message", this.message);
        if (this.state == State.IDLE || this.state == State.DOWN) {
            Candidate c = chosen();
            t.putInt("missiles", this.found.size());
            if (c != null) {
                t.putInt("index", Math.floorMod(this.choice, this.found.size()) + 1);
                t.putString("problem", c.problem());
                t.putInt("away", Mth.floor(c.distance()));
                t.putInt("missileX", Mth.floor(c.where().x));
                t.putInt("missileY", Mth.floor(c.where().y));
                t.putInt("missileZ", Mth.floor(c.where().z));
                t.putInt("burn", c.parts().burnSeconds());
                t.putInt("fuel", c.parts().steeringFuel());
                t.putInt("steer", c.parts().steeringSeconds());
                t.putInt("range", c.parts().range());
                t.putInt("distance", Mth.floor(Math.hypot(c.where().x - this.targetX, c.where().z - this.targetZ)));
            }
        }
        if (this.missile != null) {
            t.putInt("phase", this.missile.phase);
            t.putInt("toGo", Mth.floor(this.missile.distance));
            t.putInt("speed", Mth.floor(this.missile.speed));
            t.putInt("total", Mth.floor(this.missile.start.distance(this.missile.target)));
            t.putInt("atX", Mth.floor(this.missile.position.x));
            t.putInt("atY", Mth.floor(this.missile.position.y));
            t.putInt("atZ", Mth.floor(this.missile.position.z));
            t.putInt("fuel", this.missile.fuelLeft());
            t.putInt("seconds", this.missile.ticks / 20);
        }
        return t;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.saveAdditional(tag, lookup);
        if (this.hasTarget) {
            tag.putIntArray("target", new int[]{this.targetX, this.targetY, this.targetZ});
            tag.putBoolean("ground", this.groundTarget);
        }
        tag.putInt("countdown", this.countdown);
        if (this.missileId != null && this.state == State.FLYING) {
            tag.putUUID("missile", this.missileId);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.loadAdditional(tag, lookup);
        int[] t = tag.getIntArray("target");
        this.hasTarget = t.length == 3;
        if (this.hasTarget) {
            this.targetX = t[0];
            this.targetY = t[1];
            this.targetZ = t[2];
            this.groundTarget = tag.getBoolean("ground");
        }
        this.countdown = tag.contains("countdown") ? tag.getInt("countdown") : COUNTDOWNS[0];
        this.missileId = tag.hasUUID("missile") ? tag.getUUID("missile") : null;
    }
}
