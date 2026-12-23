package dev.accords.mixin;

import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * TFMG 1.3.2a walks every loaded chunk on every server tick, only to drop oil deposits that have run
 * dry. That walk was 3-6% of the server thread (profiled 2026-10-27), with nothing to clean almost
 * every time. Doing it once every 5 seconds removes the same deposits, a few seconds later.
 * The handler does nothing else.
 */
@Pseudo
@Mixin(targets = "com.drmangotea.tfmg.base.events.TFMGCommonEvents", remap = false)
public abstract class TfmgReservoirThrottleMixin {

    @Inject(method = "levelTick", at = @At("HEAD"), cancellable = true, require = 0)
    private static void accords$everyFiveSeconds(LevelTickEvent.Post event, CallbackInfo ci) {
        if (event.getLevel().getGameTime() % 100L != 0L) {
            ci.cancel();
        }
    }
}
