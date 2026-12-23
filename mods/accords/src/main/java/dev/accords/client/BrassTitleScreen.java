package dev.accords.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.SharedConstants;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.SafetyScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.gui.ModListScreen;

import java.util.ArrayList;
import java.util.List;

/**
 * The Brass Accord main menu. Stays a {@link TitleScreen} so everything that checks for "the title screen"
 * keeps working, but draws its own scene, logo and buttons. It doesn't run the vanilla screen's init or
 * render, so buttons other mods add to the vanilla layout never appear here.
 */
public final class BrassTitleScreen extends TitleScreen {

    static final ResourceLocation LOGO = MenuBackdrop.tex("logo");
    static final ResourceLocation GEAR = MenuBackdrop.tex("gear");
    static final ResourceLocation SCRIM = MenuBackdrop.tex("scrim");
    static final int LOGO_W = 1225;
    static final int LOGO_H = 147;
    /** Where the O of ACCORD is, for the gear: fractions of the logo's width, height and width. */
    static final float GEAR_X = 0.75893F;
    static final float GEAR_Y = 0.50047F;
    static final float GEAR_SIZE = 0.15020F;
    /** The gear is a strip of 32 pictures (8 by 4) covering a quarter turn, so its light and depth stay right while it turns. */
    private static final int GEAR_PX = 184;
    private static final int GEAR_FRAMES = 32;

    private static final int BUTTON_W = 150;
    private static final int BUTTON_H = 20;
    private static final int BUTTON_GAP = 23;

    private final List<GuiEventListener> mine = new ArrayList<>();
    private long fadeStart;
    private boolean pruned;
    private int logoX;
    private int logoY;
    private int logoW;
    private int logoH;

    public BrassTitleScreen() {
        super(false);
    }

    @Override
    protected void init() {
        mine.clear();
        pruned = false;
        MenuSettings settings = MenuSettings.get();

        logoW = Math.min(Math.max(170, (int) (width * 0.36F)), (int) (height * 2.2F));
        logoH = logoW * LOGO_H / LOGO_W;
        logoX = Math.max(20, (int) (width * 0.05F));
        boolean wardrobe = EssentialWardrobe.available();
        int rows = (settings.server().isEmpty() ? 5 : 6) + (wardrobe ? 1 : 0);
        int blockH = logoH + 34 + rows * BUTTON_GAP;
        logoY = Math.max(14, (height - blockH) / 2 - (int) (height * 0.05F));
        int y = logoY + logoH + 34;

        List<MenuButton> buttons = new ArrayList<>();
        if (!settings.server().isEmpty()) {
            String name = settings.serverName().isEmpty() ? "the server" : settings.serverName();
            buttons.add(new MenuButton(logoX, y, BUTTON_W + 40, BUTTON_H, Component.literal("Join " + name), b -> joinServer(settings), true));
            y += BUTTON_GAP;
        }
        buttons.add(new MenuButton(logoX, y, BUTTON_W, BUTTON_H, Component.translatable("menu.singleplayer"),
                b -> minecraft.setScreen(new SelectWorldScreen(this)), settings.server().isEmpty()));
        y += BUTTON_GAP;
        buttons.add(new MenuButton(logoX, y, BUTTON_W, BUTTON_H, Component.translatable("menu.multiplayer"), b -> {
            Screen next = minecraft.options.skipMultiplayerWarning ? new JoinMultiplayerScreen(this) : new SafetyScreen(this);
            minecraft.setScreen(next);
        }, false));
        y += BUTTON_GAP;
        buttons.add(new MenuButton(logoX, y, BUTTON_W, BUTTON_H, Component.translatable("accords.menu.mods"), b -> openMods(), false));
        y += BUTTON_GAP;
        if (wardrobe) {
            buttons.add(new MenuButton(logoX, y, BUTTON_W, BUTTON_H, Component.translatable("accords.menu.wardrobe"), b -> EssentialWardrobe.open(), false));
            y += BUTTON_GAP;
        }
        buttons.add(new MenuButton(logoX, y, BUTTON_W, BUTTON_H, Component.translatable("menu.options"),
                b -> minecraft.setScreen(new OptionsScreen(this, minecraft.options)), false));
        y += BUTTON_GAP;
        buttons.add(new MenuButton(logoX, y, BUTTON_W, BUTTON_H, Component.translatable("menu.quit"), b -> minecraft.stop(), false));

        int i = 0;
        for (MenuButton b : buttons) {
            b.order = i++;
            addRenderableWidget(b);
            mine.add(b);
        }
    }

