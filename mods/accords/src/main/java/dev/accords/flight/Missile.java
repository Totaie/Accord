package dev.accords.flight;

import dev.devce.rocketnautics.content.blocks.BoosterThrusterBlockEntity;
import dev.devce.rocketnautics.content.blocks.RocketThrusterBlockEntity;
import dev.devce.rocketnautics.content.blocks.SputnikBlockEntity;
import dev.devce.rocketnautics.content.blocks.VectorThrusterBlockEntity;
import dev.ryanhcode.sable.api.physics.mass.MassData;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Flies one missile to its target: straight up out of the silo, across at cruise height, then a dive that is worked out so
 * that a steady push lands on the target. A missile is any physics ship that points up and has a Sputnik (its brain), at
 * least one Booster Thruster (solid fuel, cannot be switched off) and at least one Vector Thruster (steers).
 */
final class Missile {

    static final int BOOST = 1, CRUISE = 2, DIVE = 3, IMPACT = 4, LOST = 5;

    /** Real push of a booster set to 1000 N, measured in flight. */
    private static final double PUSH = 0.885;
    private static final double CRUISE_HEIGHT = 200;
    private static final double DEAD_ZONE = 0.05, IDLE_POWER = 0.1, STEER = 6, DAMP = 4;
    /** Turning resistance divided by lever arm of the missile that the steering was tuned with. */
    private static final double REFERENCE = 190;

    final UUID id;
    final Vector3d target = new Vector3d();
    final Vector3d start = new Vector3d();
    final Vector3d position = new Vector3d();
    /** How far to climb before turning: more than the depth of the silo. */
    double clear = 40;
    int phase = BOOST;
    double distance, speed;
    int ticks;

    private final Vector3d lastVelocity = new Vector3d(), lastNose = new Vector3d(0, 1, 0), drag = new Vector3d();
    /** Ticks until the measured speed can be trusted: the first difference after a start or a pause means nothing. */
    private int fresh = 2;
    private List<BoosterThrusterBlockEntity> boosters;
    private List<VectorThrusterBlockEntity> vectors;
    private double steering = 1000;

    Missile(UUID id) {
        this.id = id;
    }

    /** What is built into a ship. */
    static Parts parts(ServerSubLevel ship) {
        Parts parts = new Parts();
        for (PlotChunkHolder chunk : ship.getPlot().getLoadedChunks()) {
            for (BlockEntity be : chunk.getChunk().getBlockEntities().values()) {
                parts.add(be);
            }
        }
        return parts;
    }

    static final class Parts {
        SputnikBlockEntity sputnik;
        final List<BoosterThrusterBlockEntity> boosters = new ArrayList<>();
        final List<VectorThrusterBlockEntity> vectors = new ArrayList<>();

        void add(BlockEntity be) {
            if (be instanceof SputnikBlockEntity s) {
                this.sputnik = s;
            } else if (be instanceof BoosterThrusterBlockEntity b && b.getThrustDirection() == Direction.DOWN) {
                this.boosters.add(b);
            } else if (be instanceof VectorThrusterBlockEntity v && v.getThrustDirection() == Direction.DOWN) {
                this.vectors.add(v);
            }
        }

        boolean complete() {
            return this.sputnik != null && !this.boosters.isEmpty() && !this.vectors.isEmpty();
        }

        /** Coal blocks behind the boosters: each booster burns one per ten seconds. */
        int burnSeconds() {
            if (this.boosters.isEmpty()) {
                return 0;
            }
            java.util.Set<BlockPos> coal = new java.util.HashSet<>();
            for (BoosterThrusterBlockEntity b : this.boosters) {
                for (int up = 1; up <= 64; up++) {
                    boolean any = false;
                    for (BlockPos p : BlockPos.betweenClosed(b.getBlockPos().offset(-1, up, -1), b.getBlockPos().offset(1, up, 1))) {
                        if (b.getLevel().getBlockState(p).is(net.minecraft.world.level.block.Blocks.COAL_BLOCK)) {
                            coal.add(p.immutable());
                            any = true;
                        }
                    }
                    if (!any) {
                        break;
                    }
                }
            }
            return coal.size() * 10 / this.boosters.size();
        }

        /** How long the steering lasts. Better fuel burns slower, and after it is gone the missile stays on course for a while. */
        int steeringSeconds() {
            double least = Double.MAX_VALUE;
            for (RocketThrusterBlockEntity v : this.vectors) {
                String fuel = net.minecraft.core.registries.BuiltInRegistries.FLUID.getKey(v.fuelTank.getFluid().getFluid()).getPath();
                double use = fuel.contains("kerosene") ? 0.5 : fuel.contains("diesel") || fuel.contains("fuel_oil") || fuel.contains("lpg") ? 0.7
                        : fuel.contains("gasoline") || fuel.contains("petrol") ? 0.8 : 1;
                least = Math.min(least, v.fuelTank.getFluidAmount() / 75.0 / use);
            }
            return this.vectors.isEmpty() ? 0 : (int) least;
        }

