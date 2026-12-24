package accordstorage.mixin;

import com.tom.storagemod.block.entity.CraftingTerminalBlockEntity;
import com.tom.storagemod.block.entity.StorageTerminalBlockEntity;
import com.tom.storagemod.menu.CraftingTerminalMenu;
import com.tom.storagemod.menu.StorageTerminalMenu;
import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Shift-click on the result of the crafting terminal kept going with items from the storage until it had a full stack. Now shift + left
 * click crafts what lies in the grid, like a crafting table. Shift + right click still makes a full stack from the storage.
 */
@Mixin(value = CraftingTerminalMenu.class, remap = false)
public abstract class ShiftCraftMixin extends StorageTerminalMenu {

    /** Crafts this click may still do; -1: no limit of ours */
    @Unique
    private int accordstorage$left = -1;

    private ShiftCraftMixin(MenuType<?> type, int id, Inventory inventory, StorageTerminalBlockEntity terminal) {
        super(type, id, inventory, terminal);
    }

    @Override
    public void clicked(int slot, int button, ClickType type, Player player) {
        if (slot == 0 && button == 0 && type == ClickType.QUICK_MOVE && this.te instanceof CraftingTerminalBlockEntity terminal) {
            this.accordstorage$left = accordstorage$craftsInGrid(terminal);
        }
        try {
            super.clicked(slot, button, type, player);
        } finally {
            this.accordstorage$left = -1;
        }
    }

    /** The smallest pile in the grid. Tools and the like that come back after crafting do not count. */
    @Unique
    @SuppressWarnings("unchecked")
    private static int accordstorage$craftsInGrid(CraftingTerminalBlockEntity terminal) {
        if (terminal.getCraftResult().getRecipeUsed() == null
                || !(terminal.getCraftResult().getRecipeUsed().value() instanceof CraftingRecipe recipe)) {
            return 1;
        }
        CraftingContainer grid = terminal.getCraftingInv();
        CraftingInput input = grid.asCraftInput();
        NonNullList<ItemStack> back = recipe.getRemainingItems(input);
        int crafts = Integer.MAX_VALUE;
        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (!stack.isEmpty() && !(i < back.size() && back.get(i).is(stack.getItem()))) {
                crafts = Math.min(crafts, stack.getCount());
            }
        }
        return crafts == Integer.MAX_VALUE ? 1 : crafts;
    }

    @Inject(method = "shiftClickItems", at = @At("HEAD"), cancellable = true)
    private void accordstorage$stop(Player player, int index, CallbackInfoReturnable<ItemStack> info) {
        if (index == 0 && this.accordstorage$left == 0) {
            info.setReturnValue(ItemStack.EMPTY);
        }
    }

    @Inject(method = "shiftClickItems", at = @At("RETURN"))
    private void accordstorage$count(Player player, int index, CallbackInfoReturnable<ItemStack> info) {
        if (index == 0 && this.accordstorage$left > 0 && !info.getReturnValue().isEmpty()) {
            this.accordstorage$left--;
        }
    }

    /** The limit of one stack per tick is for crafting from the storage; the grid is a limit by itself. */
    @Redirect(method = "shiftClickItems", at = @At(value = "INVOKE", target = "Lcom/tom/storagemod/block/entity/CraftingTerminalBlockEntity;canCraft()Z"))
    private boolean accordstorage$wholeGrid(CraftingTerminalBlockEntity terminal) {
        return this.accordstorage$left > 0 || terminal.canCraft();
    }
}
