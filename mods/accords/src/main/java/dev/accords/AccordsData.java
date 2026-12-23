package dev.accords;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Everything Accords remembers, saved with the overworld. Times are wall-clock milliseconds. */
public final class AccordsData extends SavedData {

    private static final String NAME = "accords";

    public enum Phase { WARNING, WAITING, ACTIVE }

    public static final class Siege {
        public final UUID id;
        public final UUID attacker;
        public final UUID defender;
        public final ResourceLocation dim;
        public final BlockPos standard;
        public final long declaredAt;
        public final long startsAt;
        public final boolean byHegemon;
        public final boolean vsHegemon;
        public final Set<UUID> joined = new LinkedHashSet<>();
        public Phase phase = Phase.WARNING;
        public long activeSince;

        public Siege(UUID id, UUID attacker, UUID defender, ResourceLocation dim, BlockPos standard,
                     long declaredAt, long startsAt, boolean byHegemon, boolean vsHegemon) {
            this.id = id;
            this.attacker = attacker;
            this.defender = defender;
            this.dim = dim;
            this.standard = standard;
            this.declaredAt = declaredAt;
            this.startsAt = startsAt;
            this.byHegemon = byHegemon;
            this.vsHegemon = vsHegemon;
        }

        /** The attacker and every division that joined. */
        public Set<UUID> sides() {
            Set<UUID> s = new LinkedHashSet<>(joined);
            s.add(attacker);
            return s;
        }

        public int radius() {
            int base = vsHegemon ? AccordsConfig.ZONE_RADIUS_VS_HEGEMON.get()
                    : byHegemon ? AccordsConfig.ZONE_RADIUS_BY_HEGEMON.get() : AccordsConfig.ZONE_RADIUS.get();
            return base + Math.min(3, joined.size()) * AccordsConfig.COALITION_RADIUS_BONUS.get();
        }

        public long durationMs() {
            return AccordsConfig.minutes(vsHegemon ? AccordsConfig.SIEGE_MINUTES_VS_HEGEMON : AccordsConfig.SIEGE_MINUTES);
        }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putUUID("id", id);
            t.putUUID("attacker", attacker);
            t.putUUID("defender", defender);
            t.putString("dim", dim.toString());
            t.put("pos", NbtUtils.writeBlockPos(standard));
            t.putLong("declared", declaredAt);
            t.putLong("starts", startsAt);
            t.putBoolean("byHegemon", byHegemon);
            t.putBoolean("vsHegemon", vsHegemon);
            t.putString("phase", phase.name());
            t.putLong("activeSince", activeSince);
            ListTag j = new ListTag();
            for (UUID u : joined) {
                j.add(NbtUtils.createUUID(u));
            }
            t.put("joined", j);
            return t;
        }

