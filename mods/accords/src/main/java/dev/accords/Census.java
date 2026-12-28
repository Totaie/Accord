package dev.accords;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The public ranking. Power is land plus people; the clear leader is the Hegemon, and the siege rules
 * lean against it. Recounted at most once a minute.
 */
public final class Census {

    public record Entry(Divisions.Division division, int claims, int members, int power) {
    }

    private static List<Entry> entries = List.of();
    private static UUID hegemon;
    private static long countedAt = Long.MIN_VALUE;

    private Census() {
    }

    public static synchronized List<Entry> entries(MinecraftServer server) {
        refresh(server, false);
        return entries;
    }

    @Nullable
    public static synchronized UUID hegemon(MinecraftServer server) {
        refresh(server, false);
        return hegemon;
    }

    public static int power(MinecraftServer server, UUID division) {
        for (Entry e : entries(server)) {
            if (e.division().id().equals(division)) {
                return e.power();
            }
        }
        return AccordsConfig.MEMBER_POWER.get() * Divisions.memberCount(server, division);
    }

    public static synchronized void refresh(MinecraftServer server, boolean force) {
        long now = System.currentTimeMillis();
        if (!force && now - countedAt < 60_000L) {
            return;
        }
        boolean first = countedAt == Long.MIN_VALUE;
        countedAt = now;
        Map<UUID, Integer> claims = Divisions.claimCounts(server);
        List<Entry> out = new ArrayList<>();
        for (Divisions.Division d : Divisions.all(server).values()) {
            int c = claims.getOrDefault(d.id(), 0);
            int m = Divisions.memberCount(server, d.id());
            out.add(new Entry(d, c, m, c + m * AccordsConfig.MEMBER_POWER.get()));
        }
        out.sort(Comparator.comparingInt(Entry::power).reversed());
        entries = List.copyOf(out);

        UUID next = null;
        if (!out.isEmpty() && Divisions.claimsOn()) {
            Entry top = out.get(0);
            int second = out.size() > 1 ? out.get(1).power() : 0;
            if (top.power() >= AccordsConfig.HEGEMON_MIN_POWER.get()
                    && top.power() >= second * AccordsConfig.HEGEMON_LEAD.get()) {
                next = top.division().id();
            }
        }
        if (first) {
            // no announcement for the count made at server start
        } else if (next != null && !next.equals(hegemon)) {
            String name = out.get(0).division().name();
            Accords.broadcast(server, Component.literal("⚖ " + name + " is now the Hegemon: the strongest division by far. ")
                    .withStyle(ChatFormatting.GOLD)
                    .append(Component.literal("Sieges against them get shorter notice and bigger zones; their own sieges get longer notice.")
                            .withStyle(ChatFormatting.GRAY)));
        } else if (next == null && hegemon != null) {
            Accords.broadcast(server, Component.literal("⚖ There is no Hegemon any more: power is balanced again.")
                    .withStyle(ChatFormatting.GOLD));
        }
        hegemon = next;
    }

    public static synchronized void reset() {
        entries = List.of();
        hegemon = null;
        countedAt = Long.MIN_VALUE;
    }
}
