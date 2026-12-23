package dev.accords.mixin;

import dev.accords.AccordsConfig;
import dev.accords.Sieges;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Open Parties and Claims decides player protection in these three checks (true = protected, cancel).
 * The chunk-access override that opens a siege zone for blocks does not reach them, so without this a
 * defender standing in their own claim could never be hurt during a siege. Only player-vs-player hits
 * inside an active siege zone are let through; everything else goes to OPAC unchanged.
 */
@Pseudo
@Mixin(targets = "xaero.pac.common.event.CommonEvents", remap = false)
public abstract class OpacPlayerProtectionMixin {

    @Inject(method = "onLivingHurt", at = @At("HEAD"), cancellable = true, require = 0)
    private void accords$siegeHurt(DamageSource source, Entity target, CallbackInfoReturnable<Boolean> cir) {
        if (open(source.getEntity(), target)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "onEntityAttack", at = @At("HEAD"), cancellable = true, require = 0)
    private void accords$siegeAttack(Player attacker, Entity target, CallbackInfoReturnable<Boolean> cir) {
        if (open(attacker, target)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "onProjectileImpact", at = @At("HEAD"), cancellable = true, require = 0)
    private void accords$siegeShot(HitResult hit, Projectile projectile, CallbackInfoReturnable<Boolean> cir) {
        if (hit instanceof EntityHitResult e && open(projectile.getOwner(), e.getEntity())) {
            cir.setReturnValue(false);
        }
    }

    private static boolean open(Entity attacker, Entity target) {
        return attacker instanceof Player a && target instanceof Player t && a != t
                && !t.level().isClientSide() && AccordsConfig.SIEGE_PVP.get()
                && Sieges.pvpOpen(t.level().dimension().location(), t.blockPosition(), a.getUUID(), t.getUUID());
    }
}
