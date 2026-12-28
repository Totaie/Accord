package dev.accords.client;

import dev.accords.Divisions;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.common.NeoForge;
import vazkii.patchouli.api.PatchouliAPI;

/**
 * Tells the handbook whether land can be claimed on the server being joined ("accords:claims"), so its pages match. The
 * claims setting arrives before the world does, and the book is put together after that.
 */
final class BookFlags {

    private static final String CLAIMS = "accords:claims";

    private BookFlags() {
    }

    static void init() {
        PatchouliAPI.get().setConfigFlag(CLAIMS, true);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingIn e) ->
                PatchouliAPI.get().setConfigFlag(CLAIMS, Divisions.claimsOn()));
    }
}
