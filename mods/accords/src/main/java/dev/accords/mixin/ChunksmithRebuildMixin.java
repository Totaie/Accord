package dev.accords.mixin;

import com.kishku7.chunksmith.lod.CsLodChunk;
import com.kishku7.chunksmith.lod.CsLodSectionBuilder;
import dev.accords.Accords;
import dev.accords.compat.FastLodRegions;
import dev.accords.compat.FastLodSections;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Swaps in {@link FastLodSections}; Chunksmith's own code still runs if ours ever fails. */
@Pseudo
@Mixin(value = CsLodSectionBuilder.class, remap = false)
public abstract class ChunksmithRebuildMixin {

    @Unique
    private static volatile boolean accords$off;

    @Inject(method = "rebuild", at = @At("HEAD"), cancellable = true, require = 0)
    private static void accords$fast(Level level, CsLodChunk record, CsLodChunk.Section section, CallbackInfoReturnable<LevelChunkSection> cir) {
        if (accords$off) {
            return;
        }
        try {
            LevelChunkSection ready = FastLodRegions.take(section);
            cir.setReturnValue(ready != null ? ready : FastLodSections.rebuild(level, record, section));
        } catch (RuntimeException | LinkageError e) {
            accords$off = true;
            Accords.LOG.warn("Fast far-terrain rebuild is off, using Chunksmith's own", e);
        }
    }
}
