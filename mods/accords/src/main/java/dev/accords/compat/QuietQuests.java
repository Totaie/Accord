package dev.accords.compat;

import earth.terrarium.heracles.client.handlers.PinnedQuests;
import earth.terrarium.heracles.client.toasts.QuestCompletedToast;
import earth.terrarium.heracles.client.toasts.QuestTutorialToast;
import earth.terrarium.heracles.client.toasts.QuestUnlockedToast;
import net.minecraft.client.gui.components.toasts.Toast;
import net.neoforged.neoforge.client.event.ToastAddEvent;

/**
 * Keeps quests out of the way. Odyssey Quests puts up a "Discover Quests!" pop-up that stays until its screen is opened,
 * and another for every quest that unlocks; neither is shown. "Quest complete" only shows for players who have a quest
 * pinned, so somebody who is just playing isn't told they finished things they never set out to do. Rewards wait in the
 * quest screen either way.
 */
public final class QuietQuests {

    private QuietQuests() {
    }

    public static void onToast(ToastAddEvent event) {
        Toast toast = event.getToast();
        if (toast instanceof QuestTutorialToast || toast instanceof QuestUnlockedToast
                || toast instanceof QuestCompletedToast && PinnedQuests.display().isEmpty()) {
            event.setCanceled(true);
        }
    }
}
