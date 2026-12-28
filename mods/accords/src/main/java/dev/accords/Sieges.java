package dev.accords;

import dev.accords.AccordsData.Phase;
import dev.accords.AccordsData.Siege;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Siege rules. A Siege Standard planted in wilderness next to a rival's land declares a siege; after
 * public notice, and only once a defender is online, the attackers (and any division that joined
 * them) may enter, break and blast the defender's claims near the standard until the timer runs out
 * or the standard falls.
 */
public final class Sieges {

    /** Snapshot read by the OPAC hook on any thread: dimension -> chunk -> players allowed in. */
    private static volatile Map<ResourceLocation, Map<Long, Set<UUID>>> zones = Collections.emptyMap();
    private static final Map<UUID, ServerBossEvent> BARS = new HashMap<>();
    private static long zonesBuiltAt;

    private Sieges() {
    }

    // ------------------------------------------------------------------ queries used by the OPAC hooks

    public static boolean allowed(ResourceLocation dim, int cx, int cz, @Nullable UUID player) {
        if (player == null) {
            return false;
        }
        Map<Long, Set<UUID>> d = zones.get(dim);
        if (d == null) {
            return false;
        }
        Set<UUID> who = d.get(ChunkPos.asLong(cx, cz));
        return who != null && who.contains(player);
    }

    public static boolean inZone(ResourceLocation dim, int cx, int cz) {
        Map<Long, Set<UUID>> d = zones.get(dim);
        return d != null && d.containsKey(ChunkPos.asLong(cx, cz));
    }

    public static boolean anyZone(ResourceLocation dim) {
        return zones.containsKey(dim);
    }

    /**
     * Whether a player may hurt another player despite claim protection: the target stands in an active
     * siege zone and one of the two is on the attacking side there (attackers hit defenders, defenders
     * hit back). Third parties wandering in stay under the normal claim rules.
     */
    public static boolean pvpOpen(ResourceLocation dim, BlockPos target, UUID a, UUID b) {
        Map<Long, Set<UUID>> d = zones.get(dim);
        if (d == null) {
            return false;
        }
        Set<UUID> who = d.get(ChunkPos.asLong(target.getX() >> 4, target.getZ() >> 4));
        return who != null && (who.contains(a) || who.contains(b));
    }

    // ------------------------------------------------------------------ declaring and joining

