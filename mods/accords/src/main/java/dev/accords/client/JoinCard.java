package dev.accords.client;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/**
 * The title card when you enter a world: the view fades up from black between letterbox bars while the
 * fanfare plays, the logo and a welcome fade in over it, with the next thing to do, then it all fades away.
 * It only draws; you can move and act from the first moment. The server asks for it (see dev.accords.Guide).
 */
public final class JoinCard {

    private static final float FADE_FROM_BLACK = 3.0F;
    private static final float LOGO_IN = 0.8F;
    private static final float TEXT_IN = 2.8F;
    private static final float OUT = 7.0F;
    private static final float END = 8.4F;

    private static boolean pending;
    private static boolean first;
    private static String next = "";
    private static long start;

    private JoinCard() {
    }

    /** From the server; the world may still be loading, so it starts when the loading screen is gone. */
    public static void request(boolean firstJoin, String nextStep) {
        pending = true;
        first = firstJoin;
        next = nextStep;
        start = 0L;
    }

    /** True while the card is waiting or showing, so other HUD cards hold back. */
    static boolean active() {
        return pending || start != 0L;
    }

    static void tick() {
        if (!pending) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return;
        }
        if (mc.screen == null && mc.getOverlay() == null) {
            pending = false;
            start = System.currentTimeMillis();
            BrassMusic.playJoin();
        }
    }

    static void render(RenderGuiEvent.Post event) {
        boolean waiting = pending;
        if (start == 0L && !waiting) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        GuiGraphics g = event.getGuiGraphics();
        // HUD layers (chat especially) draw at high z; go above all of them.
        g.pose().pushPose();
        g.pose().translate(0F, 0F, 3000F);
        draw(g, mc, waiting);
        g.pose().popPose();
    }

    private static void draw(GuiGraphics g, Minecraft mc, boolean waiting) {
        int w = g.guiWidth();
        int h = g.guiHeight();
        if (waiting) {
            g.fill(0, 0, w, h, 0xFF000000);
            return;
        }
        float t = (System.currentTimeMillis() - start) / 1000F;
        if (t >= END) {
            start = 0L;
            return;
        }
        float out = 1F - BrassTitleScreen.ease((t - OUT) / (END - OUT));

        // Fades up from black, so chunks popping in and the HUD arriving are never seen
        float black = 1F - BrassTitleScreen.ease(t / FADE_FROM_BLACK);
        if (black > 0.004F) {
            g.fill(0, 0, w, h, BrassTitleScreen.alpha(0x000000, black));
        }
        // Letterbox bars slide in, and out again at the end
        int bar = (int) (h * 0.11F * BrassTitleScreen.ease(t / 0.6F) * out);
        if (bar > 0) {
            g.fill(0, 0, w, bar, 0xFF000000);
            g.fill(0, h - bar, w, h, 0xFF000000);
        }
        // A soft dark band behind the words, so they read against bright snow
        float band = BrassTitleScreen.ease((t - LOGO_IN) / 1F) * out;
        int bandTop = (int) (h * 0.22F);
        int bandBottom = (int) (h * 0.64F);
        g.fillGradient(0, bandTop, w, (bandTop + bandBottom) / 2, BrassTitleScreen.alpha(0x05070F, 0F), BrassTitleScreen.alpha(0x05070F, 0.78F * band));
        g.fillGradient(0, (bandTop + bandBottom) / 2, w, bandBottom, BrassTitleScreen.alpha(0x05070F, 0.78F * band), BrassTitleScreen.alpha(0x05070F, 0F));

        float logo = BrassTitleScreen.ease((t - LOGO_IN) / 1.1F) * out;
        if (logo > 0.01F) {
            float logoW = Math.min(w * 0.44F, 360F);
            float logoH = logoW * BrassTitleScreen.LOGO_H / BrassTitleScreen.LOGO_W;
            float grow = 1F + 0.05F * (1F - BrassTitleScreen.ease(t / 8F));
            float drawW = logoW * grow;
            float drawH = logoH * grow;
            float y = h * 0.33F;
            BrassTitleScreen.drawLogo(g, (w - drawW) / 2F, y, drawW, drawH, logo, t);

            int ruleY = (int) (y + logoH + 10);
            int half = (int) (logoW * 0.5F * BrassTitleScreen.ease((t - 1.2F) / 1.4F));
            g.fill(w / 2 - half, ruleY, w / 2 + half, ruleY + 1, BrassTitleScreen.alpha(0xE2B258, logo));

            float text = BrassTitleScreen.ease((t - TEXT_IN) / 0.9F) * out;
            if (text > 0.02F && mc.player != null) {
                Font f = mc.font;
                String name = mc.player.getGameProfile().getName();
                Component hello = Component.translatable(first ? "accords.join.first" : "accords.join.back", name);
                g.drawCenteredString(f, hello, w / 2, ruleY + 8, BrassTitleScreen.alpha(0xF2E3C2, text));
                int line = ruleY + 22;
                if (first) {
                    g.drawCenteredString(f, Component.translatable("accords.join.goal"), w / 2, line, BrassTitleScreen.alpha(0xD9CDB4, text));
                    line += 14;
                }
                if (!next.isEmpty()) {
                    g.drawCenteredString(f, Component.translatable("accords.join.next", next), w / 2, line, BrassTitleScreen.alpha(0xFFD27A, text));
                    line += 14;
                    // Only for players who chose a path; everyone else is just welcomed.
                    g.drawCenteredString(f, Component.translatable("accords.join.quests", questKey(mc)), w / 2, line, BrassTitleScreen.alpha(0xC8BFAE, text));
                }
            }
        }
    }

    private static Component questKey(Minecraft mc) {
        for (KeyMapping key : mc.options.keyMappings) {
            if ("key.heracles.open_quests".equals(key.getName())) {
                return key.getTranslatedKeyMessage();
            }
        }
        return Component.literal("U");
    }
}
