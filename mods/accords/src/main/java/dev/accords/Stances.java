package dev.accords;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import xaero.pac.common.server.api.OpenPACServerAPI;
import xaero.pac.common.server.parties.party.api.IServerPartyAPI;

import java.util.UUID;

/**
 * Peaceful or open to war. With the default settings every division starts peaceful: it cannot be besieged and
 * cannot besiege anyone, so builders and farmers never have to think about sieges. A division that wants the
 * politics with teeth opens itself to war; that takes public notice (a day), so nobody opens up just to strike.
 * Going back to peace is immediate, but not during a siege, not while resting after one, and not in the first
 * days after opening, so stances can't be flipped to dodge a fight.
 */
public final class Stances {

    private Stances() {
    }

    public static boolean atWar(MinecraftServer server, UUID division) {
        return AccordsData.get(server).atWar(division, System.currentTimeMillis());
    }

    /** Party owner, or a player on their own. */
    private static boolean mayDecide(MinecraftServer server, ServerPlayer player, Divisions.Division d) {
        if (!d.party()) {
            return true;
        }
        IServerPartyAPI party = OpenPACServerAPI.get(server).getPartyManager().getPartyById(d.id());
        return party != null && party.getOwner() != null && player.getUUID().equals(party.getOwner().getUUID());
    }

    public static Component describe(MinecraftServer server, UUID division) {
        if (!Divisions.claimsOn()) {
            return Component.translatable("accords.stance.no_claims").withStyle(ChatFormatting.GRAY);
        }
        AccordsData data = AccordsData.get(server);
        long now = System.currentTimeMillis();
        if (data.atWar(division, now)) {
            return Component.translatable("accords.stance.is_war").withStyle(ChatFormatting.RED);
        }
        Long pending = data.openToWar.get(division);
        if (pending != null && pending > now) {
            return Component.translatable("accords.stance.pending", Sieges.duration(pending - now)).withStyle(ChatFormatting.GOLD);
        }
        return Component.translatable("accords.stance.is_peace").withStyle(ChatFormatting.GREEN);
    }

    public static Component openToWar(ServerPlayer player) {
        if (!Divisions.claimsOn()) {
            return Component.translatable("accords.stance.no_claims").withStyle(ChatFormatting.GRAY);
        }
        MinecraftServer server = player.server;
        Divisions.Division d = Divisions.of(server, player.getUUID());
        if (!mayDecide(server, player, d)) {
            return Component.translatable("accords.stance.owner_only").withStyle(ChatFormatting.RED);
        }
        AccordsData data = AccordsData.get(server);
        long now = System.currentTimeMillis();
        if (data.atWar(d.id(), now)) {
            return Component.translatable("accords.stance.already_war").withStyle(ChatFormatting.YELLOW);
        }
        long notice = AccordsConfig.minutes(AccordsConfig.WAR_NOTICE_MINUTES);
        data.peaceful.remove(d.id());
        if (AccordsConfig.PEACEFUL_BY_DEFAULT.get()) {
            Long pending = data.openToWar.get(d.id());
            if (pending != null && pending > now) {
                return Component.translatable("accords.stance.pending", Sieges.duration(pending - now)).withStyle(ChatFormatting.GOLD);
            }
            data.openToWar.put(d.id(), now + notice);
        }
        data.setDirty();
        Accords.broadcast(server, Component.translatable("accords.stance.announce_war", d.name(), Sieges.duration(notice))
                .withStyle(ChatFormatting.RED));
        return Component.translatable("accords.stance.war_set", Sieges.duration(notice)).withStyle(ChatFormatting.GOLD);
    }

    public static Component makePeace(ServerPlayer player) {
        MinecraftServer server = player.server;
        Divisions.Division d = Divisions.of(server, player.getUUID());
        if (!mayDecide(server, player, d)) {
            return Component.translatable("accords.stance.owner_only").withStyle(ChatFormatting.RED);
        }
        AccordsData data = AccordsData.get(server);
        long now = System.currentTimeMillis();
        Long pending = data.openToWar.get(d.id());
        if (!data.atWar(d.id(), now)) {
            if (pending != null) {
                data.openToWar.remove(d.id());
                data.setDirty();
                return Component.translatable("accords.stance.cancelled").withStyle(ChatFormatting.GREEN);
            }
            return Component.translatable("accords.stance.already_peace").withStyle(ChatFormatting.YELLOW);
        }
        for (AccordsData.Siege s : data.sieges.values()) {
            if (s.sides().contains(d.id())) {
                return Component.translatable("accords.stance.in_siege").withStyle(ChatFormatting.RED);
            }
        }
        Long cd = data.cooldownUntil.get(d.id());
        if (cd != null && cd > now) {
            return Component.translatable("accords.stance.resting", Sieges.duration(cd - now)).withStyle(ChatFormatting.RED);
        }
        long minOpen = AccordsConfig.minutes(AccordsConfig.MIN_WAR_MINUTES);
        if (pending != null && now - pending < minOpen) {
            return Component.translatable("accords.stance.too_soon", Sieges.duration(minOpen - (now - pending)))
                    .withStyle(ChatFormatting.RED);
        }
        data.openToWar.remove(d.id());
        if (!AccordsConfig.PEACEFUL_BY_DEFAULT.get()) {
            data.peaceful.put(d.id(), now);
        }
        data.setDirty();
        Accords.broadcast(server, Component.translatable("accords.stance.announce_peace", d.name()).withStyle(ChatFormatting.GREEN));
        return Component.translatable("accords.stance.peace_set").withStyle(ChatFormatting.GREEN);
    }
}
