package dev.accords.client;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * A Field Note: a small brass-and-navy card that slides in at the left edge when something new happens
 * (the first Create block you place, the first night, the first boss that hits you). It never takes the mouse
 * or pauses the game, waits while a screen is open, and ends with a hint that the note is kept in the journal.
 */
public final class NoteCard {

    private static final int WIDTH = 176;
    private static final int BELOW_MINIMAP = 124;
    private static final int BULLET = 8;
    private static final int TIP = 0xE2B258;
    private static final int PLACE = 0x7FC8A9;
    private static final float SLIDE = 0.35F;
    private static final float FADE = 0.6F;

    private record Note(String title, String text, String icon) {
    }

    private static final Deque<Note> QUEUE = new ArrayDeque<>();
    private static Note current;
    private static float shown;
    private static float life;
    private static long last;
    private static ItemStack iconStack = ItemStack.EMPTY;

    private NoteCard() {
    }

    /** From the server (dev.accords.Notes). */
    public static void show(String title, String text, String icon) {
        dev.accords.Accords.LOG.info("Field Note received: {}", title);
        if (QUEUE.size() < 4) {
            QUEUE.add(new Note(title, text, icon));
        }
    }

    static void render(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        long now = System.currentTimeMillis();
        float dt = last == 0L ? 0F : Math.min(0.25F, (now - last) / 1000F);
        last = now;
        if (mc.level == null || mc.player == null) {
            return;
        }
        // Paused while a screen, the join card, F1 or F3 is up: the note waits rather than being missed.
        boolean blocked = mc.screen != null || mc.options.hideGui || mc.getDebugOverlay().showDebugScreen() || JoinCard.active();
        if (current == null) {
            if (blocked || QUEUE.isEmpty()) {
                return;
            }
            start(mc, QUEUE.poll());
        }
        if (blocked) {
            return;
        }
        shown += dt;
        if (shown >= life) {
            current = null;
            return;
        }
        GuiGraphics g = event.getGuiGraphics();
        g.pose().pushPose();
        g.pose().translate(0F, 0F, 400F);
        draw(g, mc);
        g.pose().popPose();
    }

    private static void start(Minecraft mc, Note note) {
        dev.accords.Accords.LOG.info("Field Note shown: {}", note.title());
        current = note;
        shown = 0F;
        // Long enough to read at a relaxed pace: 5 s plus about 14 characters a second, at most 18 s.
        life = Math.min(18F, 5F + text(note).length() / 14F);
        iconStack = ItemStack.EMPTY;
        ResourceLocation id = ResourceLocation.tryParse(note.icon());
        if (id != null && BuiltInRegistries.ITEM.containsKey(id)) {
            iconStack = new ItemStack(BuiltInRegistries.ITEM.get(id));
        }
        if (iconStack.isEmpty()) {
            iconStack = new ItemStack(Items.WRITABLE_BOOK);
        }
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.1F, 0.7F));
    }

    private static String text(Note note) {
        return note.text().replace("{key}", keyName("key.accords.notes", "`"))
                .replace("{quests}", keyName("key.heracles.open_quests", "U"))
                .replace("{emi}", "E");
    }

    static String keyName(String mapping, String fallback) {
        for (KeyMapping key : Minecraft.getInstance().options.keyMappings) {
            if (mapping.equals(key.getName())) {
                return bracket(key.isUnbound() ? fallback : key.getTranslatedKeyMessage().getString());
            }
        }
        return bracket(fallback);
    }

    /** A lone ` or ; is easy to miss in a sentence: "[`] opens your Field Notes". */
    private static String bracket(String name) {
        return name.length() == 1 ? "[" + name + "]" : name;
    }

    private static void draw(GuiGraphics g, Minecraft mc) {
        Font f = mc.font;
        int textW = WIDTH - 34;
        // A place guide is one line about the place, then "- " lines: things to do there. It gets its own colour.
        String[] parts = text(current).split("\n");
        boolean place = parts.length > 1;
        int accent = place ? PLACE : TIP;
        List<List<FormattedCharSequence>> blocks = new ArrayList<>();
        int textH = 0;
        for (String part : parts) {
            boolean todo = part.startsWith("- ");
            List<FormattedCharSequence> split = f.split(Component.literal(todo ? part.substring(2) : part), todo ? textW - BULLET : textW);
            blocks.add(split);
            textH += split.size() * 10 + (place ? 3 : 0);
        }
        int titleH = 12;
        int h = 8 + titleH + textH + 4 + 10 + 6;
        // Clear of the minimap and its coordinates in the same corner, unless the window is too small for that.
        int y = Math.max(4, Math.min(g.guiHeight() - h - 6, Math.max(BELOW_MINIMAP, (g.guiHeight() - h) / 2 - 10)));

        float in = BrassTitleScreen.ease(shown / SLIDE);
        float out = shown > life - FADE ? BrassTitleScreen.ease((life - shown) / FADE) : 1F;
        float a = Math.min(in, out);
        int x = (int) (-WIDTH + (WIDTH + 6) * in);

        g.fill(x, y, x + WIDTH, y + h, BrassTitleScreen.alpha(0x05070F, 0.86F * a));
        g.fill(x, y, x + 2, y + h, BrassTitleScreen.alpha(accent, a));
        g.fill(x + 2, y, x + WIDTH, y + 1, BrassTitleScreen.alpha(accent, 0.35F * a));
        g.fill(x + 2, y + h - 1, x + WIDTH, y + h, BrassTitleScreen.alpha(accent, 0.35F * a));
        // A thin bar that empties as the note's time runs out
        int bar = (int) ((WIDTH - 2) * (1F - shown / life));
        g.fill(x + 2, y + h - 1, x + 2 + bar, y + h, BrassTitleScreen.alpha(accent, 0.8F * a));

        if (a > 0.1F) {
            g.renderItem(iconStack, x + 9, y + 7);
        }
        int tx = x + 30;
        int ty = y + 8;
        if (a > 0.05F) {
            g.drawString(f, Component.literal(current.title()), tx, ty, BrassTitleScreen.alpha(place ? 0xA9E3CB : 0xFFD27A, a), false);
            ty += titleH;
            for (int i = 0; i < parts.length; i++) {
                boolean todo = parts[i].startsWith("- ");
                if (todo) {
                    g.fill(tx + 1, ty + 3, tx + 3, ty + 5, BrassTitleScreen.alpha(accent, a));
                }
                for (FormattedCharSequence line : blocks.get(i)) {
                    g.drawString(f, line, todo ? tx + BULLET : tx, ty,
                            BrassTitleScreen.alpha(place && !todo ? 0xB9B09C : 0xE8DCC4, a), false);
                    ty += 10;
                }
                ty += place ? 3 : 0;
            }
            ty += 4;
            g.drawString(f, Component.translatable("accords.notes.hint", keyName("key.accords.notes", "`")),
                    tx, ty, BrassTitleScreen.alpha(0x8C8574, a), false);
        }
    }
}
