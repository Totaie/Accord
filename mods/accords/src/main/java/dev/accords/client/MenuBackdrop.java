package dev.accords.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.accords.Accords;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * The pack's menu background: real screenshots of the pack's terrain with shaders on (taken with
 * modpack-work/scripts/menu_shoot.py), slowly drifting and cross-fading from one to the next, with a
 * little parallax from the mouse. Replaces the vanilla panorama on every menu screen.
 */
public final class MenuBackdrop {

    /** Shots, in order. The first is what a new player sees first. Size of the PNGs in the resource pack. */
    private static final int SHOTS = 5;
    private static final int TW = 1920;
    private static final int TH = 1080;
    private static final float HOLD = 26F;
    private static final float CROSS = 3.5F;

    private static final long START = System.currentTimeMillis();
    private static float mouseX;
    private static float mouseY;
    private static long lastFrame;

    private MenuBackdrop() {
    }

    static ResourceLocation tex(String name) {
        return ResourceLocation.fromNamespaceAndPath(Accords.MOD_ID, "textures/gui/menu/" + name + ".png");
    }

    public static void render(GuiGraphics g, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        long now = System.currentTimeMillis();
        float t = (now - START) / 1000F;
        float dt = Mth.clamp((now - lastFrame) / 1000F, 0F, 0.1F);
        lastFrame = now;
        double sw = Math.max(1, mc.getWindow().getScreenWidth());
        double sh = Math.max(1, mc.getWindow().getScreenHeight());
        float ease = 1F - (float) Math.exp(-dt * 2.5F);
        mouseX += (Mth.clamp((float) (mc.mouseHandler.xpos() / sw * 2 - 1), -1F, 1F) - mouseX) * ease;
        mouseY += (Mth.clamp((float) (mc.mouseHandler.ypos() / sh * 2 - 1), -1F, 1F) - mouseY) * ease;

        RenderSystem.disableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        float cycle = HOLD + CROSS;
        int index = (int) (t / cycle);
        float into = t - index * cycle;
        shot(g, index, into, w, h, 1F);
        if (into > HOLD) {
            float a = BrassTitleScreen.ease((into - HOLD) / CROSS);
            shot(g, index + 1, into - cycle, w, h, a);
        }
        g.setColor(1F, 1F, 1F, 1F);
        RenderSystem.enableDepthTest();
    }

    /** One shot at its point in a slow drift: a gentle push in, panning the way it was going. */
    private static void shot(GuiGraphics g, int index, float into, int w, int h, float alpha) {
        float span = HOLD + CROSS * 2;
        float k = Mth.clamp((into + CROSS) / span, 0F, 1F);
        float dir = index % 2 == 0 ? 1F : -1F;
        float cover = Math.max((float) w / TW, (float) h / TH);
        float scale = cover * (1.06F + 0.05F * k);
        float lw = TW * scale;
        float lh = TH * scale;
        float slackX = (lw - w) / 2F;
        float slackY = (lh - h) / 2F;
        // Keep 40% of the slack for the mouse; the drift uses the rest.
        float x = -slackX + dir * (k - 0.5F) * slackX * 1.1F - mouseX * slackX * 0.4F;
        float y = -slackY - mouseY * slackY * 0.4F;
        g.setColor(1F, 1F, 1F, alpha);
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(x, y, 0F);
        pose.scale(scale, scale, 1F);
        g.blit(tex("shot" + (index % SHOTS)), 0, 0, 0F, 0F, TW, TH, TW, TH);
        pose.popPose();
    }
}
