package dev.accords.client;

import dev.accords.Accords;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.util.Arrays;

/**
 * Benchmark aid: with {@code -Daccords.framelog=<seconds>} the client logs, every that many seconds,
 * the average FPS, the 1% and 0.1% lows (from real frame times, not the F3 counter) and, in
 * singleplayer, the integrated server's tick time. Off unless the property is set; costs one
 * {@code nanoTime} per frame when on. Lines start with "FRAMELOG" for scripts to pick up.
 */
public final class FrameLog {

    private static final int MAX = 1 << 16;
    private static final float[] frameMs = new float[MAX];
    private static int count;
    private static long last;
    private static long windowStart;
    private static long windowNanos;

    private FrameLog() {
    }

    public static void init() {
        String prop = System.getProperty("accords.framelog");
        if (prop == null) {
            return;
        }
        windowNanos = (long) (Double.parseDouble(prop) * 1e9);
        NeoForge.EVENT_BUS.addListener(FrameLog::onFrame);
        Accords.LOG.info("FRAMELOG on, every {} s", prop);
    }

    private static void onFrame(RenderFrameEvent.Post event) {
        long now = System.nanoTime();
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || last == 0) {
            last = now;
            windowStart = now;
            count = 0;
            return;
        }
        if (count < MAX) {
            frameMs[count++] = (now - last) / 1e6f;
        }
        last = now;
        if (now - windowStart < windowNanos || count == 0) {
            return;
        }
        float[] sorted = Arrays.copyOf(frameMs, count);
        Arrays.sort(sorted);
        double fps = count / ((now - windowStart) / 1e9);
        float p99 = sorted[Math.min(count - 1, (int) (count * 0.99))];
        float p999 = sorted[Math.min(count - 1, (int) (count * 0.999))];
        MinecraftServer server = mc.getSingleplayerServer();
        String mspt = server == null ? "-" : String.format("%.1f", server.getAverageTickTimeNanos() / 1e6);
        Accords.LOG.info(String.format("FRAMELOG fps %.1f | 1%% low %.1f | 0.1%% low %.1f | frames %d | server mspt %s | screen %s",
                fps, 1000 / p99, 1000 / p999, count, mspt, mc.screen == null ? "-" : mc.screen.getClass().getSimpleName()));
        windowStart = now;
        count = 0;
    }
}
