package accordserver.mixin;

import accordserver.LiquidFuel;
import accordserver.Ships;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.simulated_team.simulated.content.blocks.portable_engine.PortableEngineBlockEntity;
import dev.simulated_team.simulated.content.blocks.portable_engine.PortableEngineInventory;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Liquid fuel; and an engine on a resting ship finds no next piece of fuel, so it stops when the fire is out. */
@Mixin(value = PortableEngineBlockEntity.class, remap = false)
public abstract class EngineMixin {

    @Inject(method = "tick", at = @At("HEAD"))
    private void accordserver$sip(CallbackInfo ci) {
        LiquidFuel.sip((PortableEngineBlockEntity) (Object) this);
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Ldev/simulated_team/simulated/content/blocks/portable_engine/PortableEngineInventory;isEmpty()Z"))
    private boolean accordserver$rest(PortableEngineInventory fuel, Operation<Boolean> original) {
        return original.call(fuel) || Ships.resting((BlockEntity) (Object) this);
    }
}
