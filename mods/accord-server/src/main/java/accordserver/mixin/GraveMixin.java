package accordserver.mixin;

import accordserver.AccordServer;
import de.maxhenkel.gravestone.GraveUtils;
import de.maxhenkel.gravestone.tileentity.GraveStoneTileEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The grave mod only knows "owner only" or "everybody". This lets others in once the grave is old enough. */
@Mixin(value = GraveUtils.class, remap = false)
abstract class GraveMixin {

    @Inject(method = "canBreakGrave", at = @At("RETURN"), cancellable = true)
    private static void accordserver$openOldGraves(Level level, Player player, BlockPos pos, CallbackInfoReturnable<Boolean> info) {
        if (!info.getReturnValueZ() && !level.isClientSide && !player.isDeadOrDying()
                && level.getBlockEntity(pos) instanceof GraveStoneTileEntity grave
                && AccordServer.isOpen(grave.getDeath().getTimestamp(), System.currentTimeMillis())) {
            info.setReturnValue(true);
        }
    }
}
