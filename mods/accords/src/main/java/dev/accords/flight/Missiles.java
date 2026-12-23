package dev.accords.flight;

import dev.accords.Accords;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/** Every missile that is in the air. They fly on when the console's own chunk is unloaded, and go on after a restart. */
final class Missiles {

    private static final int LONGEST_FLIGHT = 20 * 240;

    private static final class Entry {
        final Missile missile;
        final ResourceKey<Level> dimension;
        int missing;
        boolean resume;

        Entry(Missile missile, ResourceKey<Level> dimension) {
            this.missile = missile;
            this.dimension = dimension;
        }
    }

    private static final Map<UUID, Entry> FLYING = new HashMap<>();
    private static boolean restored;

    private Missiles() {
    }

    static void init() {
        NeoForge.EVENT_BUS.addListener(Missiles::tick);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> {
            FLYING.clear();
            restored = false;
        });
    }

    static int flying() {
        return FLYING.size();
    }

    static Missile get(UUID ship) {
        Entry e = FLYING.get(ship);
        return e == null ? null : e.missile;
    }

    static boolean isFlying(UUID ship) {
        return FLYING.containsKey(ship);
    }

    static void launch(ServerSubLevel ship, Missile missile) {
        missile.ignite(ship);
        FLYING.put(ship.getUniqueId(), new Entry(missile, ship.getLevel().dimension()));
        FlightLoader.follow(ship, LONGEST_FLIGHT / 20);
        Saved.of(ship.getLevel().getServer()).setDirty();
    }

    private static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (FlightLoader.paused(server)) {
            return;
        }
        if (!restored) {
            restored = true;
            FLYING.putAll(Saved.of(server).entries());
        }
        for (Iterator<Entry> it = FLYING.values().iterator(); it.hasNext(); ) {
            Entry e = it.next();
            ServerLevel level = server.getLevel(e.dimension);
            var container = level == null ? null : SubLevelContainer.getContainer(level);
            ServerSubLevel ship = container != null && container.getSubLevel(e.missile.id) instanceof ServerSubLevel s && !s.isRemoved() ? s : null;
            if (ship == null) {
                // Blown to pieces, or waiting for the terrain ahead (or, after a restart, around it) to load.
                if (++e.missing > (e.resume ? 400 : 100)) {
                    e.missile.phase = e.missile.speed > 5 ? Missile.IMPACT : Missile.LOST;
                    end(server, it, e);
                }
                continue;
            }
            if (e.resume || e.missing > 0) {
                e.resume = false;
                e.missing = 0;
                e.missile.resume(ship);
            }
            e.missile.tick(ship);
            if (e.missile.ticks > LONGEST_FLIGHT) {
                e.missile.phase = Missile.LOST;
            }
            if (e.missile.over()) {
                end(server, it, e);
            }
        }
        if (!FLYING.isEmpty() && server.getTickCount() % 100 == 0) {
            Saved.of(server).setDirty();
        }
    }

    private static void end(MinecraftServer server, Iterator<Entry> it, Entry e) {
        it.remove();
        FlightLoader.release(e.missile.id, server);
        Saved.of(server).setDirty();
        Accords.LOG.info("Missile {} is down after {} s", e.missile.id, e.missile.ticks / 20);
    }

    private static final class Saved extends SavedData {

        private ListTag loaded = new ListTag();

        static Saved of(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(Saved::new, (tag, lookup) -> {
                Saved saved = new Saved();
                saved.loaded = tag.getList("missiles", Tag.TAG_COMPOUND);
                return saved;
            }), "accords_missiles");
        }

        Map<UUID, Entry> entries() {
            Map<UUID, Entry> found = new HashMap<>();
            for (Tag tag : this.loaded) {
                CompoundTag t = (CompoundTag) tag;
                ResourceLocation dimension = ResourceLocation.tryParse(t.getString("dimension"));
                if (dimension != null && t.hasUUID("id")) {
                    Entry e = new Entry(Missile.load(t.getUUID("id"), t), ResourceKey.create(Registries.DIMENSION, dimension));
                    e.resume = true;
                    found.put(e.missile.id, e);
                }
            }
            return found;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
            ListTag list = new ListTag();
            FLYING.values().forEach(e -> {
                CompoundTag t = e.missile.save();
                t.putUUID("id", e.missile.id);
                t.putString("dimension", e.dimension.location().toString());
                list.add(t);
            });
            tag.put("missiles", restored ? list : this.loaded);
            return tag;
        }
    }
}
