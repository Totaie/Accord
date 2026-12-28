package accordserver.mixin;

import accordserver.FireCheck;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Every fire looks at 59 places to burn or spread to, and with ships and claims each look is slow. The Nether is full of
 * fires on netherrack that can never spread. Age, rain and burning out come first in this method and are not touched;
 * all that follows from here on is burning and spreading, and that is skipped when nothing in reach can burn.
 */
@Mixin(FireBlock.class)
abstract class FireMixin {

    @Inject(method = "tick", cancellable = true, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;getBiome(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/core/Holder;"))
    private void accordserver$nothingToBurn(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo info) {
        if (!FireCheck.canBurnAnything(level, pos)) info.cancel();
    }
}
