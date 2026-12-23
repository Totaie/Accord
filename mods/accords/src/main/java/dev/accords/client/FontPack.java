package dev.accords.client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.neoforged.fml.loading.FMLPaths;

import dev.accords.Accords;

/**
 * The pack's lettering is an ordinary resource pack, so anyone can switch it off in Options, Resource Packs.
 * It is switched on once, the first time the game starts with it, and never again after that.
 */
final class FontPack {
    private static final String FILE = "qrafty's-capitalized-font-3.1.zip";

    private FontPack() {
    }

    /** Runs while mods load: the options have been read by then, the resource packs have not. */
    static void switchOnOnce() {
        Path pack = FMLPaths.GAMEDIR.get().resolve("resourcepacks").resolve(FILE);
        Path done = FMLPaths.CONFIGDIR.get().resolve("accords").resolve("font-pack-switched-on");
        if (!Files.exists(pack) || Files.exists(done)) {
            return;
        }
        try {
            Files.createDirectories(done.getParent());
            Files.writeString(done, "The font pack was switched on once. Switch it off in Options, Resource Packs.\n");
            String id = "file/" + FILE;
            add(Minecraft.getInstance().options.resourcePacks, id);
            add(Minecraft.getInstance().options.incompatibleResourcePacks, id);
        } catch (IOException | UnsupportedOperationException e) {
            Accords.LOG.warn("Could not switch on the font pack", e);
        }
    }

    private static void add(List<String> list, String id) {
        if (!list.contains(id)) {
            list.add(id);
        }
    }
}