        /** Roughly how far it gets, from test flights with the usual missile (1,500 blocks with six coal blocks and lava). */
        int range() {
            return (int) Math.max(0, (Math.min(burnSeconds(), steeringSeconds() + 6) - 7.5) * 125) / 50 * 50;
        }

        /** The emptiest steering tank, in mB. */
        int steeringFuel() {
            int least = Integer.MAX_VALUE;
            for (RocketThrusterBlockEntity v : this.vectors) {
                least = Math.min(least, v.fuelTank.getFluidAmount());
            }
            return this.vectors.isEmpty() ? 0 : least;
        }
    }

    /** Steering fuel left in the emptiest tank, in mB. */
    int fuelLeft() {
        Parts p = new Parts();
        if (this.vectors != null) {
            p.vectors.addAll(this.vectors);
        }
        return p.steeringFuel();
    }

    boolean over() {
        return this.phase >= IMPACT;
    }

    void ignite(ServerSubLevel ship) {
        Pose3dc pose = ship.logicalPose();
        this.start.set(pose.position());
        this.position.set(pose.position());
        findEngines(ship);
        MassData mass = ship.getMassTracker();
        if (mass != null && !this.vectors.isEmpty()) {
            // A longer or heavier missile needs more push from the side to turn just as fast.
            double turning = Math.max(mass.getInertiaTensor().m00(), mass.getInertiaTensor().m22());
            double arm = Math.max(1, mass.getCenterOfMass().y() - this.vectors.getFirst().getBlockPos().getY());
            this.steering = Integer.getInteger("accords.steering", (int) Mth.clamp(1000 * turning / arm / REFERENCE, 400, 1000 * this.vectors.size()));
            dev.accords.Accords.LOG.info("Missile {}: mass {}, turning {}, arm {}, steering {}", this.id, mass.getMass(), turning, arm, this.steering);
        }
        for (BoosterThrusterBlockEntity b : this.boosters) {
            b.setActive(true);
        }
    }

    private void findEngines(ServerSubLevel ship) {
        Parts parts = parts(ship);
        this.boosters = parts.boosters;
        this.vectors = parts.vectors;
    }

