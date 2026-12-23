package dev.accords.client;

import dev.accords.Accords;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/**
 * The menu theme (a seamless loop, faded in and out) and the fanfare when you enter a world. Both play in the
 * Music category, so the music slider controls them. While either plays, Reactive Music stays silent
 * (see ReactiveMusicDuckMixin), and picks up again by itself afterwards.
 */
public final class BrassMusic {

    private static final SoundEvent THEME = event("brassaccord.theme");
    private static final SoundEvent JOIN = event("brassaccord.join");

    private static ThemeSound theme;
    private static SoundInstance join;
    private static boolean wanted;

    private BrassMusic() {
    }

    private static SoundEvent event(String name) {
        return SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(Accords.MOD_ID, name));
    }

    /** Called when the main menu has finished fading in. The theme then runs until a world loads. */
    static void wantTheme() {
        wanted = true;
    }

    static void playJoin() {
        Minecraft mc = Minecraft.getInstance();
        join = new SimpleSoundInstance(JOIN.getLocation(), SoundSource.MUSIC, 1F, 1F, RandomSource.create(), false, 0,
                SoundInstance.Attenuation.NONE, 0, 0, 0, true);
        mc.getSoundManager().play(join);
    }

    /** True while one of ours is sounding: Reactive Music holds off. */
    public static boolean isPlaying() {
        SoundManager sounds = Minecraft.getInstance().getSoundManager();
        return (theme != null && sounds.isActive(theme)) || (join != null && sounds.isActive(join));
    }

    static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            wanted = false;
        }
        SoundManager sounds = mc.getSoundManager();
        if (theme != null && theme.isDone()) {
            theme = null;
        }
        if (wanted && (theme == null || !sounds.isActive(theme))) {
            // First start, or the sound engine was reloaded (F3+T, changing output device).
            theme = new ThemeSound();
            sounds.play(theme);
        }
        if (theme != null) {
            theme.target = wanted ? 1F : 0F;
        }
    }

    private static final class ThemeSound extends AbstractTickableSoundInstance {
        float target = 1F;
        private float level;

        ThemeSound() {
            super(THEME, SoundSource.MUSIC, RandomSource.create());
            looping = true;
            delay = 0;
            volume = 0.001F;
            relative = true;
            attenuation = SoundInstance.Attenuation.NONE;
        }

        boolean isDone() {
            return isStopped();
        }

        @Override
        public void tick() {
            // About 3 s to come in, 2 s to leave
            level += target > level ? 1F / 60F : -1F / 40F;
            level = Math.max(0F, Math.min(1F, level));
            volume = Math.max(0.001F, level);
            if (target == 0F && level == 0F) {
                stop();
            }
        }
    }
}
