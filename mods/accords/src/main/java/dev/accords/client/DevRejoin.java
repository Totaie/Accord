package dev.accords.client;

import dev.accords.Accords;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.util.Map;
import java.util.TreeMap;

/**
 * Test aid, off unless {@code -Daccords.devRejoin=<world folder>} is set: after {@code accords.devRejoinAfter}
 * seconds in the world (default 120) the client saves and quits to the title screen, then opens the same world
 * again, the way a player leaves and rejoins. Every 5 s in a world it logs a "DEVHUD" line: the hide-GUI switch,
 * the camera, the open screen, which HUD layers and how many hand renders something cancelled. Lines
 * "SHOTVIEW r0/r1" mark the moments for the off-screen screenshot rig.
 */
public final class DevRejoin {

    private static String world;
    private static int after;
    private static int phase; // 0 first visit, 1 left, 2 second visit
    private static int inWorldTicks;
    private static int titleTicks;
    private static int handCancelled;
    private static int handFrames;
    private static final Map<String, Integer> layerCancelled = new TreeMap<>();

    private DevRejoin() {
    }

    public static void init() {
        world = System.getProperty("accords.devRejoin");
        if (world == null || world.isBlank()) {
            return;
        }
        after = Integer.getInteger("accords.devRejoinAfter", 120);
        Accords.LOG.info("DEVTEST rejoin armed for world '{}' after {} s", world, after);
        NeoForge.EVENT_BUS.addListener(DevRejoin::onTick);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, DevRejoin::onLayer);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, DevRejoin::onHand);
    }

    private static void onLayer(RenderGuiLayerEvent.Pre event) {
        if (event.isCanceled()) {
            layerCancelled.merge(event.getName().toString(), 1, Integer::sum);
        }
    }

    private static void onHand(RenderHandEvent event) {
        handFrames++;
        if (event.isCanceled()) {
            handCancelled++;
        }
    }

    private static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        boolean inWorld = mc.level != null && mc.player != null;
        if (inWorld) {
            inWorldTicks++;
            if (inWorldTicks % 100 == 0) {
                report(mc);
            }
            if (phase == 2 && inWorldTicks == 100) {
                Accords.LOG.info("SHOTVIEW r1 back in the world after rejoining");
            }
            if (phase == 0 && inWorldTicks >= after * 20) {
                Accords.LOG.info("DEVTEST leaving the world (save and quit)");
                phase = 1;
                titleTicks = 0;
                boolean local = mc.isLocalServer();
                mc.level.disconnect();
                if (local) {
                    mc.disconnect(new GenericMessageScreen(Component.translatable("menu.savingLevel")));
                } else {
                    mc.disconnect();
                }
                mc.setScreen(new TitleScreen());
            }
        } else if (phase == 1) {
            inWorldTicks = 0;
            if (mc.screen instanceof TitleScreen && ++titleTicks == 100) {
                Accords.LOG.info("DEVTEST rejoining '{}'", world);
                phase = 2;
                mc.createWorldOpenFlows().openWorld(world, () -> mc.setScreen(new TitleScreen()));
            }
        }
    }

    private static void report(Minecraft mc) {
        String cinematic = "n/a";
        try {
            Class<?> c = Class.forName("net.gamev.cinematic_respawn.client.RespawnCinematicController");
            cinematic = "transition=" + c.getMethod("isCameraTransitionActive").invoke(null)
                    + " hideHand=" + c.getMethod("shouldHideHand").invoke(null);
        } catch (ReflectiveOperationException | LinkageError ignored) {
            // not installed
        }
        Accords.LOG.info("DEVHUD visit={} t={}s hideGui={} camera={} screen={} overlay={} handCancelled={}/{} layersCancelled={} cinematic=[{}]",
                phase == 0 ? 1 : 2, inWorldTicks / 20, mc.options.hideGui, mc.options.getCameraType(),
                mc.screen == null ? "none" : mc.screen.getClass().getSimpleName(),
                mc.getOverlay() == null ? "none" : mc.getOverlay().getClass().getSimpleName(),
                handCancelled, handFrames, layerCancelled, cinematic);
        layerCancelled.clear();
        handCancelled = 0;
        handFrames = 0;
    }
}