    /** Tries to declare a siege from a standard about to be placed. Returns an error, or null if declared. */
    @Nullable
    public static Component declare(ServerPlayer placer, ServerLevel level, BlockPos pos) {
        MinecraftServer server = level.getServer();
        AccordsData data = AccordsData.get(server);
        long now = System.currentTimeMillis();
        ResourceLocation dim = level.dimension().location();
        ChunkPos here = new ChunkPos(pos);

        if (!Divisions.claimsOn()) {
            return error("Land can't be claimed on this server, so there is nothing to besiege.");
        }
        if (Divisions.isClaimed(server, dim, here.x, here.z)) {
            return error("Plant the standard in wilderness, not in claimed land.");
        }
        Divisions.Division attacker = Divisions.of(server, placer.getUUID());

        int reach = AccordsConfig.STANDARD_REACH.get();
        Divisions.Division target = null;
        int best = Integer.MAX_VALUE;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                Divisions.Division owner = Divisions.claimOwner(server, dim, here.x + dx, here.z + dz);
                if (owner == null || owner.id().equals(attacker.id())) {
                    continue;
                }
                int dist = dx * dx + dz * dz;
                if (dist < best && !Divisions.allied(server, attacker.id(), owner.id())) {
                    best = dist;
                    target = owner;
                }
            }
        }
        if (target == null) {
            return error("No rival claims within " + reach + " chunks. Plant the standard right at their border.");
        }
        for (Siege s : data.sieges.values()) {
            if (s.sides().contains(attacker.id())) {
                return error("Your division is already in a siege.");
            }
            if (s.defender.equals(target.id())) {
                return error(target.name() + " is already under siege. Right-click that standard (" + at(s) + ") to join it.");
            }
        }
        Long cd = data.cooldownUntil.get(attacker.id());
        if (cd != null && cd > now) {
            return error("Your division must rest before another siege: " + duration(cd - now) + " left.");
        }
        Long imm = data.immuneUntil.get(target.id());
        if (imm != null && imm > now) {
            return error(target.name() + " is recovering from a siege: immune for " + duration(imm - now) + ".");
        }
        if (Treaties.active(data, attacker.id(), target.id(), now)) {
            return error("You have a treaty with " + target.name() + ". Break it first (/accords treaty break) and wait out the notice.");
        }
        if (!data.atWar(attacker.id(), now)) {
            return Component.translatable("accords.stance.cannot_attack").withStyle(ChatFormatting.RED);
        }
        if (!data.atWar(target.id(), now)) {
            return Component.translatable("accords.stance.target_peaceful", target.name()).withStyle(ChatFormatting.RED);
        }
        UUID hegemon = Census.hegemon(server);
        boolean vsHegemon = target.id().equals(hegemon);
        Component shield = underdogShield(server, data, attacker, target, vsHegemon, now);
        if (shield != null) {
            return shield;
        }
        boolean byHegemon = attacker.id().equals(hegemon);
        long warning = AccordsConfig.minutes(vsHegemon ? AccordsConfig.WARNING_MINUTES_VS_HEGEMON
                : byHegemon ? AccordsConfig.WARNING_MINUTES_BY_HEGEMON : AccordsConfig.WARNING_MINUTES);

        Siege s = new Siege(UUID.randomUUID(), attacker.id(), target.id(), dim, pos.immutable(), now, now + warning, byHegemon, vsHegemon);
        data.sieges.put(s.id, s);
        data.setDirty();

        MutableComponent msg = Component.literal("⚔ " + attacker.name() + " declares a siege on " + target.name())
                .withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
                .append(Component.literal(" at " + at(s) + ". It begins in " + duration(warning)
                        + " (once a defender is online) and lasts " + duration(s.durationMs())
                        + ". Break the standard to call it off; other divisions can right-click it to join.")
                        .withStyle(ChatFormatting.GRAY).withStyle(st -> st.withBold(false)));
        if (vsHegemon) {
            msg.append(Component.literal(" The Hegemon is the target: shorter notice, wider zone.").withStyle(ChatFormatting.GOLD));
        } else if (byHegemon) {
            msg.append(Component.literal(" The Hegemon is the attacker: longer notice, narrower zone.").withStyle(ChatFormatting.GOLD));
        }
        Accords.broadcast(server, msg);
        for (ServerPlayer p : Divisions.online(server, target.id())) {
            p.playNotifySound(SoundEvents.RAID_HORN.value(), SoundSource.MASTER, 1.0F, 1.0F);
            Notes.fire(p, "event", "siege_target");
        }
        return null;
    }

    /** Divisions much smaller than the attacker cannot be sieged by it, unless they struck first. */
    @Nullable
    private static Component underdogShield(MinecraftServer server, AccordsData data, Divisions.Division attacker,
                                            Divisions.Division target, boolean vsHegemon, long now) {
        if (vsHegemon) {
            return null;
        }
        int pa = Census.power(server, attacker.id());
        int pt = Census.power(server, target.id());
        if (pt >= pa * AccordsConfig.UNDERDOG_RATIO.get()) {
            return null;
        }
        Long provoked = data.history.get(target.id() + ">" + attacker.id());
        if (provoked != null && now - provoked < AccordsConfig.PROVOCATION_DAYS.get() * 86_400_000L) {
            return null;
        }
        return error("The Accords shield " + target.name() + ": their power (" + pt + ") is under a third of yours (" + pa
                + "). You may only answer them if they besiege you first.");
    }

    public static void join(ServerPlayer player, ServerLevel level, BlockPos pos) {
        MinecraftServer server = level.getServer();
        AccordsData data = AccordsData.get(server);
        Siege s = at(data, level.dimension().location(), pos);
        if (s == null) {
            return;
        }
        long now = System.currentTimeMillis();
        Divisions.Division j = Divisions.of(server, player.getUUID());
        Divisions.Division defender = Divisions.byId(server, s.defender);
        String defName = defender == null ? "the defenders" : defender.name();
        if (s.sides().contains(j.id())) {
            player.sendSystemMessage(status(server, s));
            return;
        }
        if (j.id().equals(s.defender) || Divisions.allied(server, j.id(), s.defender)) {
            player.sendSystemMessage(Component.literal("This standard besieges " + defName + ". Break it to end the siege.")
                    .withStyle(ChatFormatting.YELLOW));
            return;
        }
        if (Treaties.active(data, j.id(), s.defender, now)) {
            player.sendSystemMessage(error("You have a treaty with " + defName + "."));
            return;
        }
        if (!data.atWar(j.id(), now)) {
            player.sendSystemMessage(Component.translatable("accords.stance.cannot_attack").withStyle(ChatFormatting.RED));
            return;
        }
        if (defender != null) {
            Component shield = underdogShield(server, data, j, defender, s.vsHegemon, now);
            if (shield != null) {
                player.sendSystemMessage(shield);
                return;
            }
        }
        for (Siege other : data.sieges.values()) {
            if (other != s && other.sides().contains(j.id())) {
                player.sendSystemMessage(error("Your division is already in another siege."));
                return;
            }
        }
        s.joined.add(j.id());
        data.setDirty();
        zonesBuiltAt = 0;
        Accords.broadcast(server, Component.literal("⚔ " + j.name() + " joins the siege of " + defName
                + " (zone now " + s.radius() + " chunks).").withStyle(ChatFormatting.RED));
    }

    // ------------------------------------------------------------------ lifecycle

    public static void tick(MinecraftServer server) {
        AccordsData data = AccordsData.get(server);
        long now = System.currentTimeMillis();
        boolean changed = false;
        for (Siege s : data.sieges.values().toArray(new Siege[0])) {
            ServerLevel level = level(server, s.dim);
            if (level == null) {
                finish(server, data, s, "its dimension is gone", false);
                continue;
            }
            if (s.phase != Phase.ACTIVE && level.isLoaded(s.standard)
                    && !level.getBlockState(s.standard).is(Accords.SIEGE_STANDARD.get())) {
                finish(server, data, s, "the standard is gone", false);
                continue;
            }
            switch (s.phase) {
                case WARNING, WAITING -> {
                    if (now < s.startsAt) {
                        break;
                    }
                    if (!Divisions.online(server, s.defender).isEmpty()) {
                        activate(server, data, s, now);
                        changed = true;
                    } else if (s.phase == Phase.WARNING) {
                        s.phase = Phase.WAITING;
                        data.setDirty();
                        Accords.broadcast(server, Component.literal("⚔ The siege of " + name(server, s.defender)
                                + " will begin as soon as one of them comes online.").withStyle(ChatFormatting.GRAY));
                    } else if (now > s.startsAt + AccordsConfig.minutes(AccordsConfig.DEFENDER_WAIT_MINUTES)) {
                        lapse(server, data, s, level);
                        changed = true;
                    }
                }
                case ACTIVE -> {
                    if (now >= s.activeSince + s.durationMs()) {
                        finish(server, data, s, "time ran out: " + name(server, s.defender) + " held", true);
                        changed = true;
                    }
                }
            }
        }
        if (changed || now - zonesBuiltAt > 60_000L) {
            rebuildZones(server, data);
            zonesBuiltAt = now;
        }
        updateBars(server, data, now);
    }

    private static void activate(MinecraftServer server, AccordsData data, Siege s, long now) {
        s.phase = Phase.ACTIVE;
        s.activeSince = now;
        data.history.put(s.attacker + ">" + s.defender, now);
        for (UUID j : s.joined) {
            data.history.put(j + ">" + s.defender, now);
        }
        data.setDirty();
        Accords.broadcast(server, Component.literal("⚔ The siege of " + name(server, s.defender) + " has begun!")
                .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD)
                .append(Component.literal(" For " + duration(s.durationMs()) + " the attackers may enter, break and blast their claims within "
                        + s.radius() + " chunks of the standard at " + at(s) + ". Topple the standard to end it.")
                        .withStyle(ChatFormatting.GRAY).withStyle(st -> st.withBold(false))));
        for (UUID side : s.sides()) {
            Divisions.online(server, side).forEach(p -> p.playNotifySound(SoundEvents.RAID_HORN.value(), SoundSource.MASTER, 1.0F, 0.8F));
        }
        Divisions.online(server, s.defender).forEach(p -> p.playNotifySound(SoundEvents.RAID_HORN.value(), SoundSource.MASTER, 1.0F, 0.8F));
    }

    private static void lapse(MinecraftServer server, AccordsData data, Siege s, ServerLevel level) {
        data.sieges.remove(s.id);
        data.setDirty();
        if (level.getBlockState(s.standard).is(Accords.SIEGE_STANDARD.get())) {
            level.removeBlock(s.standard, false);
            level.addFreshEntity(new ItemEntity(level, s.standard.getX() + 0.5, s.standard.getY() + 0.5, s.standard.getZ() + 0.5,
                    new ItemStack(Accords.SIEGE_STANDARD_ITEM.get())));
        }
        Accords.broadcast(server, Component.literal("⚔ The siege of " + name(server, s.defender)
                + " lapsed: no defender came online. The standard can be picked up where it stood.").withStyle(ChatFormatting.GRAY));
        removeBar(s.id);
    }

    /** Ends a siege: the defenders become immune for a while and the attackers must rest. */
    private static void finish(MinecraftServer server, AccordsData data, Siege s, String why, boolean removeStandard) {
        if (data.sieges.remove(s.id) == null) {
            return;
        }
        long now = System.currentTimeMillis();
        data.immuneUntil.put(s.defender, now + AccordsConfig.minutes(
                s.vsHegemon ? AccordsConfig.IMMUNITY_MINUTES_HEGEMON : AccordsConfig.IMMUNITY_MINUTES));
        data.cooldownUntil.put(s.attacker, now + AccordsConfig.minutes(AccordsConfig.ATTACKER_COOLDOWN_MINUTES));
        data.setDirty();
        if (removeStandard) {
            ServerLevel level = level(server, s.dim);
            if (level != null && level.getBlockState(s.standard).is(Accords.SIEGE_STANDARD.get())) {
                level.removeBlock(s.standard, false);
            }
        }
        Accords.broadcast(server, Component.literal("⚔ The siege of " + name(server, s.defender) + " is over: " + why + ".")
                .withStyle(ChatFormatting.GOLD));
        removeBar(s.id);
        zonesBuiltAt = 0;
    }

    /** Called when a standard block disappears for any reason. */
    public static void standardRemoved(ServerLevel level, BlockPos pos) {
        MinecraftServer server = level.getServer();
        AccordsData data = AccordsData.get(server);
        Siege s = at(data, level.dimension().location(), pos);
        if (s == null) {
            return;
        }
        String why = s.phase == Phase.ACTIVE ? "the standard fell and the attack broke" : "the standard was toppled before it began";
        finish(server, data, s, why, false);
        rebuildZones(server, data);
    }

    public static void endAll(MinecraftServer server, String why) {
        AccordsData data = AccordsData.get(server);
        for (Siege s : data.sieges.values().toArray(new Siege[0])) {
            finish(server, data, s, why, true);
        }
        rebuildZones(server, data);
    }

    public static void startNow(MinecraftServer server) {
        AccordsData data = AccordsData.get(server);
        long now = System.currentTimeMillis();
        for (Siege s : data.sieges.values()) {
            if (s.phase != Phase.ACTIVE) {
                activate(server, data, s, now);
            }
        }
        rebuildZones(server, data);
    }

    // ------------------------------------------------------------------ zones and bars

    private static void rebuildZones(MinecraftServer server, AccordsData data) {
        Map<ResourceLocation, Map<Long, Set<UUID>>> next = new HashMap<>();
        for (Siege s : data.sieges.values()) {
            if (s.phase != Phase.ACTIVE) {
                continue;
            }
            Set<UUID> attackers = new HashSet<>();
            for (UUID side : s.sides()) {
                attackers.addAll(Divisions.members(server, side));
            }
            int r = s.radius();
            int sx = s.standard.getX() >> 4;
            int sz = s.standard.getZ() >> 4;
            Map<Long, Set<UUID>> d = next.computeIfAbsent(s.dim, k -> new HashMap<>());
            Divisions.forEachClaim(server, s.defender, s.dim, c -> {
                if (Math.abs(c.x - sx) <= r && Math.abs(c.z - sz) <= r) {
                    d.computeIfAbsent(c.toLong(), k -> new HashSet<>()).addAll(attackers);
                }
            });
        }
        next.values().removeIf(Map::isEmpty);
        zones = next;
    }

    private static void updateBars(MinecraftServer server, AccordsData data, long now) {
        for (Siege s : data.sieges.values()) {
            ServerBossEvent bar = BARS.computeIfAbsent(s.id, k -> new ServerBossEvent(Component.empty(),
                    BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10));
            String def = name(server, s.defender);
            if (s.phase == Phase.ACTIVE) {
                long left = s.activeSince + s.durationMs() - now;
                bar.setName(Component.literal("Siege of " + def + " — " + duration(left) + " left"));
                bar.setColor(BossEvent.BossBarColor.RED);
                bar.setProgress(Math.max(0F, Math.min(1F, left / (float) s.durationMs())));
            } else {
                long left = Math.max(0, s.startsAt - now);
                bar.setName(Component.literal(s.phase == Phase.WAITING ? "Siege of " + def + " — waiting for a defender"
                        : "Siege of " + def + " begins in " + duration(left)));
                bar.setColor(BossEvent.BossBarColor.YELLOW);
                long total = Math.max(1, s.startsAt - s.declaredAt);
                bar.setProgress(Math.max(0F, Math.min(1F, left / (float) total)));
            }
            Set<UUID> involved = new HashSet<>();
            for (UUID side : s.sides()) {
                involved.addAll(Divisions.members(server, side));
            }
            involved.addAll(Divisions.members(server, s.defender));
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                boolean show = involved.contains(p.getUUID());
                if (show && !bar.getPlayers().contains(p)) {
                    bar.addPlayer(p);
                } else if (!show && bar.getPlayers().contains(p)) {
                    bar.removePlayer(p);
                }
            }
        }
        BARS.keySet().removeIf(id -> {
            if (!data.sieges.containsKey(id)) {
                BARS.get(id).removeAllPlayers();
                return true;
            }
            return false;
        });
    }

    private static void removeBar(UUID id) {
        ServerBossEvent bar = BARS.remove(id);
        if (bar != null) {
            bar.removeAllPlayers();
        }
    }

    public static void reset() {
        zones = Collections.emptyMap();
        BARS.values().forEach(ServerBossEvent::removeAllPlayers);
        BARS.clear();
        zonesBuiltAt = 0;
    }

    // ------------------------------------------------------------------ text

    public static Component status(MinecraftServer server, Siege s) {
        long now = System.currentTimeMillis();
        StringBuilder sb = new StringBuilder();
        sb.append(name(server, s.attacker));
        for (UUID j : s.joined) {
            sb.append(" + ").append(name(server, j));
        }
        sb.append(" vs ").append(name(server, s.defender)).append(" at ").append(at(s)).append(": ");
        switch (s.phase) {
            case WARNING -> sb.append("begins in ").append(duration(s.startsAt - now));
            case WAITING -> sb.append("waiting for a defender to come online");
            case ACTIVE -> sb.append("FIGHTING, ").append(duration(s.activeSince + s.durationMs() - now)).append(" left");
        }
        sb.append(", zone ").append(s.radius()).append(" chunks");
        return Component.literal(sb.toString()).withStyle(s.phase == Phase.ACTIVE ? ChatFormatting.RED : ChatFormatting.YELLOW);
    }

    @Nullable
    private static Siege at(AccordsData data, ResourceLocation dim, BlockPos pos) {
        for (Siege s : data.sieges.values()) {
            if (s.dim.equals(dim) && s.standard.equals(pos)) {
                return s;
            }
        }
        return null;
    }

    private static String at(Siege s) {
        String d = s.dim.getPath().replace('_', ' ');
        return s.standard.getX() + ", " + s.standard.getZ() + ("overworld".equals(d) ? "" : " (" + d + ")");
    }

    static String name(MinecraftServer server, UUID division) {
        Divisions.Division d = Divisions.byId(server, division);
        return d == null ? "a disbanded division" : d.name();
    }

    @Nullable
    private static ServerLevel level(MinecraftServer server, ResourceLocation dim) {
        return server.getLevel(ResourceKey.create(Registries.DIMENSION, dim));
    }

    static Component error(String text) {
        return Component.literal(text).withStyle(ChatFormatting.RED);
    }

    public static String duration(long ms) {
        long m = Math.max(0, ms) / 60_000L;
        if (m >= 60) {
            long h = m / 60;
            return h + "h" + (m % 60 == 0 ? "" : " " + (m % 60) + "m");
        }
        return Math.max(1, m) + " min";
    }
}
