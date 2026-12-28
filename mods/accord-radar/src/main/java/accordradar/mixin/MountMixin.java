package accordradar.mixin;

import accordradar.AccordRadar;
import accordradar.HangingRadar;
import com.happysg.radar.block.radar.receiver.AbstractRadarFrame;
import com.happysg.radar.block.radar.receiver.RadarReceiverBlock;
import com.happysg.radar.block.radar.skyradar.SkyRadarBlockEntity;
import com.happysg.radar.block.radar.skyradar.SkyRadarContraption;
import com.happysg.radar.block.radar.skyradar.SkyRadarContraptionEntity;
import com.happysg.radar.compat.vs2.SableUtils;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A Sky Radar whose dishes start two blocks below the mount (and not two above) hangs. There is no block state for it, so
 * players need nothing new; their game only draws the mount itself the usual way up. Not on ships.
 */
@Mixin(value = SkyRadarBlockEntity.class, remap = false)
abstract class MountMixin extends KineticBlockEntity implements HangingRadar {

    @Shadow private boolean running;
    @Shadow private SkyRadarContraptionEntity movedContraption;
    @Unique private boolean accordradar$hangs;

    private MountMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public boolean accordradar$hangs() {
        return accordradar$hangs;
    }

    @Unique
    private boolean accordradar$dishAt(BlockPos pos) {
        Block block = level.getBlockState(pos).getBlock();
        return block instanceof RadarReceiverBlock || block instanceof AbstractRadarFrame;
    }

    /** Looks where the dishes are, as long as they are blocks. A change moves the shaft to the other side. */
    @Unique
    private void accordradar$look() {
        if (level == null || level.isClientSide || running || movedContraption != null) return;
        boolean now = accordradar$dishAt(worldPosition.below(2)) && !accordradar$dishAt(worldPosition.above(2))
                && !SableUtils.isBlockInShipyard(level, worldPosition);
        if (now == accordradar$hangs) return;
        detachKinetics();
        removeSource();
        accordradar$hangs = now;
        attachKinetics();
        setChanged();
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void accordradar$tick(CallbackInfo info) {
        if (level != null && level.getGameTime() % 5 == 0) accordradar$look();
    }

    @Inject(method = "tryAssemble", at = @At("HEAD"))
    private void accordradar$beforeAssembly(CallbackInfoReturnable<Boolean> info) {
        accordradar$look();
    }

    @WrapOperation(method = "createContraption", at = @At(value = "INVOKE",
            target = "Lcom/happysg/radar/block/radar/skyradar/SkyRadarContraption;assemble(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Z"))
    private boolean accordradar$assembleBelow(SkyRadarContraption dishes, Level level, BlockPos pos, Operation<Boolean> original) {
        if (accordradar$hangs) ((FacingAccessor) dishes).accordradar$setFacing(Direction.DOWN);
        return original.call(dishes, level, pos);
    }

    @WrapOperation(method = "createContraption", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;above(I)Lnet/minecraft/core/BlockPos;"))
    private BlockPos accordradar$turnBelow(BlockPos pos, int distance, Operation<BlockPos> original) {
        return accordradar$hangs ? pos.below(distance) : original.call(pos, distance);
    }

    @ModifyReturnValue(method = "getRange", at = @At("RETURN"))
    private float accordradar$range(float range) {
        return accordradar$hangs ? Math.min(range, AccordRadar.maxRange()) : range;
    }

    @Inject(method = "read", at = @At("HEAD"))
    private void accordradar$read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket, CallbackInfo info) {
        accordradar$hangs = tag.getBoolean("AccordHangs");
    }

    @Inject(method = "write", at = @At("TAIL"))
    private void accordradar$write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket, CallbackInfo info) {
        if (accordradar$hangs) tag.putBoolean("AccordHangs", true);
    }
}
