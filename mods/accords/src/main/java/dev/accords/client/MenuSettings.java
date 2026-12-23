package dev.accords.client;

import dev.accords.Accords;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Pack-specific menu text from config/accords/menu.properties: the pack version in the corner and, when the
 * pack ships with a server, its address for a one-click "Join" button at the top of the menu.
 */
public record MenuSettings(String version, String server, String serverName) {

    private static MenuSettings loaded;

    public static MenuSettings get() {
        if (loaded == null) {
            Properties p = new Properties();
            Path file = FMLPaths.CONFIGDIR.get().resolve("accords").resolve("menu.properties");
            if (Files.exists(file)) {
                try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                    p.load(r);
                } catch (IOException | IllegalArgumentException e) {
                    Accords.LOG.warn("Couldn't read {}: {}", file, e.toString());
                }
            }
            loaded = new MenuSettings(p.getProperty("version", "").trim(), p.getProperty("server", "").trim(), p.getProperty("serverName", "").trim());
        }
        return loaded;
    }
}
