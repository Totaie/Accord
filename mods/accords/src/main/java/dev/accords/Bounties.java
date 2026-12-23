package dev.accords;

import dev.accords.AccordsData.Bounty;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Bounties: hand items over to be paid to whoever kills a player. Several people can add to the same
 * head. The killer must be from another division, not an ally and not under treaty with the target.
 */
public final class Bounties {

    private Bounties() {
    }

    public static Component place(ServerPlayer placer, UUID target, String targetName) {
        MinecraftServer server = placer.getServer();
        if (!AccordsConfig.BOUNTIES.get()) {
            return Sieges.error("Bounties are switched off on this server.");
        }
        if (placer.getUUID().equals(target)) {
            return Sieges.error("You cannot put a bounty on yourself.");
        }
        ItemStack held = placer.getItemInHand(InteractionHand.MAIN_HAND);
        if (held.isEmpty()) {
            return Sieges.error("Hold the reward in your main hand: the whole stack is paid in.");
        }
        AccordsData data = AccordsData.get(server);
        ItemStack reward = held.copy();
        placer.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        data.bounties.add(new Bounty(target, placer.getUUID(), reward));
        data.setDirty();
        Accords.broadcast(server, Component.literal("💰 " + placer.getGameProfile().getName() + " put a bounty on "
                + targetName + ": " + reward.getCount() + "x ").withStyle(ChatFormatting.YELLOW)
                .append(reward.getHoverName())
                .append(Component.literal(". Total on their head: " + summary(data, target) + ".").withStyle(ChatFormatting.YELLOW)));
        return Component.literal("Bounty placed.").withStyle(ChatFormatting.YELLOW);
    }

    public static void onKill(ServerPlayer victim, ServerPlayer killer) {
        MinecraftServer server = victim.getServer();
        AccordsData data = AccordsData.get(server);
        if (data.bounties.stream().noneMatch(b -> b.target.equals(victim.getUUID()))) {
            return;
        }
        UUID kd = Divisions.of(server, killer.getUUID()).id();
        UUID vd = Divisions.of(server, victim.getUUID()).id();
        if (kd.equals(vd) || Divisions.allied(server, kd, vd) || Treaties.active(data, kd, vd, System.currentTimeMillis())) {
            return;
        }
        List<ItemStack> paid = new ArrayList<>();
        data.bounties.removeIf(b -> {
            if (!b.target.equals(victim.getUUID()) || b.placedBy.equals(killer.getUUID())) {
                return false;
            }
            paid.add(b.reward.copy());
            return true;
        });
        if (paid.isEmpty()) {
            return;
        }
        data.setDirty();
        for (ItemStack st : paid) {
            if (!killer.getInventory().add(st)) {
                killer.drop(st, false);
            }
        }
        Accords.broadcast(server, Component.literal("💰 " + killer.getGameProfile().getName() + " collected the bounty on "
                + victim.getGameProfile().getName() + ".").withStyle(ChatFormatting.GOLD));
    }

    public static Component list(MinecraftServer server) {
        AccordsData data = AccordsData.get(server);
        if (data.bounties.isEmpty()) {
            return Component.literal("No bounties.").withStyle(ChatFormatting.GRAY);
        }
        Map<UUID, Boolean> seen = new LinkedHashMap<>();
        data.bounties.forEach(b -> seen.put(b.target, true));
        var out = Component.literal("Bounties:").withStyle(ChatFormatting.YELLOW);
        for (UUID t : seen.keySet()) {
            out.append(Component.literal("\n  " + Divisions.playerName(server, t) + ": " + summary(data, t)).withStyle(ChatFormatting.GRAY));
        }
        return out;
    }

    private static String summary(AccordsData data, UUID target) {
        Map<String, Integer> totals = new LinkedHashMap<>();
        for (Bounty b : data.bounties) {
            if (b.target.equals(target)) {
                totals.merge(b.reward.getHoverName().getString(), b.reward.getCount(), Integer::sum);
            }
        }
        List<String> parts = new ArrayList<>();
        totals.forEach((k, v) -> parts.add(v + "x " + k));
        return String.join(", ", parts);
    }
}
