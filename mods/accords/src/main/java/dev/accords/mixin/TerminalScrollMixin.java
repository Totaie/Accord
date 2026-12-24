package dev.accords.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * Tom's Simple Storage used every turn of the wheel for its scroll bar as soon as the item list was longer than the window, so Mouse
 * Tweaks could craft with the wheel only while the list was short. Now the wheel is left to Mouse Tweaks over the crafting part.
 */
@Pseudo
@Mixin(targets = "com.tom.storagemod.screen.AbstractStorageTerminalScreen", remap = false)
public abstract class TerminalScrollMixin {

    @Inject(method = "mouseScrolled", at = @At("HEAD"), cancellable = true)
    private void accords$leaveCrafterAlone(double x, double y, double dx, double dy, CallbackInfoReturnable<Boolean> cir) {
        if (!((Object) this instanceof AbstractContainerScreen<?> screen)) {
            return;
        }
        List<Slot> slots = screen.getMenu().slots;
        if (slots.size() < 10 || !(slots.getFirst() instanceof ResultSlot)) {
            return; // the plain terminal has no crafting part
        }
        Slot result = slots.getFirst(), first = slots.get(1), last = slots.get(9);
        double sx = x - screen.getGuiLeft(), sy = y - screen.getGuiTop();
        if (sx >= first.x - 2 && sx < result.x + 22 && sy >= first.y - 2 && sy < last.y + 18) {
            cir.setReturnValue(false);
        }
    }
}
