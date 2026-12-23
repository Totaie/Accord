package accordstorage;

import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@Mod("accordstorage")
public final class AccordStorage {

    /** Server ticks since the game started. Only the server thread writes it. */
    public static volatile int tick;

    public AccordStorage() {
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Pre event) -> tick++);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> tick += Rejections.LIFETIME + 1);
    }
}
