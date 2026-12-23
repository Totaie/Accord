package dev.accords.flight;

import dev.accords.Accords;
import dev.accords.AccordsConfig;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Vector3dc;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Keeps the terrain around chosen ships loaded, ahead of them in the direction they fly, so a missile or a drone keeps going
 * where no player is. Sable has a ticket system for this, but it loads chunks on the main thread one by one, and the pack's
 * "Sable Far and Wide" skips it. Plain chunk tickets work with both, and load in the background.
 */
public final class FlightLoader {

    private static final int LIFETIME = 60;
    private static final TicketType<UUID> TICKET = TicketType.create("accords_flight", UUID::compareTo, LIFETIME);

    private static final UUID PEEK = new UUID(0, 1);

    private static final class Flight {
        final ResourceKey<Level> dimension;
        final boolean beacon;
        long until;
        long lastMoved;
        double x, y, z;
        /** Not found since: a ship that was saved with an unloaded chunk takes a moment to come back. */
        long missingSince = -1;

        Flight(ResourceKey<Level> dimension, boolean beacon) {
            this.dimension = dimension;
            this.beacon = beacon;
        }
    }

    private static final Map<UUID, Flight> FLIGHTS = new HashMap<>();
    private static boolean restored;

    private FlightLoader() {
    }

    public static void init() {
        Missiles.init();
        NeoForge.EVENT_BUS.addListener(FlightLoader::tick);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> {
            FLIGHTS.clear();
            restored = false;
        });
    }

    /** Keeps a launched missile loaded for at most this many seconds. */
    public static void follow(ServerSubLevel ship, int seconds) {
        Flight flight = new Flight(ship.getLevel().dimension(), false);
        flight.until = ship.getLevel().getServer().getTickCount() + seconds * 20L;
        place(flight, ship);
        flight.lastMoved = ship.getLevel().getServer().getTickCount();
        FLIGHTS.put(ship.getUniqueId(), flight);
    }

    /** Loads one far-away chunk in the background for a moment, to read the ground height there. */
    static void peek(ServerLevel level, int x, int z) {
        add(level, x, z, 0, PEEK);
    }

    /** The flight is over: hold the terrain a few seconds longer, for the explosion. */
    static void release(UUID ship, MinecraftServer server) {
        Flight flight = FLIGHTS.get(ship);
        if (flight != null) {
            flight.until = Math.min(flight.until, server.getTickCount() + 100L);
        }
    }

    /** Called every second by a flight beacon that sits on a ship. @return whether the ship is being kept loaded */
    public static boolean beacon(ServerSubLevel ship) {
        MinecraftServer server = ship.getLevel().getServer();
        Flight flight = FLIGHTS.get(ship.getUniqueId());
        if (flight == null || flight.dimension != ship.getLevel().dimension()) {
            if (beacons() >= AccordsConfig.BEACON_SHIPS.get()) {
                return false;
            }
            flight = new Flight(ship.getLevel().dimension(), true);
            place(flight, ship);
            flight.lastMoved = server.getTickCount() - AccordsConfig.BEACON_IDLE_SECONDS.get() * 20L;
            FLIGHTS.put(ship.getUniqueId(), flight);
        }
        flight.until = Math.max(flight.until, server.getTickCount() + 60);
        return awake(flight, server);
    }

    private static int beacons() {
        int n = 0;
        for (Flight f : FLIGHTS.values()) {
            if (f.beacon) {
                n++;
            }
        }
        return n;
    }

    /** Ships that stand still go back to sleep, so a parked airship doesn't keep terrain loaded forever. */
    private static boolean awake(Flight flight, MinecraftServer server) {
        return !flight.beacon || server.getTickCount() - flight.lastMoved < AccordsConfig.BEACON_IDLE_SECONDS.get() * 20L;
    }

    private static void place(Flight flight, ServerSubLevel ship) {
        Vector3dc p = ship.logicalPose().position();
        flight.x = p.x();
        flight.y = p.y();
        flight.z = p.z();
    }

    private static void tick(ServerTickEvent.Pre event) {
        MinecraftServer server = event.getServer();
        if (paused(server)) {
            for (Flight flight : FLIGHTS.values()) {
                flight.until++;
                flight.lastMoved++;
            }
            return;
        }
        if (!restored) {
            restored = true;
            FLIGHTS.putAll(Saved.of(server).flights(server));
        }
        if (FLIGHTS.isEmpty()) {
            return;
        }
        long now = server.getTickCount();
        for (Iterator<Map.Entry<UUID, Flight>> it = FLIGHTS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Flight> entry = it.next();
            Flight flight = entry.getValue();
            ServerLevel level = server.getLevel(flight.dimension);
            if (level == null || now > flight.until) {
                it.remove();
                continue;
            }
            ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
            ServerSubLevel ship = container != null && container.getSubLevel(entry.getKey()) instanceof ServerSubLevel s && !s.isRemoved() ? s : null;
            if (ship == null) {
                if (flight.missingSince < 0) {
                    flight.missingSince = now;
                } else if (now - flight.missingSince > 200) {
                    it.remove();
                    continue;
                }
                add(level, Mth.floor(flight.x) >> 4, Mth.floor(flight.z) >> 4, 2, entry.getKey());
                continue;
            }
            flight.missingSince = -1;
            Vector3dc p = ship.logicalPose().position();
            double vx = p.x() - flight.x, vy = p.y() - flight.y, vz = p.z() - flight.z;
            if (vx * vx + vy * vy + vz * vz > 0.02 * 0.02) {
                flight.lastMoved = now;
            }
            place(flight, ship);
            if (awake(flight, server)) {
                load(level, ship, entry.getKey(), vx, vz);
            }
        }
        if (now % 100 == 0) {
            Saved.of(server).setDirty();
        }
    }

    private static void load(ServerLevel level, ServerSubLevel ship, UUID id, double vx, double vz) {
        BoundingBox3dc box = ship.boundingBox();
        int x0 = (Mth.floor(box.minX()) >> 4) - 1, x1 = (Mth.floor(box.maxX()) >> 4) + 1;
        int z0 = (Mth.floor(box.minZ()) >> 4) - 1, z1 = (Mth.floor(box.maxZ()) >> 4) + 1;
        if ((x1 - x0 + 1) * (z1 - z0 + 1) > 100) {
            return; // Larger than any ship we want to carry around
        }
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                add(level, x, z, 2, id);
            }
        }
        // Where it will be in the next three seconds. Terrain that is already generated loads much faster than that.
        double speed = Math.sqrt(vx * vx + vz * vz);
        if (speed < 0.05) {
            return;
        }
        double reach = Math.min(speed * 60, 400), cx = (box.minX() + box.maxX()) / 2, cz = (box.minZ() + box.maxZ()) / 2;
        for (double d = 16; d <= reach; d += 16) {
            add(level, Mth.floor(cx + vx / speed * d) >> 4, Mth.floor(cz + vz / speed * d) >> 4, 2, id);
        }
    }

    private static void add(ServerLevel level, int x, int z, int radius, UUID id) {
        ServerChunkCache chunks = level.getChunkSource();
        chunks.addRegionTicket(TICKET, new ChunkPos(x, z), radius, id);
    }

    /** Nobody on: flights pause where they are (the ship is saved with its chunk) and go on when somebody joins. */
    static boolean paused(MinecraftServer server) {
        return server.getPlayerCount() == 0 && !Boolean.getBoolean("accords.dev");
    }

    /** For /accords admin launch: launches at the target, or without one says how it's going. */
    public static String command(ServerLevel level, BlockPos console, BlockPos target) {
        if (!(level.getBlockEntity(console) instanceof LaunchConsoleBlockEntity be)) {
            return "No launch console there.";
        }
        if (target != null) {
            be.setTarget(target.getX(), target.getY() == level.getMinBuildHeight() ? null : target.getY(), target.getZ());
            String no = be.launch();
            if (!no.isEmpty()) {
                return "Refused: " + no;
            }
        }
        return be.status().toString();
    }

    /** For /accords admin flights. */
    public static List<String> describe(MinecraftServer server) {
        List<String> lines = new ArrayList<>();
        FLIGHTS.forEach((id, f) -> lines.add("%s %s at %d %d %d in %s, %s".formatted(f.beacon ? "beacon ship" : "missile", id.toString().substring(0, 8),
                Mth.floor(f.x), Mth.floor(f.y), Mth.floor(f.z), f.dimension.location(), awake(f, server) ? "loaded" : "asleep")));
        return lines;
    }

    /** Remembers beacon ships across a restart: their chunks have to be loaded once before the beacon can speak up again. */
    private static final class Saved extends SavedData {

        private ListTag loaded = new ListTag();

        static Saved of(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(Saved::new, (tag, lookup) -> {
                Saved saved = new Saved();
                saved.loaded = tag.getList("ships", Tag.TAG_COMPOUND);
                return saved;
            }), "accords_flights");
        }

        Map<UUID, Flight> flights(MinecraftServer server) {
            Map<UUID, Flight> found = new HashMap<>();
            for (Tag tag : this.loaded) {
                CompoundTag t = (CompoundTag) tag;
                ResourceLocation dimension = ResourceLocation.tryParse(t.getString("dimension"));
                if (dimension == null || !t.hasUUID("id")) {
                    continue;
                }
                Flight flight = new Flight(ResourceKey.create(Registries.DIMENSION, dimension), t.getBoolean("beacon"));
                flight.x = t.getDouble("x");
                flight.y = t.getDouble("y");
                flight.z = t.getDouble("z");
                flight.until = server.getTickCount() + (flight.beacon ? 400 : t.getInt("left"));
                flight.lastMoved = server.getTickCount();
                found.put(t.getUUID("id"), flight);
            }
            if (!found.isEmpty()) {
                Accords.LOG.info("Waking {} ship(s) that were flying when the server stopped", found.size());
            }
            return found;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
            ListTag ships = new ListTag();
            FLIGHTS.forEach((id, f) -> {
                CompoundTag t = new CompoundTag();
                t.putUUID("id", id);
                t.putString("dimension", f.dimension.location().toString());
                t.putBoolean("beacon", f.beacon);
                t.putDouble("x", f.x);
                t.putDouble("y", f.y);
                t.putDouble("z", f.z);
                t.putInt("left", 1200);
                ships.add(t);
            });
            tag.put("ships", restored ? ships : this.loaded);
            return tag;
        }
    }
}
