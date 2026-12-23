package dev.accords.mixin;

import circuitlord.reactivemusic.PlayerThread;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Reactive Music 1.3.5's player thread polls for the next song in a loop with no pause: between
 * songs (and whenever nothing is queued) it spins a whole CPU core at 100%. On a CPU-bound PC that
 * core was the busiest thread in the game, ahead of the render thread (profiled 2026-10-27).
 * The loop checks {@code kill} once per pass, and while a song plays the pass blocks inside
 * {@code play()}, so a short sleep at that check only touches the idle spin: songs start at most
 * 10 ms later.
 */
@Pseudo
@Mixin(value = PlayerThread.class, remap = false)
public abstract class ReactiveMusicIdleMixin {

    @Shadow
    private volatile boolean kill;

    @Redirect(method = "run", at = @At(value = "FIELD", target = "Lcircuitlord/reactivemusic/PlayerThread;kill:Z", opcode = Opcodes.GETFIELD), require = 0)
    private boolean accords$idle(PlayerThread self) {
        try {
            Thread.sleep(10);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return kill;
    }
}
