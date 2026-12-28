package accordradar.mixin;

import com.simibubi.create.content.contraptions.bearing.BearingContraption;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = BearingContraption.class, remap = false)
public interface FacingAccessor {

    @Accessor("facing")
    void accordradar$setFacing(Direction facing);
}
