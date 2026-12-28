package accordserver.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Four spruce saplings in a square only ever try to become a giant tree, and give up when it does not fit, so a field
 * planted without gaps never grows. Here the sapling then tries again as if it stood alone and becomes a small tree.
 */
@Mixin(TreeGrower.class)
abstract class SpruceMixin {

    /** Both are only used on the server thread, inside one call of growTree. */
    @Unique private static boolean accordserver$foundSquare;
    @Unique private static boolean accordserver$alone;

    @WrapMethod(method = "growTree")
    private boolean accordserver$smallWhenGiantDoesNotFit(ServerLevel level, ChunkGenerator generator, BlockPos pos, BlockState state,
                                                          RandomSource random, Operation<Boolean> original) {
        accordserver$foundSquare = false;
        if (original.call(level, generator, pos, state, random)) return true;
        if (!accordserver$foundSquare || !state.is(Blocks.SPRUCE_SAPLING)) return false;
        accordserver$alone = true;
        try {
            return original.call(level, generator, pos, state, random);
        } finally {
            accordserver$alone = false;
        }
    }

    @ModifyExpressionValue(method = "growTree", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/grower/TreeGrower;isTwoByTwoSapling(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;II)Z"))
    private boolean accordserver$noteSquare(boolean square) {
        if (accordserver$alone) return false;
        accordserver$foundSquare |= square;
        return square;
    }
}
