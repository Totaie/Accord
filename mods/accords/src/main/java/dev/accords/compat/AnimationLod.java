package dev.accords.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

import java.util.WeakHashMap;

/**
 * Level of detail for Villager News' Bedrock animations. Its renderer re-runs an entity's whole Molang
 * animation program every frame, per entity (and again for the shadow pass): about 15% of the render
 * thread with a few villagers in view (profiled 2026-10-28). The result is an immutable pose plan and
 * entity movement doesn't depend on it, so a plan can be reused for a moment: limbs update a little less
 * often the further away they are, while the entity still glides smoothly. Time inside the animation
 * comes from the entity's tick count, so a skipped evaluation just catches up on the next one.
 * {@code -Daccords.animationlod=off} turns it off, for measuring.
 */
public final class AnimationLod {

    private static final boolean ENABLED = !"off".equals(System.getProperty("accords.animationlod"));
    private static final long NEAR_NANOS = 11_000_000L;  // ~90 updates a second, closer than 12 blocks
    private static final long MID_NANOS = 33_000_000L;   // ~30 a second, closer than 32 blocks
    private static final long FAR_NANOS = 80_000_000L;   // ~12 a second

    private static final WeakHashMap<Entity, Entry> CACHE = new WeakHashMap<>();

    private AnimationLod() {
    }

    private static final class Entry {
        String character;
        Object plan;
        long at;
    }

    /** The plan to reuse for this entity right now, or null if it should be evaluated. */
    public static Object reuse(Entity entity, String character) {
        if (!ENABLED) {
            return null;
        }
        Entry e = CACHE.get(entity);
        if (e == null || e.plan == null || !e.character.equals(character)) {
            return null;
        }
        return System.nanoTime() - e.at < interval(entity) ? e.plan : null;
    }

    public static void store(Entity entity, String character, Object plan) {
        if (!ENABLED || plan == null) {
            return;
        }
        Entry e = CACHE.computeIfAbsent(entity, k -> new Entry());
        e.character = character;
        e.plan = plan;
        e.at = System.nanoTime();
    }

    private static long interval(Entity entity) {
        Entity camera = Minecraft.getInstance().getCameraEntity();
        if (camera == null) {
            return NEAR_NANOS;
        }
        double d = camera.distanceToSqr(entity);
        return d < 144.0 ? NEAR_NANOS : d < 1024.0 ? MID_NANOS : FAR_NANOS;
    }
}
