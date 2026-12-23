package dev.accords.voice;

import com.mojang.logging.LogUtils;
import de.maxhenkel.voicechat.api.ForgeVoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatConnection;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.MicrophonePacketEvent;
import de.maxhenkel.voicechat.api.events.PlayerDisconnectedEvent;
import de.maxhenkel.voicechat.api.opus.OpusDecoder;
import dev.accords.Accords;
import dev.accords.AccordsConfig;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Found by Simple Voice Chat through the annotation; without that mod this class is never loaded. */
@ForgeVoicechatPlugin
public final class VoicePlugin implements VoicechatPlugin {

    /** Sound is packed relative to the packet before it, so every player needs their own unpacker. */
    private static final class Voice {
        final OpusDecoder decoder;
        final Loudness loudness = new Loudness();

        Voice(OpusDecoder decoder) {
            this.decoder = decoder;
        }

        synchronized double hear(byte[] packet) {
            if (decoder.isClosed()) {
                return Loudness.SILENCE;
            }
            // An empty packet marks the end of a sentence.
            if (packet.length == 0) {
                decoder.resetState();
                loudness.reset();
                return Loudness.SILENCE;
            }
            return loudness.add(Loudness.decibels(decoder.decode(packet)));
        }

        synchronized void close() {
            decoder.close();
        }
    }

    private static final Map<UUID, Voice> VOICES = new ConcurrentHashMap<>();
    private static boolean failed;

    @Override
    public String getPluginId() {
        return Accords.MOD_ID;
    }

    @Override
    public void registerEvents(EventRegistration registration) {
        registration.registerEvent(MicrophonePacketEvent.class, event -> {
            VoicechatConnection sender = event.getSenderConnection();
            if (sender == null || !AccordsConfig.VOICE_VIBRATIONS.get() || !(sender.getPlayer().getPlayer() instanceof ServerPlayer player)) {
                return;
            }
            try {
                Voice voice = VOICES.computeIfAbsent(player.getUUID(), id -> new Voice(event.getVoicechat().createDecoder()));
                int range = AccordsConfig.VOICE_RANGE.get();
                int blocks = Loudness.blocks(voice.hear(event.getPacket().getOpusEncodedData()),
                        AccordsConfig.VOICE_QUIETEST.get(), AccordsConfig.VOICE_LOUDEST.get(), range);
                if (event.getPacket().isWhispering()) {
                    blocks = Math.min(blocks, Math.max(1, range / 4));
                }
                if (blocks > 0) {
                    VoiceVibrations.heard(player, blocks);
                }
            } catch (RuntimeException e) {
                // Never let this stop the voice chat itself.
                if (!failed) {
                    failed = true;
                    LogUtils.getLogger().warn("Couldn't measure how loud a voice is", e);
                }
            }
        });
        registration.registerEvent(PlayerDisconnectedEvent.class, event -> {
            Voice voice = VOICES.remove(event.getPlayerUuid());
            if (voice != null) {
                voice.close();
            }
        });
    }
}