        static Siege load(CompoundTag t) {
            Siege s = new Siege(t.getUUID("id"), t.getUUID("attacker"), t.getUUID("defender"),
                    ResourceLocation.parse(t.getString("dim")), NbtUtils.readBlockPos(t, "pos").orElse(BlockPos.ZERO),
                    t.getLong("declared"), t.getLong("starts"), t.getBoolean("byHegemon"), t.getBoolean("vsHegemon"));
            s.phase = Phase.valueOf(t.getString("phase"));
            s.activeSince = t.getLong("activeSince");
            for (Tag u : t.getList("joined", Tag.TAG_INT_ARRAY)) {
                s.joined.add(NbtUtils.loadUUID(u));
            }
            return s;
        }
    }

    /** A non-aggression treaty between two divisions. {@code endsAt} moves earlier when one side gives notice. */
    public static final class Treaty {
        public final UUID a;
        public final UUID b;
        public long endsAt;
        public boolean broken;

        public Treaty(UUID a, UUID b, long endsAt) {
            this.a = a;
            this.b = b;
            this.endsAt = endsAt;
        }

        public boolean involves(UUID x, UUID y) {
            return (a.equals(x) && b.equals(y)) || (a.equals(y) && b.equals(x));
        }
    }

    public record Offer(UUID from, UUID to, long at) {
    }

    public static final class Bounty {
        public final UUID target;
        public final UUID placedBy;
        public final ItemStack reward;

        public Bounty(UUID target, UUID placedBy, ItemStack reward) {
            this.target = target;
            this.placedBy = placedBy;
            this.reward = reward;
        }
    }

    public final Map<UUID, Siege> sieges = new HashMap<>();
    public final List<Treaty> treaties = new ArrayList<>();
    public final List<Offer> offers = new ArrayList<>();
    public final List<Bounty> bounties = new ArrayList<>();
    /** Division -> wall-clock time until which it cannot be sieged. */
    public final Map<UUID, Long> immuneUntil = new HashMap<>();
    /** Division -> wall-clock time until which it cannot declare a siege. */
    public final Map<UUID, Long> cooldownUntil = new HashMap<>();
    /** "attacker>defender" -> last time that attacker besieged that defender (for provocation). */
    public final Map<String, Long> history = new HashMap<>();
    /** Milestones only announced for the first player to reach them (quest ids). */
    public final Set<String> firsts = new LinkedHashSet<>();
    /** Division -> when it opened itself to war (may be in the future: the notice period). */
    public final Map<UUID, Long> openToWar = new HashMap<>();
    /** Division -> when it declared itself peaceful (only used when divisions start open to war). */
    public final Map<UUID, Long> peaceful = new HashMap<>();

    /** Whether a division can besiege, be besieged and join sieges. */
    public boolean atWar(UUID division, long now) {
        if (AccordsConfig.PEACEFUL_BY_DEFAULT.get()) {
            Long t = openToWar.get(division);
            return t != null && t <= now;
        }
        return !peaceful.containsKey(division);
    }

    public static AccordsData get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(AccordsData::new, AccordsData::load, null), NAME);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag s = new ListTag();
        sieges.values().forEach(x -> s.add(x.save()));
        tag.put("sieges", s);

        ListTag t = new ListTag();
        for (Treaty x : treaties) {
            CompoundTag c = new CompoundTag();
            c.putUUID("a", x.a);
            c.putUUID("b", x.b);
            c.putLong("ends", x.endsAt);
            c.putBoolean("broken", x.broken);
            t.add(c);
        }
        tag.put("treaties", t);

        ListTag o = new ListTag();
        for (Offer x : offers) {
            CompoundTag c = new CompoundTag();
            c.putUUID("from", x.from());
            c.putUUID("to", x.to());
            c.putLong("at", x.at());
            o.add(c);
        }
        tag.put("offers", o);

        ListTag b = new ListTag();
        for (Bounty x : bounties) {
            CompoundTag c = new CompoundTag();
            c.putUUID("target", x.target);
            c.putUUID("by", x.placedBy);
            c.put("reward", x.reward.save(registries));
            b.add(c);
        }
        tag.put("bounties", b);

        tag.put("immune", times(immuneUntil));
        tag.put("cooldown", times(cooldownUntil));
        CompoundTag h = new CompoundTag();
        history.forEach(h::putLong);
        tag.put("history", h);
        ListTag f = new ListTag();
        firsts.forEach(x -> f.add(net.minecraft.nbt.StringTag.valueOf(x)));
        tag.put("firsts", f);
        tag.put("openToWar", times(openToWar));
        tag.put("peaceful", times(peaceful));
        return tag;
    }

    private static AccordsData load(CompoundTag tag, HolderLookup.Provider registries) {
        AccordsData d = new AccordsData();
        for (Tag x : tag.getList("sieges", Tag.TAG_COMPOUND)) {
            Siege s = Siege.load((CompoundTag) x);
            d.sieges.put(s.id, s);
        }
        for (Tag x : tag.getList("treaties", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) x;
            Treaty t = new Treaty(c.getUUID("a"), c.getUUID("b"), c.getLong("ends"));
            t.broken = c.getBoolean("broken");
            d.treaties.add(t);
        }
        for (Tag x : tag.getList("offers", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) x;
            d.offers.add(new Offer(c.getUUID("from"), c.getUUID("to"), c.getLong("at")));
        }
        for (Tag x : tag.getList("bounties", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) x;
            ItemStack reward = ItemStack.parseOptional(registries, c.getCompound("reward"));
            if (!reward.isEmpty()) {
                d.bounties.add(new Bounty(c.getUUID("target"), c.getUUID("by"), reward));
            }
        }
        readTimes(tag.getCompound("immune"), d.immuneUntil);
        readTimes(tag.getCompound("cooldown"), d.cooldownUntil);
        CompoundTag h = tag.getCompound("history");
        for (String k : h.getAllKeys()) {
            d.history.put(k, h.getLong(k));
        }
        for (Tag x : tag.getList("firsts", Tag.TAG_STRING)) {
            d.firsts.add(x.getAsString());
        }
        readTimes(tag.getCompound("openToWar"), d.openToWar);
        readTimes(tag.getCompound("peaceful"), d.peaceful);
        return d;
    }

    private static CompoundTag times(Map<UUID, Long> map) {
        CompoundTag c = new CompoundTag();
        map.forEach((k, v) -> c.putLong(k.toString(), v));
        return c;
    }

    private static void readTimes(CompoundTag c, Map<UUID, Long> into) {
        for (String k : c.getAllKeys()) {
            into.put(UUID.fromString(k), c.getLong(k));
        }
    }
}
