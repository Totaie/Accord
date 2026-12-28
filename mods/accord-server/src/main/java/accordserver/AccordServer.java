package accordserver;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

@Mod("accordserver")
public final class AccordServer {

    private static final ModConfigSpec.IntValue GRAVE_MINUTES;
    private static final ModConfigSpec SPEC;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        GRAVE_MINUTES = builder.comment("Minutes (real time) after a death until everybody may break the grave. 0 = only its owner, for ever.")
                .defineInRange("grave_open_after_minutes", 30, 0, 525600);
        SPEC = builder.build();
    }

    public AccordServer(IEventBus bus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, SPEC, "accord-server.toml");
        Ships.init();
        bus.addListener(LiquidFuel::capabilities);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> Ships.clear());
    }

    /** Whether a grave from that moment is old enough for everybody. A grave without a date never is. */
    public static boolean isOpen(long diedAt, long now) {
        int minutes = SPEC.isLoaded() ? GRAVE_MINUTES.get() : 0;
        return minutes > 0 && diedAt > 0 && now - diedAt >= minutes * 60_000L;
    }
}
