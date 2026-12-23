package dev.accords.voice;

import dev.accords.Accords;
import dev.accords.AccordsConfig;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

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

    /** When each player's last vibration was, in nanoseconds. Voice packets come 50 times per second. */
    private static final Map<UUID, Long> LAST = new ConcurrentHashMap<>();

    private VoiceVibrations() {
    }

    public static void register(IEventBus modBus) {
        EVENTS.register(modBus);
    }

    /** Called from the voice chat thread for every packet a player sends, also when whispering, sneaking or in a group. */
    public static void heard(ServerPlayer player) {
        long now = System.nanoTime();
        Long last = LAST.get(player.getUUID());
        if (last != null && now - last < 400_000_000L) {
            return;
        }
        LAST.put(player.getUUID(), now);
        player.server.execute(() -> {
            if (AccordsConfig.VOICE_VIBRATIONS.get() && player.isAlive() && !player.hasDisconnected()) {
                player.serverLevel().gameEvent(player, VOICE, player.getEyePosition());
            }
        });
    }

    public static void forget(UUID player) {
        LAST.remove(player);
    }
}
