package accordstorage.mixin;

import accordstorage.FastNetwork;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.VanillaInventoryCodeHooks;
import org.spongepowered.asm.mixin.Mixin;

/** Hoppers, droppers and crafters. */
@Mixin(value = VanillaInventoryCodeHooks.class, remap = false)
public class HopperInsertMixin {

    @WrapMethod(method = "putStackInInventoryAllSlots")
    private static ItemStack accordstorage$insert(BlockEntity source, Object destination, IItemHandler handler, ItemStack stack, Operation<ItemStack> original) {
        return FastNetwork.insert(handler, stack, false, s -> original.call(source, destination, handler, s));
    }
}
