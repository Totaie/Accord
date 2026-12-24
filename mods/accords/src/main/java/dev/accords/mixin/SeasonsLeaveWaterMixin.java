package dev.accords.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Serene Seasons freezes water everywhere in winter, and its own switch for that also turns off the snow. Here water freezes only
 * where it does without seasons (cold biomes and high up). Ice that an earlier winter left under the open sky in a warm place
 * thaws: Minecraft asks this question for a random column of every active chunk now and then, all year round.
 */
@Pseudo
@Mixin(targets = "sereneseasons.season.SeasonHooks", remap = false)
public abstract class SeasonsLeaveWaterMixin {

    @Inject(method = "shouldFreezeWarmEnoughToRainHook", at = @At("HEAD"), cancellable = true)
    private static void accords$noSeasonalIce(Biome biome, BlockPos pos, LevelReader reader, CallbackInfoReturnable<Boolean> cir) {
        boolean warm = biome.warmEnoughToRain(pos);
        if (warm && reader instanceof ServerLevel level && level.getBlockState(pos).is(Blocks.ICE)) {
            level.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
        }
        cir.setReturnValue(warm);
    }
}
