package dev.accords.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.accords.Patience;
import net.minecraft.Util;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Waits longer for a game that is still loading: see {@link Patience}. */
@Mixin(ServerCommonPacketListenerImpl.class)
public abstract class JoinPatienceMixin {
    @Shadow private long keepAliveTime;

    @WrapWithCondition(method = "keepConnectionAlive", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/network/ServerCommonPacketListenerImpl;disconnect(Lnet/minecraft/network/chat/Component;)V"))
    private boolean accords$stillLoading(ServerCommonPacketListenerImpl self, Component reason) {
        return !(self instanceof ServerGamePacketListenerImpl game) || !Patience.allows(game.player.getUUID(), Util.getMillis() - keepAliveTime);
    }
}
