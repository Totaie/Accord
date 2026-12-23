package accordstorage;

import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Items that did not fit in a network. An entry lives as long as a hopper waits between two items, so a stuck machine
 * looks for room again after 0.4 seconds instead of every tick.
 */
public final class Rejections {

    static final int LIFETIME = 8;
    private static final int MAX = 64;

    private record Entry(ItemStack stack, boolean stacked, int until) {
    }

    private final List<Entry> entries = new ArrayList<>();

    boolean contains(ItemStack stack, boolean stacked) {
        if (this.entries.isEmpty()) {
            return false;
        }
        int now = AccordStorage.tick;
        this.entries.removeIf(e -> e.until - now <= 0);
        for (Entry entry : this.entries) {
            // Trying every slot covers trying equal and empty slots, but not the other way around
            if ((stacked || !entry.stacked) && stack.getCount() >= entry.stack.getCount() && ItemStack.isSameItemSameComponents(entry.stack, stack)) {
                return true;
            }
        }
        return false;
    }

    void add(ItemStack stack, boolean stacked) {
        if (this.entries.size() >= MAX) {
            this.entries.removeFirst();
        }
        this.entries.add(new Entry(stack.copy(), stacked, AccordStorage.tick + LIFETIME));
    }

    /** Something left the network, so there may be room again. */
    public void taken(ItemStack stack, boolean slotIsEmpty) {
        if (slotIsEmpty) {
            this.entries.clear();
        } else if (!this.entries.isEmpty()) {
            this.entries.removeIf(e -> ItemStack.isSameItemSameComponents(e.stack, stack));
        }
    }

    public void clear() {
        this.entries.clear();
    }
}
