package dev.accords.mixin;

import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Create Propulsion 2.1: a thruster that is being unloaded leaves its redstone link network, gets "no signal" from it and
 * then asks the blocks around it for power. At a chunk border that loads the next chunk again, and while the server
 * stops it waits for that chunk forever: the world is never saved. A thruster on its way out needs no signal any more.
 */
@Pseudo
@Mixin(targets = "dev.propulsionteam.propulsionsimulated.content.thruster.vector_thruster.VectorRedstoneLinkBehaviour", remap = false)
public abstract class PropulsionLinkUnloadMixin {

    @Unique
    private boolean accords$leaving;

    @Inject(method = "initialize", at = @At("HEAD"), remap = false)
    private void accords$comes(CallbackInfo info) {
        accords$leaving = false;
    }

    @Inject(method = "unload", at = @At("HEAD"), remap = false)
    private void accords$goes(CallbackInfo info) {
        accords$leaving = true;
    }

    @Inject(method = "setReceivedStrength", at = @At("HEAD"), cancellable = true, remap = false)
    private void accords$noSignalOnTheWayOut(int strength, CallbackInfo info) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (accords$leaving || server != null && !server.isRunning()) {
            info.cancel();
        }
    }
}
