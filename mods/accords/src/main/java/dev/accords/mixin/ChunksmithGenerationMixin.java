package dev.accords.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.nio.file.Path;

/**
 * Chunksmith 5.1.1 bug: a client doesn't write down which LOD store its first download came from, so at the next sync
 * (5 minutes later, or on coming back from the Nether) it takes the store for a different one, throws every file away
 * and downloads it all again. Telling clients "no store id" (0) skips that check; changed regions are still noticed by
 * their hash. Dedicated servers only.
 */
@Pseudo
@Mixin(targets = "com.kishku7.chunksmith.lod.CsLodStoreGeneration", remap = false)
public abstract class ChunksmithGenerationMixin {

    @Inject(method = "current", at = @At("HEAD"), cancellable = true, require = 0)
    private static void accords$noStoreId(Path dir, CallbackInfoReturnable<Long> cir) {
        cir.setReturnValue(0L);
    }
}
