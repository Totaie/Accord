package accordstorage.mixin;

import accordstorage.FastNetwork;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.spongepowered.asm.mixin.Mixin;

/** Create's funnels and chutes, and most other mods. */
@Mixin(value = ItemHandlerHelper.class, remap = false)
public class HelperInsertMixin {

    @WrapMethod(method = "insertItem")
    private static ItemStack accordstorage$insert(IItemHandler handler, ItemStack stack, boolean simulate, Operation<ItemStack> original) {
        return FastNetwork.insert(handler, stack, false, s -> original.call(handler, s, simulate));
    }

    @WrapMethod(method = "insertItemStacked")
    private static ItemStack accordstorage$insertStacked(IItemHandler handler, ItemStack stack, boolean simulate, Operation<ItemStack> original) {
        return FastNetwork.insert(handler, stack, true, s -> original.call(handler, s, simulate));
    }
}
