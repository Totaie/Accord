package dev.accords.mixin;

import com.kishku7.chunksmith.lod.CsLodCodec;
import java.io.BufferedInputStream;
import java.io.InputStream;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Chunksmith unpacks far terrain one byte per native call; a buffer in between makes that several times faster. */
@Pseudo
@Mixin(value = CsLodCodec.class, remap = false)
public abstract class ChunksmithCodecMixin {

    @ModifyArg(method = "decode", at = @At(value = "INVOKE", target = "Ljava/io/DataInputStream;<init>(Ljava/io/InputStream;)V"), require = 0)
    private static InputStream accords$buffer(InputStream in) {
        return new BufferedInputStream(in, 1 << 16);
    }
}
