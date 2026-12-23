package dev.accords.mixin;

import dev.accords.client.BrassMusic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Reactive Music's own ducking takes 7.5 s to go quiet, far too slow for a menu theme or a fanfare. While ours
 * plays, this holds its duck fully down from the first tick; when ours ends it comes back by its normal fade.
 */
@Pseudo
@Mixin(targets = "circuitlord.reactivemusic.ReactiveMusic", remap = false)
public abstract class ReactiveMusicDuckMixin {

    @Shadow
    static int musicTrackedSoundsDuckTicks;

    @Inject(method = "processTrackedSoundsMuteMusic", at = @At("HEAD"), require = 0)
    private static void accords$duck(CallbackInfo ci) {
        if (BrassMusic.isPlaying()) {
            musicTrackedSoundsDuckTicks = 150;
        }
    }
}
