package dev.accords;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Game-bus listeners: placement checks, the once-a-second tick, PvP softening, bounties, commands. */
public final class AccordsEvents {

    private static int ticks;

    private AccordsEvents() {
    }

    /** Placing a standard declares the siege; if the Accords say no, the placement is undone. */
    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof ServerPlayer placer) {
            Notes.fire(placer, "place", net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(event.getPlacedBlock().getBlock()));
        }
        if (!event.getPlacedBlock().is(Accords.SIEGE_STANDARD.get()) || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            event.setCanceled(true);
            return;
        }
        Component error = Sieges.declare(player, level, event.getPos());
        if (error != null) {
            player.sendSystemMessage(error);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post event) {
        if (++ticks % 20 != 0) {
            return;
        }
        var server = event.getServer();
        OpacHooks.ensureRegistered(server);
        Notes.tick(server);
        Census.refresh(server, false);
        Sieges.tick(server);
        if (ticks % 1200 == 0) {
            Treaties.tick(server);
        }
    }

    /** Big player-on-player hits are softened above the cap, so no weapon one-shots a geared player. */
    @SubscribeEvent
    public static void onDamage(LivingIncomingDamageEvent event) {
        Entity hitter = event.getSource().getEntity();
        if (hitter != null && event.getEntity() instanceof ServerPlayer hurt && hitter != hurt) {
            Notes.onHurtBy(hurt, hitter);
        } else if (hitter instanceof ServerPlayer attacker && !(event.getEntity() instanceof Player)) {
            Notes.onAttack(attacker, event.getEntity());
        }
        if (!AccordsConfig.PVP_SOFT_CAP.get() || !(event.getEntity() instanceof Player victim)) {
            return;
        }
        Entity source = event.getSource().getEntity();
        if (!(source instanceof Player attacker) || attacker == victim) {
            return;
        }
        float cap = AccordsConfig.PVP_CAP.get().floatValue();
        float amount = event.getAmount();
        if (amount > cap) {
            event.setAmount(cap + (amount - cap) * AccordsConfig.PVP_OVER_CAP_FACTOR.get().floatValue());
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer victim && event.getSource().getEntity() instanceof ServerPlayer killer
                && killer != victim) {
            Bounties.onKill(victim, killer);
        }
    }

    @SubscribeEvent
    public static void onAdvancement(net.neoforged.neoforge.event.entity.player.AdvancementEvent.AdvancementEarnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Notes.fire(player, "adv", event.getAdvancement().id());
        }
    }

    @SubscribeEvent
    public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        Patience.start(event.getEntity().getUUID());
        if (event.getEntity() instanceof ServerPlayer player) {
            Notes.fire(player, "dim", event.getTo().location());
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !event.isEndConquered()) {
            Notes.fire(player, "death", "");
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        dev.accords.voice.VoiceVibrations.forget(event.getEntity().getUUID());
        if (event.getEntity() instanceof ServerPlayer player) {
            Notes.onLogout(player);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        Patience.start(event.getEntity().getUUID());
        if (event.getEntity() instanceof ServerPlayer joined) {
            WaypointStore.joined(joined);
        }
        if (event.getEntity() instanceof ServerPlayer player) {
            Notes.onLogin(player);
            if (ModList.get().isLoaded("patchouli")) {
                Handbook.onJoin(player);
            }
            if (ModList.get().isLoaded("heracles")) {
                Guide.onLogin(player);
            } else {
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, new JoinCardPayload(false, ""));
            }
        }
    }

    @SubscribeEvent
    public static void onGuideTick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        if (ModList.get().isLoaded("heracles")) {
            Guide.tick(event.getServer());
        }
    }

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        AccordsCommand.register(event.getDispatcher());
    }

    @SubscribeEvent
    public static void onStarted(ServerStartedEvent event) {
        OpacHooks.ensureRegistered(event.getServer());
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent event) {
        Sieges.reset();
        Census.reset();
        OpacHooks.reset();
    }
}
