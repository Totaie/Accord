package dev.accords.mixin;

import dev.accords.storage.StorageRoute;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.items.IItemHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Create's Chute and Smart Chute above a connector, interface or cable of Tom's Storage: things go where they belong,
 * as with the Storage Chute. Without this, a cable below lets them fall on the ground.
 */
@Pseudo
@Mixin(targets = "com.simibubi.create.content.logistics.chute.ChuteBlockEntity", remap = false)
public abstract class ChuteIntoStorageMixin {

    @Unique
    private static final boolean accords$STORAGE = ModList.get().isLoaded("toms_storage");
    @Unique
    private IItemHandler accords$route;

    @Inject(method = "grabCapability", at = @At("HEAD"), cancellable = true, remap = false)
    private void accords$intoStorage(Direction side, CallbackInfoReturnable<IItemHandler> result) {
        BlockEntity self = (BlockEntity) (Object) this;
        if (!accords$STORAGE || side != Direction.DOWN || self.getLevel() == null) {
            return;
        }
        accords$route = StorageRoute.below(self.getLevel(), self.getBlockPos().below(), accords$route);
        if (accords$route != null) {
            result.setReturnValue(accords$route);
        }
    }
}
