package dev.accords.voice;

import de.maxhenkel.voicechat.api.ForgeVoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatConnection;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.MicrophonePacketEvent;
import dev.accords.Accords;
import net.minecraft.server.level.ServerPlayer;

/** Found by Simple Voice Chat through the annotation; without that mod this class is never loaded. */
@ForgeVoicechatPlugin
public final class VoicePlugin implements VoicechatPlugin {

    @Override
    public String getPluginId() {
        return Accords.MOD_ID;
    }

    @Override
    public void registerEvents(EventRegistration registration) {
        registration.registerEvent(MicrophonePacketEvent.class, event -> {
            VoicechatConnection sender = event.getSenderConnection();
            // An empty packet only marks the end of a sentence.
            if (sender != null && event.getPacket().getOpusEncodedData().length > 0
                    && sender.getPlayer().getPlayer() instanceof ServerPlayer player) {
                VoiceVibrations.heard(player);
            }
        });
    }
}
