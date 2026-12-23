package dev.accords;

import com.mojang.logging.LogUtils;
import net.minecraft.server.network.ServerConnectionListener;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A game that compiles its shaders for the first time (after an update, or on the first trip to a dimension) freezes
 * for longer than the 30 seconds the server normally waits for an answer, and was thrown out just as it was ready.
 * For the first minutes after joining or changing dimension the server therefore waits up to two minutes.
 */
public final class Patience {
    private static final String LIMIT = "neoforge.readTimeout";
    private static final long WINDOW = 180_000;
    private static final Map<UUID, Long> SINCE = new ConcurrentHashMap<>();
    private Patience() {}

    /** The network layer has its own limit. It is read when the server is created, so a mod can still raise it here. */
    static void init() {
        if (System.getProperty(LIMIT) == null) System.setProperty(LIMIT, "120");
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent event) -> {
            SINCE.clear();
            try {
                Field f = ServerConnectionListener.class.getDeclaredField("READ_TIMEOUT");
                f.setAccessible(true);
                LogUtils.getLogger().info("Accords: waits up to {} s for a game that is still loading", f.get(null));
            } catch (ReflectiveOperationException | RuntimeException ignored) {}
        });
    }

    static void start(UUID player) { SINCE.put(player, System.currentTimeMillis()); }

    /** True while this player may still be busy loading. {@code silentMs}: how long their game has not answered. */
    public static boolean allows(UUID player, long silentMs) {
        Long t = SINCE.get(player);
        if (t == null) return false;
        if (System.currentTimeMillis() - t < WINDOW && silentMs < 120_000) return true;
        SINCE.remove(player);
        return false;
    }
}
