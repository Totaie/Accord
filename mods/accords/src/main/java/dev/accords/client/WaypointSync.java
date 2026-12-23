package dev.accords.client;

import dev.accords.Accords;
import dev.accords.WaypointStore;
import net.minecraft.client.Minecraft;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import xaero.hud.minimap.BuiltInHudModules;
import xaero.hud.minimap.module.MinimapSession;
import xaero.hud.minimap.waypoint.io.WaypointIO;
import xaero.hud.minimap.waypoint.set.WaypointSet;
import xaero.hud.minimap.world.MinimapWorld;
import xaero.hud.minimap.world.container.MinimapWorldContainer;
import xaero.common.minimap.waypoints.Waypoint;
import xaero.hud.path.XaeroPath;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Two-way sync of Xaero's waypoints with the server. Every waypoint is one line of text: "dimension folder / world file",
 * a tab, and the line Xaero itself writes. What was the same on both sides last time is remembered in a file on this PC, so
 * a waypoint that is missing now was either deleted here or added elsewhere, and the two are never confused.
 */
public final class WaypointSync {

    private static String fromServer;
    private static boolean active;
    private static Set<String> base = Set.of();
    private static Path baseFile;
    private static int ticks;

    private WaypointSync() {
    }

    static void init() {
        if (ModList.get().isLoaded("xaerominimap")) {
            NeoForge.EVENT_BUS.addListener(WaypointSync::tick);
            NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> {
                if (active) {
                    upload(); // A waypoint made just before leaving
                }
                active = false;
                fromServer = null;
            });
        }
    }

    public static void received(String text) {
        fromServer = text;
        ticks = 0;
    }

    private static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (fromServer == null && !active || mc.level == null || mc.player == null || ++ticks % 100 != 0 || mc.screen != null) {
            return;
        }
        if (active) {
            upload();
            return;
        }
        MinimapSession session = session();
        if (session == null) {
            return;
        }
        try {
            first(session, fromServer);
            fromServer = null;
            active = true;
        } catch (Exception | LinkageError e) {
            Accords.LOG.error("Waypoint sync is off for this session", e);
            fromServer = null;
        }
    }

    /** Null until the map knows which world this is. */
    private static MinimapSession session() {
        MinimapSession session = BuiltInHudModules.MINIMAP.getCurrentSession();
        return session == null || session.getWorldState().getAutoWorldPath() == null ? null : session;
    }

    private static void first(MinimapSession session, String text) throws IOException {
        MinimapWorldContainer root = session.getWorldManager().getAutoRootContainer();
        baseFile = FMLPaths.GAMEDIR.get().resolve("xaero").resolve("accords_sync").resolve(Minecraft.getInstance().getUser().getProfileId() + "@" + root.getPath().getLastNode() + ".txt");
        base = Files.exists(baseFile) ? lines(Files.readString(baseFile)) : new LinkedHashSet<>();
        Set<String> server = lines(text), here = collect(session);

        // Ours, minus what was deleted on another PC, plus what was added there.
        Set<String> merged = new LinkedHashSet<>(here);
        merged.removeIf(l -> base.contains(l) && !server.contains(l));
        for (String line : server) {
            if (!base.contains(line) || here.contains(line)) {
                merged.add(line);
            }
        }
        if (!merged.equals(here)) {
            write(session, here, merged);
            merged = collect(session); // As Xaero writes them
        }
        Accords.LOG.info("Waypoints: {} here, {} on the server, {} together", here.size(), server.size(), merged.size());
        if (!merged.equals(server)) {
            send(merged);
        }
        remember(merged);
    }

    private static void upload() {
        try {
            MinimapSession session = session();
            if (session == null) {
                return;
            }
            Set<String> here = collect(session);
            if (!here.equals(base)) {
                send(here);
                remember(here);
            }
        } catch (Exception | LinkageError e) {
            Accords.LOG.error("Waypoint sync stopped", e);
            active = false;
        }
    }

    private static void send(Set<String> lines) {
        var connection = Minecraft.getInstance().getConnection();
        if (connection != null && connection.hasChannel(WaypointStore.Sync.TYPE)) {
            byte[] packed = WaypointStore.pack(String.join("\n", lines));
            if (packed.length < 256 * 1024) {
                PacketDistributor.sendToServer(new WaypointStore.Sync(packed));
            }
        }
    }

    private static void remember(Set<String> lines) throws IOException {
        base = lines;
        Files.createDirectories(baseFile.getParent());
        Files.writeString(baseFile, String.join("\n", lines));
    }

    private static Set<String> lines(String text) {
        Set<String> set = new LinkedHashSet<>();
        for (String line : text.split("\n")) {
            if (line.indexOf('\t') > 0) {
                set.add(line);
            }
        }
        return set;
    }

    // ---- Xaero's side

    private static List<MinimapWorld> worlds(MinimapSession session) {
        List<MinimapWorld> worlds = new ArrayList<>();
        session.getWorldManager().getAutoRootContainer().getAllWorldsIterable().forEach(worlds::add);
        return worlds;
    }

    private static Set<String> collect(MinimapSession session) throws IOException {
        Set<String> lines = new LinkedHashSet<>();
        for (MinimapWorld world : worlds(session)) {
            XaeroPath path = world.getFullPath();
            if (path.getNodeCount() != 3) {
                continue; // root / dimension / world
            }
            String key = path.getParent().getLastNode() + "/" + path.getLastNode();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (OutputStreamWriter writer = new OutputStreamWriter(out, StandardCharsets.UTF_8)) {
                io(session).saveWaypoints(world, writer);
            }
            for (String line : out.toString(StandardCharsets.UTF_8).split("\n")) {
                if (line.startsWith("waypoint:")) {
                    lines.add(key + "\t" + line);
                }
            }
        }
        return lines;
    }

    private static void write(MinimapSession session, Set<String> here, Set<String> merged) throws IOException {
        Map<String, List<String>> old = byWorld(here), now = byWorld(merged);
        Set<String> keys = new LinkedHashSet<>(old.keySet());
        keys.addAll(now.keySet());
        XaeroPath root = session.getWorldManager().getAutoRootContainer().getPath();
        for (String key : keys) {
            List<String> lines = now.getOrDefault(key, List.of());
            if (lines.equals(old.getOrDefault(key, List.of()))) {
                continue;
            }
            int slash = key.indexOf('/');
            String dimension = key.substring(0, slash), name = key.substring(slash + 1);
            if (!dimension.startsWith("dim%") || dimension.contains("..") || !name.matches("[\\w$,.-]+") || name.contains("..")) {
                continue; // They become file names on this PC
            }
            MinimapWorld world = session.getWorldManager().addWorld(root.resolve(dimension).resolve(name));
            for (WaypointSet set : world.getIterableWaypointSets()) {
                List<Waypoint> gone = new ArrayList<>();
                set.getWaypoints().forEach(w -> {
                    if (!w.isTemporary()) {
                        gone.add(w);
                    }
                });
                set.removeAll(gone);
            }
            for (String line : lines) {
                try {
                    io(session).checkLine(line.split(":"), world);
                } catch (RuntimeException e) {
                    Accords.LOG.warn("Skipped a waypoint that Xaero can't read: {}", line);
                }
            }
            session.getWorldManagerIO().saveWorld(world);
        }
    }

    private static Map<String, List<String>> byWorld(Set<String> lines) {
        Map<String, List<String>> map = new LinkedHashMap<>();
        for (String line : lines) {
            int tab = line.indexOf('\t');
            map.computeIfAbsent(line.substring(0, tab), k -> new ArrayList<>()).add(line.substring(tab + 1));
        }
        return map;
    }

    private static WaypointIO io;

    private static WaypointIO io(MinimapSession session) {
        if (io == null) {
            io = new WaypointIO(xaero.common.HudMod.INSTANCE);
        }
        return io;
    }
}
