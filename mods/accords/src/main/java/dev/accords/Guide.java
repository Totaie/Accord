package dev.accords;

import earth.terrarium.heracles.api.quests.Quest;
import earth.terrarium.heracles.common.handlers.pinned.PinnedQuestHandler;
import earth.terrarium.heracles.common.handlers.progress.QuestProgress;
import earth.terrarium.heracles.common.handlers.progress.QuestProgressHandler;
import earth.terrarium.heracles.common.handlers.progress.QuestsProgress;
import earth.terrarium.heracles.common.handlers.quests.QuestHandler;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.network.PacketDistributor;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Paths instead of one road, and only for those who ask. By default nothing is pinned and nobody is asked anything:
 * players do their own thing, and place guides (Notes) say what a place offers. Whoever wants ideas opens /paths and
 * picks Engineer, Adventurer, Explorer, Builder, Homesteader or Diplomat, up to two at once. The next quest of each
 * chosen path is then pinned on the HUD and moves on, silently, as quests are done.
 *
 * <p>config/accords/paths.txt (written by the quest generator):
 * <pre>
 * [start]                                   steps everyone gets first
 * [path id|Name|One-line blurb|icon item]   a path, then its quest ids in order
 * [milestones]                              quest|text told to the server; "first:quest|text" only for the first player
 * </pre>
 * Only loaded when the quest mod is present.
 */
public final class Guide {

    private static final int PERIOD = 40;
    private static final String TAG = "accords_guide";
    /** For clients from before this line existed. */
    private static final String HELLO = "Go where you like and do what you like. When you reach somewhere interesting, a small card "
            + "says what you can do there.";
    public static final int MAX_PATHS = 2;
    /** The chooser opens this long after the first join (the title card goes first). */
    private static final int CHOOSE_AFTER = 60 * 20;

    public record PathDef(String id, String name, String blurb, String icon, List<String> steps) {
    }

    private record Milestone(String quest, String text, boolean firstOnly) {
    }

    private static List<String> start;
    private static Map<String, PathDef> paths;
    private static List<Milestone> milestones;

    private Guide() {
    }

    // ------------------------------------------------------------------ config

