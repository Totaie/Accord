package accordserver;

import com.mojang.authlib.GameProfile;
import dan200.computercraft.api.ComputerCraftAPI;
import dan200.computercraft.api.lua.IComputerSystem;
import dan200.computercraft.api.lua.ILuaAPI;
import dan200.computercraft.api.lua.LuaFunction;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.lang.reflect.Field;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.GameProfileCache;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

/** What a computer on a ship can do with it: "aeroship" in Lua (Create Propulsion has a "ship" of its own). Without this mod the name doesn't exist, and programs do without. */
public final class Ships {

    /** Ships whose Portable Engines take no new fuel. Not saved: after a restart the program on the ship asks again. */
    private static final Set<UUID> RESTING = ConcurrentHashMap.newKeySet();

    private Ships() {}

    static void init() {
        ComputerCraftAPI.registerAPIFactory(Api::new);
    }

    static void clear() {
        RESTING.clear();
    }

    /** Asked by an engine that is about to take its next piece of fuel. */
    public static boolean resting(BlockEntity engine) {
        if (RESTING.isEmpty()) return false;
        Level level = engine.getLevel();
        if (level == null || level.isClientSide) return false;
        SubLevel ship = Sable.HELPER.getContaining(level, engine.getBlockPos());
        return ship != null && RESTING.contains(ship.getUniqueId());
    }

    public static final class Api implements ILuaAPI {

        private final IComputerSystem computer;

        Api(IComputerSystem computer) {
            this.computer = computer;
        }

        @Override
        public String[] getNames() {
            return new String[] {"aeroship"};
        }

        private UUID ship() {
            SubLevel ship = Sable.HELPER.getContaining(computer.getLevel(), computer.getPosition());
            return ship == null ? null : ship.getUniqueId();
        }

        /** The id a radar gives this ship; nil on the ground. */
        @LuaFunction(mainThread = true)
        public final Object[] id() {
            UUID id = ship();
            return new Object[] {id == null ? null : id.toString()};
        }

        /** true: the engines burn what is in the fire and then stop. false: they go on. Says whether it is on a ship. */
        @LuaFunction(mainThread = true)
        public final boolean restEngines(boolean rest) {
            UUID id = ship();
            if (id == null) return false;
            if (rest) RESTING.add(id);
            else RESTING.remove(id);
            return true;
        }

        /** The name of a player whose id a radar gave; nil for anything else. Works on every computer, not only on ships.
         *  Doesn't wait for the main thread: a program that draws its screen would miss events meanwhile. */
        @LuaFunction
        public final Object[] playerName(String id) {
            UUID uuid;
            try {
                uuid = UUID.fromString(id);
            } catch (IllegalArgumentException e) {
                return new Object[] {null};
            }
            MinecraftServer server = computer.getLevel().getServer();
            ServerPlayer player = server.getPlayerList().getPlayer(uuid);
            if (player != null) return new Object[] {player.getGameProfile().getName()};
            GameProfileCache cache = server.getProfileCache();
            return new Object[] {cache == null ? null : cache.get(uuid).map(GameProfile::getName).orElse(null)};
        }

        /** For a ship that hangs still but has something to do: its flight beacon doesn't go to sleep for another two minutes. */
        @LuaFunction(mainThread = true)
        public final boolean stayAwake() {
            UUID id = ship();
            return id != null && Beacons.moved(id, computer.getLevel().getServer().getTickCount());
        }
    }

    /** The flights of the Accords mod. */
    private static final class Beacons {
        private static Map<?, ?> flights;
        private static Field lastMoved;
        private static boolean missing;

        static boolean moved(UUID ship, long now) {
            if (missing) return false;
            try {
                if (flights == null) {
                    Field f = Class.forName("dev.accords.flight.FlightLoader").getDeclaredField("FLIGHTS");
                    f.setAccessible(true);
                    flights = (Map<?, ?>) f.get(null);
                }
                Object flight = flights.get(ship);
                if (flight == null) return false;
                if (lastMoved == null) {
                    lastMoved = flight.getClass().getDeclaredField("lastMoved");
                    lastMoved.setAccessible(true);
                }
                lastMoved.setLong(flight, now);
                return true;
            } catch (ReflectiveOperationException | RuntimeException e) {
                missing = true;
                return false;
            }
        }
    }
}
