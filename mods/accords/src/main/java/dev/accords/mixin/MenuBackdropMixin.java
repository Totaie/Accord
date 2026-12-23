package dev.accords.mixin;

import dev.accords.client.MenuBackdrop;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Menus outside a world (world list, options, mods) show the pack's scene behind them, not the vanilla panorama. */
@Mixin(Screen.class)
public abstract class MenuBackdropMixin {

    @Shadow
    public int width;

    @Shadow
    public int height;

    @Inject(method = "renderPanorama", at = @At("HEAD"), cancellable = true, require = 0)
    private void accords$backdrop(GuiGraphics graphics, float partialTick, CallbackInfo ci) {
        if (!"vanilla".equals(System.getProperty("accords.menu"))) {
            MenuBackdrop.render(graphics, width, height);
            ci.cancel();
        }
    }
}
