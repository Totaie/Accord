package accordstorage;

import accordstorage.mixin.ProxyAccessor;
import com.tom.storagemod.inventory.PlatformItemHandler;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.function.UnaryOperator;

/** A storage network that remembers which items did not fit a moment ago. */
public interface FastNetwork {

    Rejections accordstorage$rejections();

    /** @return Whether the network is in the middle of a call. Its answers are not the real ones then */
    boolean accordstorage$busy();

    static @Nullable FastNetwork of(@Nullable IItemHandler handler) {
        for (int depth = 0; depth < 4 && handler instanceof PlatformItemHandler; depth++) {
            handler = ((ProxyAccessor) handler).accordstorage$target();
        }
        return handler instanceof FastNetwork network ? network : null;
    }

    /**
     * @param stacked Whether the caller only tries equal or empty slots
     * @param insert  The original search through all slots
     */
    static ItemStack insert(@Nullable IItemHandler handler, ItemStack stack, boolean stacked, UnaryOperator<ItemStack> insert) {
        FastNetwork network = stack.isEmpty() ? null : of(handler);
        if (network == null || network.accordstorage$busy()) {
            return insert.apply(stack);
        }
        Rejections rejections = network.accordstorage$rejections();
        if (rejections.contains(stack, stacked)) {
            return stack;
        }
        int count = stack.getCount();
        ItemStack rest = insert.apply(stack);
        if (rest.getCount() == count) {
            rejections.add(rest, stacked);
        }
        return rest;
    }
}
