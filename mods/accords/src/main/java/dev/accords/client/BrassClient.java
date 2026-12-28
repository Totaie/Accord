package dev.accords.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import org.lwjgl.glfw.GLFW;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.event.ToastAddEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Client-side wiring for the menu and the join card. {@code -Daccords.menu=vanilla} keeps the vanilla menu. */
public final class BrassClient {

    private BrassClient() {
    }

    /** Opens the Field Notes journal. The grave key, because every letter is already taken in this pack. */
    public static final KeyMapping NOTES_KEY = new KeyMapping("key.accords.notes", InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_GRAVE_ACCENT, "key.categories.accords");

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> e.register(NOTES_KEY));
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOW, NoteCard::render);
        if (!"vanilla".equals(System.getProperty("accords.menu"))) {
            NeoForge.EVENT_BUS.addListener(BrassClient::onScreenOpening);
        }
        NeoForge.EVENT_BUS.addListener(BrassClient::onTick);
        if (net.neoforged.fml.ModList.get().isLoaded("patchouli")) {
            BookFlags.init();
        }
        WaypointSync.init();
        FontPack.switchOnOnce();
        NeoForge.EVENT_BUS.addListener(BrassClient::onToast);
        if (net.neoforged.fml.ModList.get().isLoaded("heracles")) {
            NeoForge.EVENT_BUS.addListener(dev.accords.compat.PinnedPanel::render);
            NeoForge.EVENT_BUS.addListener(dev.accords.compat.QuietQuests::onToast);
        }
        // Last, so it covers the minimap and the rest of the HUD.
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, JoinCard::render);
    }

    private static void onScreenOpening(ScreenEvent.Opening event) {
        if (event.getNewScreen() instanceof TitleScreen && !(event.getNewScreen() instanceof BrassTitleScreen)) {
            event.setNewScreen(new BrassTitleScreen());
        }
    }

    /** The book says "New Chapters Unlocked" for every page; the card that unlocked it is already on screen. */
    private static void onToast(ToastAddEvent event) {
        if (event.getToast().getClass().getName().startsWith("vazkii.patchouli.")) {
            event.setCanceled(true);
        }
    }

    private static void onTick(ClientTickEvent.Post event) {
        BrassMusic.tick();
        JoinCard.tick();
        PathScreen.pollRequest();
        while (NOTES_KEY.consumeClick()) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && mc.screen == null && net.neoforged.fml.ModList.get().isLoaded("patchouli")) {
                vazkii.patchouli.api.PatchouliAPI.get().openBookGUI(dev.accords.Handbook.ID);
            }
        }
    }
}