    /** Better Mod List's screen has the pack's grouping; fall back to NeoForge's list without it. */
    private void openMods() {
        if (ModList.get().isLoaded("mod_menu")) {
            try {
                minecraft.setScreen((Screen) Class.forName("com.terraformersmc.mod_menu.gui.ModsScreen")
                        .getConstructor(Screen.class).newInstance(this));
                return;
            } catch (ReflectiveOperationException | LinkageError ignored) {
                // use the plain list
            }
        }
        minecraft.setScreen(new ModListScreen(this));
    }

    private void joinServer(MenuSettings settings) {
        ServerData data = new ServerData(settings.serverName().isEmpty() ? "Brass Accord" : settings.serverName(), settings.server(), ServerData.Type.OTHER);
        ConnectScreen.startConnecting(this, minecraft, ServerAddress.parseString(settings.server()), data, false, null);
    }

    @Override
    public void tick() {
        // The vanilla tick only drives Realms notifications, which this screen doesn't show.
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (!pruned) {
            // Other mods add their buttons to the title screen from init events; they belong to the vanilla layout.
            for (GuiEventListener child : new ArrayList<>(children())) {
                if (!mine.contains(child)) {
                    removeWidget(child);
                }
            }
            pruned = true;
        }
        boolean ready = minecraft.getOverlay() == null;
        if (ready && fadeStart == 0L) {
            fadeStart = System.currentTimeMillis();
            BrassMusic.wantTheme();
        }
        float t = fadeStart == 0L ? 0F : (System.currentTimeMillis() - fadeStart) / 1000F;

        MenuBackdrop.render(g, width, height);
        scrim(g);

        float logoAlpha = ease((t - 0.7F) / 1.2F);
        if (logoAlpha > 0.01F) {
            drawLogo(g, logoX, logoY + (int) ((1F - logoAlpha) * 6F), logoW, logoH, logoAlpha, t);
            int lineW = (int) (logoW * ease((t - 1.0F) / 1.0F));
            int ruleY = logoY + logoH + 7;
            g.fill(logoX, ruleY, logoX + lineW, ruleY + 1, alpha(0xE2B258, logoAlpha));
            Font f = font;
            g.drawString(f, Component.translatable("accords.menu.tagline"), logoX, ruleY + 6, alpha(0xF2E3C2, ease((t - 1.5F) / 0.9F)), true);
        }

        for (GuiEventListener child : children()) {
            if (child instanceof MenuButton b) {
                b.fade = ease((t - 1.5F - b.order * 0.12F) / 0.6F);
            }
        }
        for (Renderable r : renderables) {
            r.render(g, mouseX, mouseY, partialTick);
        }

        float footer = ease((t - 2.4F) / 1.0F);
        if (footer > 0.02F) {
            MenuSettings settings = MenuSettings.get();
            String left = "Brass Accord" + (settings.version().isEmpty() ? "" : " " + settings.version())
                    + "  ·  Minecraft " + SharedConstants.getCurrentVersion().getName() + "  ·  " + ModList.get().size() + " mods";
            g.drawString(font, left, logoX, height - 13, alpha(0xC8BFAE, footer * 0.85F), true);
            String right = "Copyright Mojang AB. Do not distribute!";
            g.drawString(font, right, width - font.width(right) - 6, height - 13, alpha(0xC8BFAE, footer * 0.55F), true);
        }

        float black = ready ? 1F - ease(t / 1.8F) : 1F;
        if (black > 0.004F) {
            RenderSystem.disableDepthTest();
            g.fill(0, 0, width, height, alpha(0x000000, black));
            RenderSystem.enableDepthTest();
        }
    }

    /** Darkens the left of the screen behind the menu, and the foot behind the small print. */
    private void scrim(GuiGraphics g) {
        drawScrim(g, 0, 0, Math.min(width, (int) (logoX + logoW + width * 0.16F)), height, 0.80F);
        g.fillGradient(0, height - 34, width, height, 0x00070A18, 0xB0070A18);
    }

