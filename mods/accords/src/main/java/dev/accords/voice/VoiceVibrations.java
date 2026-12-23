package dev.accords.voice;

import dev.accords.Accords;
import dev.accords.AccordsConfig;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Talking makes a vibration, so sculk sensors, shriekers and wardens hear voice chat. It has its own game event, because
 * the vanilla ones are ignored while the player sneaks. Which listeners react is decided by the game event tags in
 * data/minecraft/tags/game_event, the redstone strength by data/neoforge/data_maps/game_event/vibration_frequencies.json.
 */
public final class VoiceVibrations {

    private static final DeferredRegister<GameEvent> EVENTS = DeferredRegister.create(Registries.GAME_EVENT, Accords.MOD_ID);
    public static final DeferredHolder<GameEvent, GameEvent> VOICE = EVENTS.register("voice", () -> new GameEvent(16));

    private static final Map<UUID, Long> LAST = new ConcurrentHashMap<>();
    /** How far the vibration that is being passed on right now is heard, 0 = as far as the game says. Server thread only. */
    private static int reach;

    private VoiceVibrations() {
    }

    public static void register(IEventBus modBus) {
        EVENTS.register(modBus);
    }

    /** Called from the voice chat thread while somebody talks loudly enough to be heard this many blocks away. */
    static void heard(ServerPlayer player, int blocks) {
        long now = System.nanoTime();
        Long last = LAST.get(player.getUUID());
        if (last != null && now - last < 400_000_000L) {
            return;
        }
        LAST.put(player.getUUID(), now);
        player.server.execute(() -> {
            if (player.isAlive() && !player.hasDisconnected()) {
                vibrate(player.serverLevel(), player, player.getEyePosition(), blocks);
            }
        });
    }

    public static void vibrate(ServerLevel level, @Nullable Entity who, Vec3 at, int blocks) {
        reach = blocks;
        try {
            level.gameEvent(who, VOICE, at);
        } finally {
            reach = 0;
        }
    }

    /** False when a listener is too far away for how loud the voice is (see VoiceReachMixin). */
    public static boolean reaches(Vec3 listener, Vec3 voice) {
        double d = listener.distanceToSqr(voice);
        // A sensor on a ship gives its place in the ship's own storage, millions of blocks away; those keep the game's range.
        return reach == 0 || d <= reach * reach || d > 1_000_000;
    }

    public static void forget(UUID player) {
        LAST.remove(player);
    }
}
