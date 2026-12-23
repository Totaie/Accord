package accordstorage.mixin;

import accordstorage.AccordStorage;
import com.tom.storagemod.block.entity.StorageTerminalBlockEntity;
import com.tom.storagemod.inventory.StoredItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** An open terminal read and sorted the whole storage every tick. Now 4 times a second, and at once after the player's own clicks. */
@Mixin(value = StorageTerminalBlockEntity.class, remap = false)
public class TerminalMixin {

    @Unique
    private static final int accordstorage$INTERVAL = 5;

    @Shadow
    private boolean updateItems;
    @Unique
    private int accordstorage$read = Integer.MIN_VALUE;
    @Unique
    private boolean accordstorage$used = true;

    @Inject(method = "updateServer", at = @At("HEAD"))
    private void accordstorage$wait(CallbackInfo info) {
        if (!this.updateItems) {
            return;
        }
        int now = AccordStorage.tick;
        if (this.accordstorage$used || now - this.accordstorage$read >= accordstorage$INTERVAL || now < this.accordstorage$read) {
            this.accordstorage$used = false;
            this.accordstorage$read = now;
        } else {
            this.updateItems = false; // The open screen asks again next tick
        }
    }

    @Inject(method = {"pullStack", "pushStack(Lcom/tom/storagemod/inventory/StoredItemStack;)Lcom/tom/storagemod/inventory/StoredItemStack;"}, at = @At("HEAD"))
    private void accordstorage$use(CallbackInfoReturnable<StoredItemStack> info) {
        this.accordstorage$used = true;
    }
}
