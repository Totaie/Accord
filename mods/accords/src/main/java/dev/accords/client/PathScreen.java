package dev.accords.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/**
 * "What do you feel like doing?" Shown once, a little after the first join, and again with /paths.
 * Picking a path only decides which quest is pinned on screen; nothing is locked, and wandering is a fine answer.
 */
public final class PathScreen extends Screen {

    private record PathCard(String id, String name, String blurb, ItemStack icon) {
    }

    private static String pendingPaths;
    private static String pendingChosen;

    private final List<PathCard> cards = new ArrayList<>();
    private final List<String> picked = new ArrayList<>();
    private Button done;
    private int cardW;
    private int cardH;
    private int cols;
    private int gridX;
    private int gridY;
    private float opened;

    private PathScreen(String paths, String chosen) {
        super(Component.translatable("accords.paths.title"));
        for (String line : paths.split("\n")) {
            String[] p = line.split("\t", -1);
            if (p.length < 4 || p[0].isBlank()) {
                continue;
            }
            ItemStack icon = ItemStack.EMPTY;
            ResourceLocation id = ResourceLocation.tryParse(p[3]);
            if (id != null && BuiltInRegistries.ITEM.containsKey(id)) {
                icon = new ItemStack(BuiltInRegistries.ITEM.get(id));
            }
            cards.add(new PathCard(p[0], p[1], p[2], icon.isEmpty() ? new ItemStack(Items.COMPASS) : icon));
        }
        for (String c : chosen.split(",")) {
            if (!c.isBlank() && !c.equals("none") && cards.stream().anyMatch(k -> k.id().equals(c))) {
                picked.add(c);
            }
        }
    }

    /** From the server; opens as soon as nothing else is on screen. */
    public static void request(String paths, String chosen) {
        dev.accords.Accords.LOG.info("Path chooser received");
        pendingPaths = paths;
        pendingChosen = chosen;
    }

    static void pollRequest() {
        if (pendingPaths == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.screen != null || mc.getOverlay() != null || JoinCard.active()) {
            return;
        }
        dev.accords.Accords.LOG.info("Path chooser opened");
        mc.setScreen(new PathScreen(pendingPaths, pendingChosen));
        pendingPaths = null;
    }

    @Override
    protected void init() {
        cols = cards.size() > 4 ? 3 : 2;
        int rows = (cards.size() + cols - 1) / cols;
        cardW = Math.min(150, (width - 40 - (cols - 1) * 8) / cols);
        cardH = Math.max(46, Math.min(62, (height - 120 - (rows - 1) * 8) / Math.max(1, rows)));
        int gridW = cols * cardW + (cols - 1) * 8;
        int gridH = rows * cardH + (rows - 1) * 8;
        gridX = (width - gridW) / 2;
        gridY = Math.max(52, (height - gridH) / 2 - 4);
        int by = Math.min(height - 28, gridY + gridH + 14);
        done = addRenderableWidget(Button.builder(Component.translatable("accords.paths.done"), b -> send(String.join(",", picked)))
                .bounds(width / 2 - 154, by, 150, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("accords.paths.wander_button"), b -> send("none"))
                .bounds(width / 2 + 4, by, 150, 20).build());
        done.active = !picked.isEmpty();
    }

    private void send(String choice) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.connection.sendCommand("paths " + choice);
        }
        onClose();
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        for (int i = 0; i < cards.size(); i++) {
            int x = gridX + (i % cols) * (cardW + 8);
            int y = gridY + (i / cols) * (cardH + 8);
            if (mx >= x && mx < x + cardW && my >= y && my < y + cardH) {
                String id = cards.get(i).id();
                if (!picked.remove(id)) {
                    if (picked.size() >= 2) {
                        picked.remove(0);
                    }
                    picked.add(id);
                }
                done.active = !picked.isEmpty();
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1F, 0.35F));
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        opened += partial / 20F;
        float a = BrassTitleScreen.ease(Math.min(1F, opened * 3F));
        Font f = font;
        g.drawCenteredString(f, title, width / 2, gridY - 34, BrassTitleScreen.alpha(0xFFD27A, a));
        g.drawCenteredString(f, Component.translatable("accords.paths.subtitle"), width / 2, gridY - 20, BrassTitleScreen.alpha(0xC8BFAE, a));
        for (int i = 0; i < cards.size(); i++) {
            PathCard c = cards.get(i);
            int x = gridX + (i % cols) * (cardW + 8);
            int y = gridY + (i / cols) * (cardH + 8);
            boolean on = picked.contains(c.id());
            boolean hover = mx >= x && mx < x + cardW && my >= y && my < y + cardH;
            g.fill(x, y, x + cardW, y + cardH, BrassTitleScreen.alpha(on ? 0x1A1608 : 0x05070F, 0.88F * a));
            int edge = on ? 0xE2B258 : hover ? 0x9C8A5E : 0x3A3A44;
            g.renderOutline(x, y, cardW, cardH, BrassTitleScreen.alpha(edge, a));
            g.renderItem(c.icon(), x + 6, y + 6);
            g.drawString(f, c.name(), x + 26, y + 10, BrassTitleScreen.alpha(on ? 0xFFD27A : 0xF2E3C2, a), false);
            if (on) {
                g.drawString(f, "\u2714", x + cardW - 12, y + 6, BrassTitleScreen.alpha(0xFFD27A, a), false);
            }
            int ty = y + 26;
            for (FormattedCharSequence line : f.split(Component.literal(c.blurb()), cardW - 12)) {
                if (ty > y + cardH - 9) {
                    break;
                }
                g.drawString(f, line, x + 6, ty, BrassTitleScreen.alpha(0xB8AF9C, a), false);
                ty += 9;
            }
        }
        g.drawCenteredString(f, Component.translatable("accords.paths.footer"), width / 2, height - 12, BrassTitleScreen.alpha(0x8C8574, a));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
