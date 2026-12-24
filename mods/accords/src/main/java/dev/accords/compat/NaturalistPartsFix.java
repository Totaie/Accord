package dev.accords.compat;

import com.mojang.logging.LogUtils;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.util.Set;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.slf4j.Logger;

/**
 * Naturalist 2.0.7 keeps the body parts of whales and great white sharks in one list per level and only takes them out in
 * Entity.remove(). Animals that unload with their chunk never get that call, so the list grows until the game is restarted,
 * and every creature that moves is compared with every part in it. Once a second, this drops the parts whose animal is gone.
 * Runs on the server and in the client's own level. Does nothing without Naturalist or when its insides change.
 */
public final class NaturalistPartsFix {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String PART = "com.crispytwig.naturalist.world.entity.MobPart";

    private final Field parts;
    private final MethodHandle parentOf;
    private long dropped;
    private boolean broken;

    private NaturalistPartsFix(Field parts, MethodHandle parentOf) {
        this.parts = parts;
        this.parentOf = parentOf;
    }

    public static void start() {
        try {
            Class<?> part = Class.forName(PART, false, NaturalistPartsFix.class.getClassLoader());
            Class<?> mob = part.getMethod("getParent").getReturnType();
            MethodHandle parentOf = MethodHandles.publicLookup().findVirtual(part, "getParent", MethodType.methodType(mob))
                    .asType(MethodType.methodType(Entity.class, Object.class));
            for (Field field : Level.class.getDeclaredFields()) {
                if (field.getName().endsWith("mobParts") && Set.class.isAssignableFrom(field.getType())) {
                    field.setAccessible(true);
                    NeoForge.EVENT_BUS.addListener(new NaturalistPartsFix(field, parentOf)::onLevelTick);
                    return;
                }
            }
            LOG.info("Naturalist keeps its animal parts somewhere else now: clean-up is off");
        } catch (ReflectiveOperationException | RuntimeException e) {
            LOG.info("Naturalist's animal parts not found: clean-up is off ({})", e.toString());
        }
    }

    private void onLevelTick(LevelTickEvent.Post event) {
        Level level = event.getLevel();
        if (broken || level.getGameTime() % 20 != 0) {
            return;
        }
        try {
            Set<?> all = (Set<?>) parts.get(level);
            if (all == null || all.isEmpty()) {
                return;
            }
            int before = all.size();
            all.removeIf(this::isLeftOver);
            int gone = before - all.size();
            if (gone > 0) {
                dropped += gone;
                LOG.debug("Dropped {} parts of unloaded animals in {} ({} so far, {} in use)", gone, level.dimension().location(), dropped, all.size());
            }
        } catch (IllegalAccessException | RuntimeException e) {
            broken = true;
            LOG.warn("Cleaning up Naturalist's animal parts failed, switched off", e);
        }
    }

    private boolean isLeftOver(Object part) {
        try {
            return ((Entity) parentOf.invokeExact(part)).isRemoved();
        } catch (Throwable e) {
            throw new IllegalStateException(e);
        }
    }
}
