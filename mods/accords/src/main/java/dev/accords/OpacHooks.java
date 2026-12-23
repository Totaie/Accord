package dev.accords;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Explosion;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import xaero.pac.common.event.api.v2.OPACServerAddonRegisterEvent;
import xaero.pac.common.server.api.OpenPACServerAPI;
import xaero.pac.common.server.claims.protection.override.api.ChunkAccessOverride;
import xaero.pac.common.server.claims.protection.override.api.ChunkAccessOverrideType;
import xaero.pac.common.server.claims.protection.override.api.IChunkAccessOverriderAPI;
import xaero.pac.common.server.claims.protection.override.api.IChunkAccessOverriderManagerAPI;
import xaero.pac.common.server.player.config.api.v2.IPlayerConfigAPI;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Where sieges meet Open Parties and Claims: attackers get member-like access to the defender's claims
 * inside an active siege zone, and explosions there are allowed to break blocks and hurt people.
 */
public final class OpacHooks {

    private static final ChunkAccessOverride ALLOW = new ChunkAccessOverride(ChunkAccessOverrideType.ALLOW);
    private static MinecraftServer registeredFor;

    /** Explosions in flight: what was in a siege zone before OPAC filtered the lists. */
    private static final Map<Explosion, Snapshot> SNAPSHOTS = Collections.synchronizedMap(new IdentityHashMap<>());

    private record Snapshot(List<BlockPos> blocks, List<Entity> entities) {
    }

    private OpacHooks() {
    }

    private static final IChunkAccessOverriderAPI OVERRIDER = new IChunkAccessOverriderAPI() {
        @Override
        public String getName() {
            return "accords_sieges";
        }

        @Override
        public ChunkAccessOverride overrideChunkAccess(ResourceLocation dim, int cx, int cz, IPlayerConfigAPI config,
                                                       Entity accessor, UUID accessorId, MinecraftServer server,
                                                       ChunkAccessOverride current) {
            if (current != null && current.getType() != ChunkAccessOverrideType.PASS) {
                return current;
            }
            UUID who = accessorId != null ? accessorId : accessor != null ? accessor.getUUID() : null;
            return Sieges.allowed(dim, cx, cz, who) ? ALLOW : current;
        }
    };

    @SubscribeEvent
    public static void onOpacAddons(OPACServerAddonRegisterEvent event) {
        register(event.getContext().getChunkAccessOverriderManagerAPI(), event.getServer());
    }

    /** Fallback in case the addon event fired before Accords listened. Safe to call more than once. */
    static void ensureRegistered(MinecraftServer server) {
        if (registeredFor != server) {
            register(OpenPACServerAPI.get(server).getServerClaimsManager().getChunkAccessOverriderManager(), server);
        }
    }

    private static void register(IChunkAccessOverriderManagerAPI manager, MinecraftServer server) {
        if (registeredFor == server) {
            return;
        }
        manager.register(OVERRIDER);
        registeredFor = server;
        Accords.LOG.info("Accords: siege access registered with Open Parties and Claims");
    }

    static void reset() {
        registeredFor = null;
        SNAPSHOTS.clear();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void beforeClaimFilter(ExplosionEvent.Detonate event) {
        if (!AccordsConfig.SIEGE_EXPLOSIONS.get()) {
            return;
        }
        ResourceLocation dim = event.getLevel().dimension().location();
        if (!Sieges.anyZone(dim)) {
            return;
        }
        List<BlockPos> blocks = new ArrayList<>();
        for (BlockPos p : event.getAffectedBlocks()) {
            if (Sieges.inZone(dim, p.getX() >> 4, p.getZ() >> 4)) {
                blocks.add(p);
            }
        }
        List<Entity> entities = new ArrayList<>();
        for (Entity e : event.getAffectedEntities()) {
            if (Sieges.inZone(dim, e.blockPosition().getX() >> 4, e.blockPosition().getZ() >> 4)) {
                entities.add(e);
            }
        }
        if (!blocks.isEmpty() || !entities.isEmpty()) {
            SNAPSHOTS.put(event.getExplosion(), new Snapshot(blocks, entities));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void afterClaimFilter(ExplosionEvent.Detonate event) {
        Snapshot s = SNAPSHOTS.remove(event.getExplosion());
        if (s == null) {
            return;
        }
        List<BlockPos> blocks = event.getAffectedBlocks();
        Set<BlockPos> kept = new HashSet<>(blocks);
        for (BlockPos p : s.blocks()) {
            if (kept.add(p)) {
                blocks.add(p);
            }
        }
        List<Entity> entities = event.getAffectedEntities();
        Set<Entity> hit = Collections.newSetFromMap(new IdentityHashMap<>());
        hit.addAll(entities);
        for (Entity e : s.entities()) {
            if (hit.add(e)) {
                entities.add(e);
            }
        }
    }
}
