package dev.accords.compat;

import earth.terrarium.heracles.client.screens.pinned.PinnedQuestDisplay;
import earth.terrarium.heracles.client.handlers.DisplayConfig;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/**
 * Odyssey Quests' NeoForge client handles clicks on the pinned-quest panel but never draws it, so pinned quests
 * were invisible. This draws it. Its default corner is under the pack's minimap, so that one moves to the right side,
 * below the potion icons; players can still drag it anywhere else from the chat screen.
 */
public final class PinnedPanel {

    private static final int RIGHT_SIDE_UPPER = 5;

    private PinnedPanel() {
    }

    public static void render(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.getDebugOverlay().showDebugScreen()) {
            return;
        }
        if (DisplayConfig.pinnedIndex == 0) {
            DisplayConfig.pinnedIndex = RIGHT_SIDE_UPPER;
        }
        PinnedQuestDisplay.render(event.getGuiGraphics());
    }
}
