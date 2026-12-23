package dev.accords.mixin;

import dev.accords.voice.VoiceVibrations;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gameevent.vibrations.VibrationSystem;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A game event has one fixed range. A voice has not: a quiet one is only heard from nearby. */
@Mixin(VibrationSystem.Listener.class)
public abstract class VoiceReachMixin {

    @Shadow
    @Final
    private VibrationSystem system;

    @Inject(method = "handleGameEvent", at = @At("HEAD"), cancellable = true)
    private void accords$tooFarForThisVoice(ServerLevel level, Holder<GameEvent> event, GameEvent.Context context, Vec3 at, CallbackInfoReturnable<Boolean> cir) {
        if (event.is(VoiceVibrations.VOICE.getKey())) {
            var listener = system.getVibrationUser().getPositionSource().getPosition(level);
            if (listener.isPresent() && !VoiceVibrations.reaches(listener.get(), at)) {
                cir.setReturnValue(false);
            }
        }
    }
}