    void tick(ServerSubLevel ship) {
        this.ticks++;
        if (this.boosters == null || this.vectors.isEmpty() || this.vectors.getFirst().isRemoved()) {
            findEngines(ship);
        }
        Pose3dc pose = ship.logicalPose();
        MassData massData = ship.getMassTracker();
        double mass = massData == null ? 0 : massData.getMass();
        if (mass <= 0) {
            return;
        }
        Vector3d v = new Vector3d(pose.position()).sub(this.position).mul(20);
        this.position.set(pose.position());
        this.speed = v.length();
        Vector3d jump = new Vector3d(v).sub(this.lastVelocity);
        if (this.fresh == 0 && this.ticks > 20 && Math.abs(jump.x) + Math.abs(jump.y) + Math.abs(jump.z) > 25) {
            this.phase = IMPACT;
            return;
        }

        if (this.position.y < ship.getLevel().getMinBuildHeight() - 40) {
            this.phase = LOST;
            return;
        }

        Vector3d nose = pose.orientation().transform(new Vector3d(0, 1, 0));
        Vector3d ax = pose.orientation().transform(new Vector3d(1, 0, 0));
        Vector3d az = pose.orientation().transform(new Vector3d(0, 0, 1));
        double gravity = -DimensionPhysicsData.getGravity(ship.getLevel(), pose.position()).y;

        Vector3d to = new Vector3d(this.target).sub(this.position);
        double flat = Math.sqrt(to.x * to.x + to.z * to.z);
        this.distance = to.length();
        if (this.phase == BOOST && this.position.y > this.start.y + this.clear) {
            this.phase = CRUISE;
        }

        // Wind and air drag, measured: what the speed really does minus what engines and gravity should do.
        double push = 0;
        for (BoosterThrusterBlockEntity b : this.boosters) {
            push += b.getThrustPower().getValue() * 50 * PUSH;
        }
        double t0 = (push + this.steering * IDLE_POWER) / mass;
        if (this.fresh == 0) {
            Vector3d seen = jump.mul(20, new Vector3d()).sub(nose.x * t0, nose.y * t0 - gravity, nose.z * t0);
            this.drag.lerp(seen, 0.12);
        }
        this.lastVelocity.set(v);
        this.fresh = Math.max(0, this.fresh - 1);

        if (this.phase == CRUISE && this.position.y > this.target.y + CRUISE_HEIGHT * 0.6 && flat < 6 * this.speed
                && steady(t0 * 0.9, to, v, gravity).y <= 0) {
            this.phase = DIVE;
        }

        Vector3d want = new Vector3d(0, 1, 0);
        if (this.phase == BOOST) {
            // In the shaft: stay exactly above the pad.
            want.x = Mth.clamp((this.start.x - this.position.x) * 0.05 - v.x * 0.08, -0.15, 0.15);
            want.z = Mth.clamp((this.start.z - this.position.z) * 0.05 - v.z * 0.08, -0.15, 0.15);
        } else if (this.phase == CRUISE) {
            double height = Math.max(this.start.y, this.target.y) + CRUISE_HEIGHT, k = flat > 1 ? 1 / flat : 0;
            Vector3d way = new Vector3d(to.x * k, Mth.clamp((height - this.position.y) / 80, -0.6, 1.2), to.z * k).normalize()
                    .mul(Math.max(60, this.speed + 15));
            want.set(way.sub(v).mul(0.8)).add(0, gravity, 0).normalize();
        } else {
            want.set(steady(t0, to, v, gravity)).normalize();
        }

        // Turn: the axis from the nose to the wanted direction, minus the spin it already has.
        Vector3d error = nose.cross(want, new Vector3d());
        if (nose.dot(want) < 0) {
            error.div(error.length() + 1e-6); // pointing away: turn as hard as possible
        }
        Vector3d spin = nose.cross(new Vector3d(nose).sub(this.lastNose).mul(20), new Vector3d());
        this.lastNose.set(nose);
        Vector3d turn = error.mul(STEER).sub(spin.mul(DAMP));
        double gx = -turn.dot(az), gz = turn.dot(ax);
        // Saves fuel: swing the nozzle all the way first, and only then add power.
        double need = Math.min(1, Math.max(Math.abs(gx), Math.abs(gz)));
        double power = need < DEAD_ZONE ? 0 : Math.max(IDLE_POWER, need);
        double nozzle = Math.max(power, IDLE_POWER);
        for (VectorThrusterBlockEntity engine : this.vectors) {
            if (!engine.isRemoved()) {
                engine.setComputerGimbal((float) Mth.clamp(gx / nozzle, -1, 1), 0, (float) Mth.clamp(gz / nozzle, -1, 1));
                engine.writeValue("thrust", this.steering * power / this.vectors.size());
            }
        }
        if (this.ticks < 5) {
            for (BoosterThrusterBlockEntity b : this.boosters) {
                b.setActive(true);
            }
        }
    }

    /** The push (acceleration) that, held steadily, arrives exactly at the target in the shortest time the engines can do. */
    private Vector3d steady(double available, Vector3d to, Vector3d v, double gravity) {
        Vector3d a = new Vector3d();
        for (double t = 0.15; t < 40; t += t < 3 ? 0.05 : 0.2) {
            double q = 2 / (t * t);
            a.set(q * (to.x - v.x * t) - this.drag.x, q * (to.y - v.y * t) + gravity - this.drag.y, q * (to.z - v.z * t) - this.drag.z);
            if (a.lengthSquared() <= available * available) {
                break;
            }
        }
        return a;
    }

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putInt("phase", this.phase);
        t.putInt("ticks", this.ticks);
        t.putDouble("clear", this.clear);
        t.putDouble("steering", this.steering);
        put(t, "target", this.target);
        put(t, "start", this.start);
        put(t, "position", this.position);
        put(t, "drag", this.drag);
        return t;
    }

    static Missile load(UUID id, CompoundTag t) {
        Missile m = new Missile(id);
        m.phase = t.getInt("phase");
        m.ticks = Math.max(5, t.getInt("ticks"));
        m.clear = t.getDouble("clear");
        m.steering = t.getDouble("steering");
        get(t, "target", m.target);
        get(t, "start", m.start);
        get(t, "position", m.position);
        get(t, "drag", m.drag);
        return m;
    }

    /** After a restart the first measured speed and spin are unknown again. */
    void resume(ServerSubLevel ship) {
        this.position.set(ship.logicalPose().position());
        this.lastNose.set(ship.logicalPose().orientation().transform(new Vector3d(0, 1, 0)));
        this.fresh = 2;
    }

    private static void put(CompoundTag t, String key, Vector3d v) {
        t.putDouble(key + "X", v.x);
        t.putDouble(key + "Y", v.y);
        t.putDouble(key + "Z", v.z);
    }

    private static void get(CompoundTag t, String key, Vector3d v) {
        v.set(t.getDouble(key + "X"), t.getDouble(key + "Y"), t.getDouble(key + "Z"));
    }
}