    static void drawScrim(GuiGraphics g, int x, int y, int w, int h, float alpha) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.setColor(1F, 1F, 1F, alpha);
        g.blit(SCRIM, x, y, w, h, 0F, 0F, 512, 64, 512, 64);
        g.setColor(1F, 1F, 1F, 1F);
    }

    /** The logo with its gear turning in the O. Shared with the join card. */
    static void drawLogo(GuiGraphics g, float x, float y, float w, float h, float alpha, float time) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.setColor(1F, 1F, 1F, alpha);
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(x, y, 0F);
        pose.scale(w / LOGO_W, h / LOGO_H, 1F);
        g.blit(LOGO, 0, 0, 0F, 0F, LOGO_W, LOGO_H, LOGO_W, LOGO_H);
        pose.popPose();

        // Spins up fast as the logo arrives, then settles to a steady turn.
        float angle = time * 26F + 300F * (1F - (float) Math.exp(-time * 1.1F));
        float size = w * GEAR_SIZE;
        drawGear(g, x + w * GEAR_X, y + h * GEAR_Y, size, angle);
        g.setColor(1F, 1F, 1F, 1F);
    }

    /** The brass gear, turned by an angle in degrees. The picture nearest to the angle is used, and turned the last degree or so. */
    static void drawGear(GuiGraphics g, float centerX, float centerY, float size, float angle) {
        float step = 90F / GEAR_FRAMES;
        int index = Math.round(angle / step);
        int frame = Math.floorMod(index, GEAR_FRAMES);
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(centerX, centerY, 0F);
        pose.mulPose(Axis.ZP.rotationDegrees(angle - index * step));
        pose.scale(size / GEAR_PX, size / GEAR_PX, 1F);
        pose.translate(-GEAR_PX / 2F, -GEAR_PX / 2F, 0F);
        g.blit(GEAR, 0, 0, frame % 8 * GEAR_PX, frame / 8 * GEAR_PX, GEAR_PX, GEAR_PX, GEAR_PX * 8, GEAR_PX * 4);
        pose.popPose();
    }

    static float ease(float t) {
        float c = Mth.clamp(t, 0F, 1F);
        return c * c * (3F - 2F * c);
    }

    static int alpha(int rgb, float a) {
        return ((int) (Mth.clamp(a, 0F, 1F) * 255F) << 24) | (rgb & 0xFFFFFF);
    }

    /** A menu row: no box, just text, a brass bar and a small turning gear when it's hovered. */
    private static final class MenuButton extends Button {
        final boolean primary;
        int order;
        float fade = 1F;
        private float hover;
        private long last = System.currentTimeMillis();

        MenuButton(int x, int y, int w, int h, Component label, OnPress press, boolean primary) {
            super(x, y, w, h, label, press, DEFAULT_NARRATION);
            this.primary = primary;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            long now = System.currentTimeMillis();
            float dt = Math.min(0.1F, (now - last) / 1000F);
            last = now;
            float target = isHoveredOrFocused() && fade > 0.9F ? 1F : 0F;
            hover += (target - hover) * (1F - (float) Math.exp(-dt * 14F));
            float a = fade;
            if (a < 0.02F) {
                return;
            }
            int x = getX();
            int y = getY();
            int w = getWidth();
            int h = getHeight();
            // A backing strip that fades away to the right
            drawScrim(g, x, y, w, h, a * ((primary ? 0.55F : 0.34F) + hover * 0.5F));
            // Brass bar on the left, wider when hovered
            int bar = 1 + (int) (hover * 2.5F);
            g.fill(x, y, x + bar, y + h, alpha(primary ? 0xF4C96E : 0xB88C42, a * (0.55F + 0.45F * hover)));
            // Underline that sweeps out on hover
            int under = (int) (w * hover);
            if (under > 0) {
                g.fill(x, y + h - 1, x + under, y + h, alpha(0xE2B258, a));
            }
            int textX = x + 9 + (int) (hover * 13F);
            int color = lerp(primary ? 0xF8DFA4 : 0xF2EADA, 0xFFD27A, hover);
            g.drawString(Minecraft().font, getMessage(), textX, y + (h - 8) / 2, alpha(color, a), true);
            if (hover > 0.03F) {
                float angle = (now % 100000L) / 1000F * 110F;
                RenderSystem.enableBlend();
                g.setColor(1F, 1F, 1F, a * hover);
                drawGear(g, x + 11F, y + h / 2F, 13F, angle);
                g.setColor(1F, 1F, 1F, 1F);
            }
        }

        private static net.minecraft.client.Minecraft Minecraft() {
            return net.minecraft.client.Minecraft.getInstance();
        }

        private static int lerp(int a, int b, float t) {
            int r = (int) Mth.lerp(t, (a >> 16) & 255, (b >> 16) & 255);
            int g = (int) Mth.lerp(t, (a >> 8) & 255, (b >> 8) & 255);
            int bl = (int) Mth.lerp(t, a & 255, b & 255);
            return (r << 16) | (g << 8) | bl;
        }
    }
}
