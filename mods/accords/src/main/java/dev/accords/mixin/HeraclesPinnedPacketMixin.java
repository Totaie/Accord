package dev.accords.mixin;

import earth.terrarium.heracles.client.handlers.ClientQuests;
import earth.terrarium.heracles.common.handlers.progress.QuestProgress;
import earth.terrarium.heracles.common.network.packets.pinned.SyncPinnedQuestsPacket;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Heracles 2.0.3 bug: its pinned-quests packet reads a quest's progress only if the client already knows that
 * quest, leaving the bytes unread otherwise, and Netty then disconnects the player ("larger than I expected").
 * Its own login sends pins before the quest list, so a player with any pinned quest could be kicked on joining.
 * This always reads the progress, and drops only that entry. dev.accords.Guide re-sends the pin just after login.
 */
@Pseudo
@Mixin(targets = "earth.terrarium.heracles.common.network.packets.pinned.SyncPinnedQuestsPacket$Type", remap = false)
public abstract class HeraclesPinnedPacketMixin {

    @Inject(method = "decode(Lnet/minecraft/network/RegistryFriendlyByteBuf;)Learth/terrarium/heracles/common/network/packets/pinned/SyncPinnedQuestsPacket;",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void accords$readAlways(RegistryFriendlyByteBuf buffer, CallbackInfoReturnable<SyncPinnedQuestsPacket> cir) {
        Map<String, QuestProgress> quests = new LinkedHashMap<>();
        int size = buffer.readVarInt();
        for (int i = 0; i < size; i++) {
            String id = buffer.readUtf();
            CompoundTag progress = buffer.readNbt();
            ClientQuests.get(id).ifPresent(entry -> quests.put(id, new QuestProgress(entry.value(), progress)));
        }
        cir.setReturnValue(new SyncPinnedQuestsPacket(quests));
    }
}
