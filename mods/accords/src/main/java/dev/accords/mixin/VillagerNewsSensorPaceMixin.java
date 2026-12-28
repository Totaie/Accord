package dev.accords.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.AbstractVillager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Villager News checks for every villager near a player, twenty times a second, whether somebody sneaks, wears iron or
 * holds a bucket (41 checks for each player). None of its reactions repeats sooner than after half a second, so every
 * villager looks around five times a second instead, each on its own tick.
 */
@Pseudo
@Mixin(targets = "com.javafied.villagernews.behavior.BehaviorSensors", remap = false)
public abstract class VillagerNewsSensorPaceMixin {

    @Inject(method = "sense", at = @At("HEAD"), cancellable = true, require = 0)
    private static void accords$takeTurns(ServerLevel level, AbstractVillager villager, @Coerce Object definition, long tick, CallbackInfo ci) {
        if (((tick + villager.getId()) & 3) != 0) {
            ci.cancel();
        }
    }
}
