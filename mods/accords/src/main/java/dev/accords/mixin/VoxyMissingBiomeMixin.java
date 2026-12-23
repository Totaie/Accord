package dev.accords.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Stops a random crash in Voxy's far terrain, mostly right after joining a server for the first time.
 *
 * <p>Voxy keeps its biomes in a list by id and pads it with nulls when they arrive out of order.
 * {@code addBiome0} skips the empty slots, but {@code processTextureBakeResult} asks for a grass or leaf
 * colour in every slot, and the null biome crashes the game (Voxy 0.2.16, seen 2026-12-22 joining over the
 * internet). The colour returned here is only a placeholder: when the missing biome does arrive, addBiome0
 * works out its real colour for every tinted model.
 */
@Pseudo
@Mixin(targets = "me.cortex.voxy.client.core.model.ModelFactory", remap = false)
public abstract class VoxyMissingBiomeMixin {

    @Unique
    private static boolean accords$told;

    @Inject(method = "captureColourConstant", at = @At("HEAD"), cancellable = true, require = 0)
    private static void accords$skipMissingBiome(CallbackInfoReturnable<Integer> cir, @Local(argsOnly = true) Biome biome) {
        if (biome == null) {
            if (!accords$told) {
                accords$told = true;
                com.mojang.logging.LogUtils.getLogger().info("Voxy asked for a colour before it knew the biome; skipped (this used to crash)");
            }
            cir.setReturnValue(0);
        }
    }
}
