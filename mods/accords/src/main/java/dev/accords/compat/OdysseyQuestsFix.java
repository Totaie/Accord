package dev.accords.compat;

import dev.accords.Accords;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.fml.ModList;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

import java.util.function.Supplier;

/**
 * Works around a bug in Odyssey Quests (Heracles) 2.0.x for NeoForge: its client never calls
 * {@code HeraclesClient.init()}, so {@code Heracles.registryAccessSupplier} stays null on clients
 * of a dedicated server, and the quest sync packet on join throws, kicking the player
 * ("Failed to decode packet ... heracles:sync_quests"). Singleplayer works because the built-in
 * server sets it. This does exactly what that unused init would: the client connection's registries.
 * Reflection, so Accords does not depend on Odyssey; does nothing when it is absent.
 */
public final class OdysseyQuestsFix {

    private OdysseyQuestsFix() {
    }

    public static void onClientSetup(FMLClientSetupEvent event) {
        if (!ModList.get().isLoaded("heracles")) {
            return;
        }
        event.enqueueWork(() -> {
            // The quest sync can arrive before the play connection exists. Items, blocks and the
            // other built-in registries are all a quest needs, so fall back to those, never to EMPTY
            // (an empty registry silently drops every item task: they showed as 0/0).
            RegistryAccess builtIn = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
            Supplier<RegistryAccess> access = () -> {
                ClientPacketListener connection = Minecraft.getInstance().getConnection();
                return connection == null ? builtIn : connection.registryAccess();
            };
            try {
                Class.forName("earth.terrarium.heracles.Heracles")
                        .getMethod("setRegistryAccess", Supplier.class)
                        .invoke(null, access);
                Accords.LOG.info("Accords: set Odyssey Quests' client registry access (works around its join crash)");
            } catch (ReflectiveOperationException | RuntimeException e) {
                Accords.LOG.warn("Accords: could not patch Odyssey Quests' registry access: {}", e.toString());
            }
        });
    }
}
