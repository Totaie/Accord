package dev.accords.compat;

import dev.accords.Accords;
import net.minecraft.core.Position;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Sable 2.0.6 bug (sable #792, #955, #1650): an arrow or trident that sticks in a physics ship is moved into the
 * ship's plot coordinates, then jumps between the plot and the world every tick. Players see it teleport and the
 * game drops to about 1 FPS until the arrow falls out. No Sable release fixes it, so the server removes such
 * projectiles: a pickup-able one goes back to the player who shot it (or drops beside the ship).
 */
public final class StuckProjectiles {

    private static final int INTERVAL = 10;
    /** A projectile that sits inside a ship this long counts as stuck even if it never reports inGround. */
    private static final int MAX_INSIDE = 60;

    private static Object helper;
    private static Method getContaining;
    private static Method projectOut;
    private static Field inGround;
    private static final Map<UUID, Long> insideSince = new HashMap<>();
    private static long removed;

    private StuckProjectiles() {
    }

    public static void init() {
        if (!ModList.get().isLoaded("sable")) {
            return;
        }
        try {
            helper = Class.forName("dev.ryanhcode.sable.Sable").getField("HELPER").get(null);
            getContaining = helper.getClass().getMethod("getContaining", Entity.class);
            projectOut = helper.getClass().getMethod("projectOutOfSubLevel", Level.class, Position.class);
        } catch (ReflectiveOperationException | LinkageError e) {
            Accords.LOG.warn("Sable is loaded but its helper wasn't found; stuck-arrow guard is off ({})", e.toString());
            return;
        }
        try {
            inGround = AbstractArrow.class.getDeclaredField("inGround");
            inGround.setAccessible(true);
        } catch (ReflectiveOperationException | RuntimeException e) {
            inGround = null; // fall back to the time rule only
        }
        NeoForge.EVENT_BUS.addListener(StuckProjectiles::onLevelTick);
        Accords.LOG.info("Stuck-arrow guard on (Sable ships)");
    }

    private static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % INTERVAL != 0) {
            return;
        }
        List<? extends AbstractArrow> arrows = level.getEntities(EntityTypeTest.forClass(AbstractArrow.class), a -> !a.isRemoved());
        if (arrows.isEmpty()) {
            return;
        }
        long now = level.getGameTime();
        for (AbstractArrow arrow : arrows) {
            if (!insideShip(arrow)) {
                insideSince.remove(arrow.getUUID());
                continue;
            }
            long since = insideSince.computeIfAbsent(arrow.getUUID(), k -> now);
            if (stuck(arrow) || now - since >= MAX_INSIDE) {
                insideSince.remove(arrow.getUUID());
                release(level, arrow);
            }
        }
        if (insideSince.size() > 256) {
            insideSince.clear();
        }
    }

    private static boolean insideShip(AbstractArrow arrow) {
        try {
            return getContaining.invoke(helper, arrow) != null;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    private static boolean stuck(AbstractArrow arrow) {
        if (inGround == null) {
            return false;
        }
        try {
            return inGround.getBoolean(arrow);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    private static void release(ServerLevel level, AbstractArrow arrow) {
        if (arrow.pickup == AbstractArrow.Pickup.ALLOWED) {
            ItemStack stack = arrow.getPickupItemStackOrigin().copy();
            if (!stack.isEmpty()) {
                if (arrow.getOwner() instanceof ServerPlayer player && player.level() == level && player.isAlive()
                        && !player.hasDisconnected()) {
                    if (!player.getInventory().add(stack)) {
                        player.drop(stack, false);
                    }
                } else {
                    Vec3 at = worldPos(level, arrow);
                    level.addFreshEntity(new ItemEntity(level, at.x, at.y, at.z, stack));
                }
            }
        }
        arrow.discard();
        removed++;
        if (removed == 1 || removed % 50 == 0) {
            Accords.LOG.info("Removed {} arrow(s) stuck in Sable ships so far (Sable bug #1650)", removed);
        }
    }

    private static Vec3 worldPos(ServerLevel level, AbstractArrow arrow) {
        try {
            Object v = projectOut.invoke(helper, level, arrow.position());
            if (v instanceof Vec3 out) {
                return out;
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // fall through
        }
        return arrow.position();
    }
}
