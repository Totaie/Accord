package dev.accords.mixin;

import dev.accords.compat.AnimationLod;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Reuses Villager News' per-entity animation plan for a moment; see {@link AnimationLod}. */
@Pseudo
@Mixin(targets = "com.javafied.villagernews.client.bedrock.BedrockRuntime", remap = false)
public abstract class VillagerNewsLodMixin {

    @Inject(method = "evaluate", at = @At("HEAD"), cancellable = true, require = 0)
    private static void accords$reuse(Entity entity, String character, float partialTick, CallbackInfoReturnable<Object> cir) {
        Object plan = AnimationLod.reuse(entity, character);
        if (plan != null) {
            cir.setReturnValue(plan);
        }
    }

    @Inject(method = "evaluate", at = @At("RETURN"), require = 0)
    private static void accords$store(Entity entity, String character, float partialTick, CallbackInfoReturnable<Object> cir) {
        AnimationLod.store(entity, character, cir.getReturnValue());
    }
}
