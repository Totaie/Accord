package accordradar.mixin;

import accordradar.HangingRadar;
import com.happysg.radar.block.radar.skyradar.SkyRadarBlock;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A mount with its dishes below is driven from above. */
@Mixin(value = SkyRadarBlock.class, remap = false)
abstract class ShaftMixin {

    @ModifyReturnValue(method = "hasShaftTowards", at = @At("RETURN"))
    private boolean accordradar$fromAbove(boolean original, LevelReader level, BlockPos pos, BlockState state, Direction face) {
        return level.getBlockEntity(pos) instanceof HangingRadar radar && radar.accordradar$hangs() ? face == Direction.UP : original;
    }
}
