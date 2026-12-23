package dev.accords.mixin;

import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Villager News hands every player its handbook. The pack has its own guide, so the first thing in a new
 * player's inventory shouldn't be a manual for villager dialogue. Still craftable (3 paper) for anyone curious.
 */
@Pseudo
@Mixin(targets = "com.javafied.villagernews.dialog.VillagerItemReactions", remap = false)
public abstract class VillagerNewsNoBookMixin {

    @Inject(method = "giveHandbookOnce", at = @At("HEAD"), cancellable = true, require = 0)
    private static void accords$noBook(ServerPlayer player, CallbackInfo ci) {
        ci.cancel();
    }
}
