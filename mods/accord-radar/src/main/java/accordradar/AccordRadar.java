package accordradar;

import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

@Mod("accordradar")
public final class AccordRadar {

    private static final ModConfigSpec.IntValue RANGE;
    private static final ModConfigSpec SPEC;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        RANGE = builder.comment("The farthest a Sky Radar with its dishes below the mount can see, in blocks. Its dishes still count as usual.")
                .defineInRange("look_down_max_range", 4096, 64, 4096);
        SPEC = builder.build();
    }

    public AccordRadar(ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, SPEC, "accord-radar.toml");
    }

    public static float maxRange() {
        return SPEC.isLoaded() ? RANGE.get() : 4096;
    }
}
