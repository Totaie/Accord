package dev.accords;

import dev.accords.AccordsData.Offer;
import dev.accords.AccordsData.Treaty;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;

import java.util.UUID;

/**
 * Non-aggression treaties. While one stands, neither side can besiege the other or join a siege against
 * it. Either side may break it, but only with public notice.
 */
public final class Treaties {

    private static final long OFFER_MS = 86_400_000L;

    private Treaties() {
    }

    public static boolean active(AccordsData data, UUID a, UUID b, long now) {
        for (Treaty t : data.treaties) {
            if (t.involves(a, b) && t.endsAt > now) {
                return true;
            }
        }
        return false;
    }

    /** Offers a treaty, or accepts one if the other side already offered. */
    public static Component offer(MinecraftServer server, UUID from, UUID to) {
        AccordsData data = AccordsData.get(server);
        long now = System.currentTimeMillis();
        String fromName = Sieges.name(server, from);
        String toName = Sieges.name(server, to);
        if (from.equals(to)) {
            return Sieges.error("That is your own division.");
        }
        if (active(data, from, to, now)) {
            return Sieges.error("You already have a treaty with " + toName + ".");
        }
        for (AccordsData.Siege s : data.sieges.values()) {
            if ((s.sides().contains(from) && s.defender.equals(to)) || (s.sides().contains(to) && s.defender.equals(from))) {
                return Sieges.error("You are at war with " + toName + ". Make peace once the siege is over.");
            }
        }
        data.offers.removeIf(o -> now - o.at() > OFFER_MS);
        Offer theirs = null;
        for (Offer o : data.offers) {
            if (o.from().equals(to) && o.to().equals(from)) {
                theirs = o;
            }
        }
        if (theirs != null) {
            data.offers.remove(theirs);
            long ends = now + AccordsConfig.TREATY_DAYS.get() * 86_400_000L;
            data.treaties.add(new Treaty(from, to, ends));
            data.setDirty();
            Accords.broadcast(server, Component.literal("⚖ " + fromName + " and " + toName + " signed a treaty of non-aggression for "
                    + AccordsConfig.TREATY_DAYS.get() + " days.").withStyle(ChatFormatting.AQUA));
            return Component.literal("Treaty signed.").withStyle(ChatFormatting.AQUA);
        }
        data.offers.removeIf(o -> o.from().equals(from) && o.to().equals(to));
        data.offers.add(new Offer(from, to, now));
        data.setDirty();
        Divisions.online(server, to).forEach(p -> p.sendSystemMessage(Component.literal("⚖ " + fromName
                + " offers your division a treaty of non-aggression. Any of you can accept with /accords treaty offer <one of them> within a day.")
                .withStyle(ChatFormatting.AQUA)));
        return Component.literal("Offer sent to " + toName + ". It stands for a day.").withStyle(ChatFormatting.AQUA);
    }

    public static Component breakTreaty(MinecraftServer server, UUID from, UUID to) {
        AccordsData data = AccordsData.get(server);
        long now = System.currentTimeMillis();
        for (Treaty t : data.treaties) {
            if (t.involves(from, to) && t.endsAt > now) {
                if (t.broken) {
                    return Sieges.error("Notice has already been given; it ends in " + Sieges.duration(t.endsAt - now) + ".");
                }
                t.broken = true;
                t.endsAt = Math.min(t.endsAt, now + AccordsConfig.minutes(AccordsConfig.TREATY_NOTICE_MINUTES));
                data.setDirty();
                Accords.broadcast(server, Component.literal("⚖ " + Sieges.name(server, from) + " has given notice to break its treaty with "
                        + Sieges.name(server, to) + ". It ends in " + Sieges.duration(t.endsAt - now) + ".")
                        .withStyle(ChatFormatting.DARK_AQUA));
                return Component.literal("Notice given.").withStyle(ChatFormatting.DARK_AQUA);
            }
        }
        return Sieges.error("You have no treaty with " + Sieges.name(server, to) + ".");
    }

    public static void tick(MinecraftServer server) {
        AccordsData data = AccordsData.get(server);
        long now = System.currentTimeMillis();
        boolean removed = data.treaties.removeIf(t -> {
            if (t.endsAt > now) {
                return false;
            }
            Accords.broadcast(server, Component.literal("⚖ The treaty between " + Sieges.name(server, t.a) + " and "
                    + Sieges.name(server, t.b) + " has ended.").withStyle(ChatFormatting.DARK_AQUA));
            return true;
        });
        if (removed) {
            data.setDirty();
        }
    }
}