    private static synchronized void load() {
        if (paths != null) {
            return;
        }
        List<String> st = new ArrayList<>();
        Map<String, PathDef> ps = new LinkedHashMap<>();
        List<Milestone> ms = new ArrayList<>();
        Path file = FMLPaths.CONFIGDIR.get().resolve("accords").resolve("paths.txt");
        try {
            if (Files.exists(file)) {
                List<String> section = null;
                boolean inMilestones = false;
                for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                    String s = line.trim();
                    if (s.isEmpty() || s.startsWith("#")) {
                        continue;
                    }
                    if (s.startsWith("[")) {
                        String head = s.substring(1, s.endsWith("]") ? s.length() - 1 : s.length());
                        inMilestones = head.equals("milestones");
                        if (head.equals("start")) {
                            section = st;
                        } else if (head.startsWith("path ")) {
                            String[] f = head.substring(5).split("\\|", -1);
                            List<String> steps = new ArrayList<>();
                            ps.put(f[0].trim(), new PathDef(f[0].trim(), f.length > 1 ? f[1].trim() : f[0],
                                    f.length > 2 ? f[2].trim() : "", f.length > 3 ? f[3].trim() : "minecraft:compass", steps));
                            section = steps;
                        } else {
                            section = null;
                        }
                        continue;
                    }
                    if (inMilestones) {
                        int bar = s.indexOf('|');
                        if (bar > 0) {
                            String q = s.substring(0, bar).trim();
                            boolean first = q.startsWith("first:");
                            ms.add(new Milestone(first ? q.substring(6) : q, s.substring(bar + 1).trim(), first));
                        }
                    } else if (section != null) {
                        section.add(s);
                    }
                }
            } else {
                Accords.LOG.warn("{} is missing: no paths, nothing will be pinned", file);
            }
        } catch (IOException e) {
            Accords.LOG.warn("Couldn't read {}: {}", file, e.toString());
        }
        start = st;
        milestones = ms;
        paths = ps;
    }

    public static Map<String, PathDef> paths() {
        load();
        return paths;
    }

    public static void reload() {
        synchronized (Guide.class) {
            paths = null;
        }
    }

    // ------------------------------------------------------------------ player state

    private static CompoundTag data(ServerPlayer player) {
        CompoundTag persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
        CompoundTag tag = persisted.getCompound(TAG);
        persisted.put(TAG, tag);
        return tag;
    }

    /** The paths this player follows; empty if none chosen yet or wandering. */
    public static List<String> chosen(ServerPlayer player) {
        String s = data(player).getString("paths");
        List<String> out = new ArrayList<>();
        if (!s.isEmpty() && !s.equals("none")) {
            for (String p : s.split(",")) {
                if (paths().containsKey(p)) {
                    out.add(p);
                }
            }
        }
        return out;
    }

    public static String chosenRaw(ServerPlayer player) {
        return data(player).getString("paths");
    }

    // ------------------------------------------------------------------ quest lookups

    private static QuestsProgress progress(ServerPlayer player) {
        return QuestProgressHandler.getProgress(player.server, player.getUUID());
    }

    private static String nextIn(QuestsProgress progress, List<String> steps) {
        for (String id : steps) {
            if (QuestHandler.get(id) != null && !isDone(progress, id)) {
                return firstOpen(progress, id, 0);
            }
        }
        return null;
    }

    /** The quest itself or, if a prerequisite outside the path is missing, that prerequisite. */
    private static String firstOpen(QuestsProgress progress, String id, int depth) {
        Quest quest = QuestHandler.get(id);
        if (quest != null && depth < 32) {
            for (String dep : quest.dependencies()) {
                if (QuestHandler.get(dep) != null && !isDone(progress, dep)) {
                    return firstOpen(progress, dep, depth + 1);
                }
            }
        }
        return id;
    }

    private static boolean isDone(QuestsProgress progress, String id) {
        QuestProgress p = progress.getProgress(id);
        return p != null && p.isComplete();
    }

    private static String title(String id) {
        Quest quest = QuestHandler.get(id);
        return quest == null ? "" : quest.display().title().getString();
    }

    /** Pin slot -> quest: the start steps until they are done, then one per chosen path. */
    private static Map<String, String> targets(ServerPlayer player) {
        load();
        QuestsProgress progress = progress(player);
        Map<String, String> out = new LinkedHashMap<>();
        List<String> mine = chosen(player);
        String s = mine.isEmpty() && !AccordsConfig.PIN_FIRST_STEPS.get() ? null : nextIn(progress, start);
        if (s != null) {
            out.put("start", s);
        }
        for (String p : mine) {
            String next = nextIn(progress, paths.get(p).steps());
            if (next != null) {
                out.put(p, next);
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ events

    public static void onLogin(ServerPlayer player) {
        CompoundTag tag = data(player);
        boolean first = !tag.getBoolean("welcomed");
        tag.putBoolean("welcomed", true);
        Map<String, String> t = targets(player);
        String shown = t.isEmpty() ? "" : title(t.values().iterator().next());
        PacketDistributor.sendToPlayer(player, new JoinCardPayload(first, shown));
        if (first) {
            player.sendSystemMessage(Component.translatableWithFallback("accords.guide.hello", HELLO).withStyle(ChatFormatting.GOLD));
            if (AccordsConfig.CHOOSER_ON_JOIN.get()) {
                tag.putInt("chooseIn", CHOOSE_AFTER);
            }
        }
        // The client may not have the quest list yet, and a pin it can't place is dropped (HeraclesPinnedPacketMixin).
        // So pins go out a moment later from the tick below, quietly because the title card already said it.
        tag.putInt("settling", 2);
    }

    public static void openChooser(ServerPlayer player) {
        StringBuilder sb = new StringBuilder();
        for (PathDef p : paths().values()) {
            sb.append(p.id()).append('\t').append(p.name()).append('\t').append(p.blurb()).append('\t').append(p.icon()).append('\n');
        }
        Accords.LOG.info("Path chooser for {}", player.getGameProfile().getName());
        PacketDistributor.sendToPlayer(player, new PathsPayload(sb.toString(), chosenRaw(player)));
    }

    /** Sets the player's paths ("none" to wander). Returns the reply for chat. */
    public static Component choose(ServerPlayer player, String raw) {
        load();
        List<String> picked = new ArrayList<>();
        boolean none = false;
        for (String s : raw.toLowerCase(Locale.ROOT).split("[,\\s]+")) {
            if (s.isEmpty()) {
                continue;
            }
            if (s.equals("none") || s.equals("wander")) {
                none = true;
            } else if (paths.containsKey(s)) {
                if (!picked.contains(s) && picked.size() < MAX_PATHS) {
                    picked.add(s);
                }
            } else {
                return Component.translatable("accords.paths.unknown", s, String.join(", ", paths.keySet()))
                        .withStyle(ChatFormatting.RED);
            }
        }
        CompoundTag tag = data(player);
        tag.putString("paths", picked.isEmpty() || none ? "none" : String.join(",", picked));
        tag.remove("chooseIn");
        update(player, tag, targets(player), true);
        PinnedQuestHandler.sync(player);
        if (picked.isEmpty() || none) {
            return Component.translatable("accords.paths.wander").withStyle(ChatFormatting.GOLD);
        }
        MutableComponent out = Component.translatable("accords.paths.set",
                Component.literal(String.join(" + ", picked.stream().map(p -> paths.get(p).name()).toList()))
                        .withStyle(ChatFormatting.YELLOW)).withStyle(ChatFormatting.GOLD);
        Map<String, String> t = targets(player);
        for (String p : picked) {
            String q = t.get(p);
            if (q != null) {
                out.append(Component.literal("\n  " + paths.get(p).name() + ": ").withStyle(ChatFormatting.GRAY))
                        .append(Component.literal(title(q)).withStyle(ChatFormatting.WHITE));
            }
        }
        player.playNotifySound(SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.MASTER, 0.5F, 1.2F);
        return out;
    }

    /** A line per path: name, blurb, what's next. */
    public static Component describe(ServerPlayer player) {
        load();
        List<String> mine = chosen(player);
        Map<String, String> t = targets(player);
        MutableComponent out = Component.translatable("accords.paths.list").withStyle(ChatFormatting.GOLD);
        for (PathDef p : paths.values()) {
            boolean on = mine.contains(p.id());
            MutableComponent name = Component.literal("\n " + (on ? "▶ " : "  ") + p.name())
                    .withStyle(s -> s.withColor(on ? ChatFormatting.YELLOW : ChatFormatting.WHITE)
                            .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/paths " + p.id()))
                            .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(p.blurb()))));
            out.append(name).append(Component.literal(" - " + p.blurb()).withStyle(ChatFormatting.GRAY));
            if (on && t.get(p.id()) != null) {
                out.append(Component.literal("\n     next: " + title(t.get(p.id()))).withStyle(ChatFormatting.GREEN));
            }
        }
        return out;
    }

    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % PERIOD != 0) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            CompoundTag tag = data(player);
            if (!tag.getBoolean("welcomed")) {
                continue;
            }
            announceMilestones(player, tag);
            int chooseIn = tag.getInt("chooseIn");
            if (chooseIn > 0) {
                chooseIn -= PERIOD;
                if (chooseIn <= 0) {
                    tag.remove("chooseIn");
                    if (tag.getString("paths").isEmpty()) {
                        openChooser(player);
                    }
                } else {
                    tag.putInt("chooseIn", chooseIn);
                }
            }
            int settling = tag.getInt("settling");
            if (settling > 1) {
                tag.putInt("settling", settling - 1);
            } else if (settling == 1) {
                tag.remove("settling");
                update(player, tag, targets(player), true);
                PinnedQuestHandler.sync(player);
            } else {
                update(player, tag, targets(player), false);
            }
        }
    }

    /** Moves the guide's pins when a step changes. No chat line and no sound. Pins the player added are left alone. */
    private static void update(ServerPlayer player, CompoundTag tag, Map<String, String> targets, boolean quiet) {
        CompoundTag old = tag.getCompound("pins");
        // Older saves had one pin under "pin".
        if (tag.contains("pin")) {
            String legacy = tag.getString("pin");
            tag.remove("pin");
            if (!legacy.isEmpty()) {
                old.putString("legacy", legacy);
            }
        }
        Set<String> wantQuests = new LinkedHashSet<>(targets.values());
        Set<String> haveQuests = new LinkedHashSet<>();
        for (String k : old.getAllKeys()) {
            haveQuests.add(old.getString(k));
        }
        if (wantQuests.equals(haveQuests) && old.getAllKeys().equals(targets.keySet())) {
            return;
        }
        Set<String> pins = PinnedQuestHandler.getPinned(player);
        for (String q : haveQuests) {
            if (!wantQuests.contains(q)) {
                pins.remove(q);
            }
        }
        pins.addAll(wantQuests);
        PinnedQuestHandler.sync(player);
        CompoundTag now = new CompoundTag();
        targets.forEach(now::putString);
        tag.put("pins", now);
        if (quiet) {
            return;
        }
        load();
        // A path just ran out: say so once, and suggest another.
        for (String p : chosen(player)) {
            if (!targets.containsKey(p) && old.contains(p)) {
                player.sendSystemMessage(Component.translatable("accords.paths.finished", paths.get(p).name())
                        .withStyle(ChatFormatting.GOLD));
            }
        }
    }

    private static void announceMilestones(ServerPlayer player, CompoundTag tag) {
        load();
        if (milestones.isEmpty()) {
            return;
        }
        QuestsProgress progress = progress(player);
        CompoundTag told = tag.getCompound("told");
        boolean changed = false;
        AccordsData data = null;
        for (Milestone m : milestones) {
            if (told.getBoolean(m.quest()) || !isDone(progress, m.quest())) {
                continue;
            }
            told.putBoolean(m.quest(), true);
            changed = true;
            if (m.firstOnly()) {
                if (data == null) {
                    data = AccordsData.get(player.server);
                }
                if (!data.firsts.add(m.quest())) {
                    continue;
                }
                data.setDirty();
            }
            Component line = Component.literal(player.getGameProfile().getName()).withStyle(ChatFormatting.GOLD)
                    .append(Component.literal(" " + m.text()).withStyle(ChatFormatting.YELLOW));
            player.server.getPlayerList().broadcastSystemMessage(line, false);
            for (ServerPlayer other : player.server.getPlayerList().getPlayers()) {
                other.playNotifySound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.MASTER, 0.4F, 1F);
            }
        }
        if (changed) {
            tag.put("told", told);
        }
    }
}
