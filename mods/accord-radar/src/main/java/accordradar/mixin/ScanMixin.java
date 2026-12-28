package accordradar.mixin;

import accordradar.HangingRadar;
import com.happysg.radar.block.radar.behavior.SkyRadarScanningBehavior;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.contraptions.ControlledContraptionEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** A hanging Sky Radar sees what is level with it or lower, and radar warning receivers down there notice it. */
@Mixin(value = SkyRadarScanningBehavior.class, remap = false)
abstract class ScanMixin {

    @Shadow @Final private SmartBlockEntity radarEntity;
    @Shadow private Vec3 scanPos;

    @Unique
    private boolean accordradar$hangs() {
        return radarEntity instanceof HangingRadar radar && radar.accordradar$hangs();
    }

    /** These three only use the height to refuse what is lower than the radar, so a mirrored height turns the rule round. */
    @ModifyVariable(method = {"isInFovAndRange(Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;)Z",
            "isInSkyRadarVolume(Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;)Z",
            "isInPassiveRwrSkyRadarVolume(Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;)Z"},
            at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private Vec3 accordradar$mirror(Vec3 target, @Local(argsOnly = true, ordinal = 1) Vec3 radar) {
        return accordradar$hangs() ? new Vec3(target.x, 2 * radar.y - target.y, target.z) : target;
    }

    /** The ground is full of animals, monsters, items and machines; a long line of sight to each of them would cost too much. */
    @WrapOperation(method = "scanForEntityTracks", at = @At(value = "INVOKE",
            target = "Lcom/happysg/radar/block/radar/behavior/SkyRadarScanningBehavior;isInSkyRadarVolume(Lnet/minecraft/world/phys/Vec3;)Z"))
    private boolean accordradar$skipGroundClutter(SkyRadarScanningBehavior self, Vec3 target, Operation<Boolean> original, @Local Entity entity) {
        if (accordradar$hangs() && (entity instanceof Mob || entity instanceof ItemEntity || entity instanceof ControlledContraptionEntity)) return false;
        return original.call(self, target);
    }

    @ModifyReturnValue(method = "getRadarAABB", at = @At("RETURN"))
    private AABB accordradar$below(AABB box) {
        return accordradar$hangs() ? new AABB(box.minX, -300000, box.minZ, box.maxX, scanPos.y, box.maxZ) : box;
    }
}
