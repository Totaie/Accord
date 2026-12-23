package dev.accords.client;

import net.minecraft.client.gui.screens.Screen;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Opens Essential's wardrobe (skins, capes and cosmetics) from the Brass Accord menu, which leaves out the buttons other
 * mods add. By name, so Essential stays optional.
 */
final class EssentialWardrobe {

    private static final Logger LOGGER = LoggerFactory.getLogger("Accords");
    private static final String WARDROBE = "gg.essential.gui.wardrobe.Wardrobe";
    private static Boolean available;

    private EssentialWardrobe() {
    }

    static boolean available() {
        if (available == null) {
            boolean found;
            try {
                Class.forName(WARDROBE, false, EssentialWardrobe.class.getClassLoader());
                found = true;
            } catch (ClassNotFoundException | LinkageError e) {
                found = false;
            }
            available = found;
        }
        return available;
    }

    static void open() {
        try {
            Screen wardrobe = (Screen) Class.forName(WARDROBE).getConstructor().newInstance();
            Class.forName("gg.essential.api.utils.GuiUtil").getMethod("open", Screen.class).invoke(null, wardrobe);
        } catch (ReflectiveOperationException | LinkageError | ClassCastException e) {
            LOGGER.warn("Could not open Essential's wardrobe", e);
        }
    }
}
