package dev.accords.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Throttles Create: Cosmonautics' star-plasma texture.
 *
 * <p>Cosmonautics rebuilds a 64x64 procedural texture (several octaves of warped noise per pixel,
 * on the CPU) every game tick from the sky renderer, in every dimension, even with its custom sky
 * off. Profiled in this pack it was about 40% of the render thread (JFR, 2026-10-25). The plasma
 * drifts slowly, so in deep space (where the star is in view) it is rebuilt every other tick and
 * everywhere else every two seconds; nothing visible changes. Moved here from Create: Downlink when
 * that mod left the pack (2026-11-29). If Cosmonautics is absent or renames the method, this does
 * not apply.
 */
@Pseudo
@Mixin(targets = "dev.devce.rocketnautics.client.SkyHandler", remap = false)
public abstract class CosmonauticsStarPlasmaMixin {

    @Shadow
    private static long lastPlasmaUpdateTick;

    @Shadow
    public static ResourceLocation STAR_PLASMA_TEXTURE_ID;

    @Inject(method = "ensureStarPlasmaTexture", at = @At("HEAD"), cancellable = true, require = 0)
    private static void accords$throttlePlasma(CallbackInfo ci) {
        var level = Minecraft.getInstance().level;
        if (level == null || STAR_PLASMA_TEXTURE_ID == null) {
            return;
        }
        boolean inSpace = "deep_space".equals(level.dimension().location().getPath());
        long interval = inSpace ? 2L : 40L;
        if (level.getGameTime() - lastPlasmaUpdateTick < interval) {
            ci.cancel();
        }
    }
}
