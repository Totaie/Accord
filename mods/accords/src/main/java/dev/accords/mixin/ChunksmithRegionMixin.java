package dev.accords.mixin;

import com.kishku7.chunksmith.lod.CsLodRegionStore;
import dev.accords.compat.FastLodRegions;
import java.io.IOException;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Reads downloaded far terrain with a few threads ({@link FastLodRegions}); other uses of the store are left alone. */
@Pseudo
@Mixin(value = CsLodRegionStore.class, remap = false)
public abstract class ChunksmithRegionMixin {

    @Inject(method = "forEachChunkInRegion", at = @At("HEAD"), cancellable = true, require = 0)
    private static void accords$parallel(Path root, int regionX, int regionZ, CsLodRegionStore.ChunkVisitor visitor,
            CallbackInfoReturnable<Integer> cir) throws IOException {
        if (Thread.currentThread().getName().startsWith("chunksmith-lod-client")) {
            cir.setReturnValue(FastLodRegions.visit(root, regionX, regionZ, visitor, () -> Minecraft.getInstance().level));
        }
    }
}
