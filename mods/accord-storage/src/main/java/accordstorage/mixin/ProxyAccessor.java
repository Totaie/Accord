package accordstorage.mixin;

import com.tom.storagemod.inventory.PlatformItemHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(PlatformItemHandler.class)
public interface ProxyAccessor {

    @Invoker("getP")
    IItemHandler accordstorage$target();
}
