package accordstorage.mixin;

import accordstorage.AccordStorage;
import accordstorage.FastNetwork;
import accordstorage.Rejections;
import com.tom.storagemod.inventory.IInventoryAccess;
import com.tom.storagemod.inventory.MultiInventoryAccess;
import com.tom.storagemod.inventory.PlatformMultiInventoryAccess;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.Arrays;

/**
 * The original searched the inventory of a slot with a binary search on every call, and mixed up inventories when one had
 * no slots. It also stayed blocked forever after an error in a connected inventory.
 */
@Mixin(value = PlatformMultiInventoryAccess.class, remap = false)
public abstract class NetworkMixin extends MultiInventoryAccess implements FastNetwork {

    @Shadow
    private int invSize;
    @Shadow
    private boolean calling;

    @Unique
    private static final IInventoryAccess[] accordstorage$NONE = new IInventoryAccess[0];
    @Unique
    private IInventoryAccess[] accordstorage$parts = accordstorage$NONE;
    /** First slot of every part, and the total at the end */
    @Unique
    private int[] accordstorage$starts = new int[1];
    @Unique
    private int accordstorage$last;
    /** The inventory that was read last. Only for reading and simulating: it may be gone by the time something is moved */
    @Unique
    private IItemHandler accordstorage$read;
    @Unique
    private int accordstorage$readPart = -1;
    @Unique
    private int accordstorage$readTick;
    @Unique
    private int accordstorage$readSlots;
    @Unique
    private final Rejections accordstorage$rejections = new Rejections();

    @Override
    public Rejections accordstorage$rejections() {
        return this.accordstorage$rejections;
    }

    @Override
    public boolean accordstorage$busy() {
        return this.calling;
    }

    /** @author Accord @reason Slots of inventories without slots shifted the others */
    @Overwrite
    public void refresh() {
        int size = this.connected.size(), used = 0, total = 0;
        IInventoryAccess[] parts = new IInventoryAccess[size];
        int[] starts = new int[size + 1];
        for (int i = 0; i < size; i++) {
            IInventoryAccess part = this.connected.get(i);
            IItemHandler handler = part.getPlatformHandler();
            int slots = handler == null ? 0 : handler.getSlots();
            if (slots > 0) {
                parts[used] = part;
                starts[used++] = total;
                total += slots;
            }
        }
        starts[used] = total;
        this.accordstorage$parts = used == size ? parts : Arrays.copyOf(parts, used);
        this.accordstorage$starts = used == size ? starts : Arrays.copyOf(starts, used + 1);
        this.accordstorage$last = 0;
        this.accordstorage$read = null;
        this.accordstorage$readPart = -1;
        this.accordstorage$rejections.clear();
        this.invSize = total;
    }

    /** @author Accord @reason Also forget the parts */
    @Overwrite
    public void clear() {
        super.clear();
        this.invSize = 0;
        this.accordstorage$parts = accordstorage$NONE;
        this.accordstorage$starts = new int[1];
        this.accordstorage$last = 0;
        this.accordstorage$read = null;
        this.accordstorage$readPart = -1;
        this.accordstorage$rejections.clear();
    }

    /** Callers nearly always go through the slots in order, so the last part or the next one is right. */
    @Unique
    private int accordstorage$find(int slot) {
        int[] starts = this.accordstorage$starts;
        int part = this.accordstorage$last;
        if (slot >= starts[part]) {
            if (slot < starts[part + 1]) {
                return part;
            }
            if (part + 2 < starts.length && slot < starts[part + 2]) {
                return this.accordstorage$last = part + 1;
            }
        }
        int index = Arrays.binarySearch(starts, slot);
        return this.accordstorage$last = index >= 0 ? index : -index - 2;
    }

    @Unique
    private boolean accordstorage$closed(int slot) {
        return this.calling || slot < 0 || slot >= this.invSize;
    }

    /** @return The inventory, or null if it has become smaller or is gone since the last refresh */
    @Unique
    private IItemHandler accordstorage$handler(int part, int slot) {
        IItemHandler handler = this.accordstorage$parts[part].getPlatformHandler();
        return handler != null && slot < handler.getSlots() ? handler : null;
    }

    @Unique
    private IItemHandler accordstorage$reader(int part, int slot) {
        int now = AccordStorage.tick;
        if (part != this.accordstorage$readPart || now != this.accordstorage$readTick) {
            this.accordstorage$read = this.accordstorage$parts[part].getPlatformHandler();
            this.accordstorage$readSlots = this.accordstorage$read == null ? 0 : this.accordstorage$read.getSlots();
            this.accordstorage$readPart = part;
            this.accordstorage$readTick = now;
        }
        return slot < this.accordstorage$readSlots ? this.accordstorage$read : null;
    }

    /** @author Accord @reason Faster */
    @Overwrite
    public ItemStack getStackInSlot(int slot) {
        if (this.accordstorage$closed(slot)) {
            return ItemStack.EMPTY;
        }
        this.calling = true;
        try {
            int part = this.accordstorage$find(slot), inner = slot - this.accordstorage$starts[part];
            IItemHandler handler = this.accordstorage$reader(part, inner);
            return handler == null ? ItemStack.EMPTY : handler.getStackInSlot(inner);
        } finally {
            this.calling = false;
        }
    }

    /** @author Accord @reason Faster */
    @Overwrite
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (this.accordstorage$closed(slot)) {
            return stack;
        }
        this.calling = true;
        try {
            int part = this.accordstorage$find(slot), inner = slot - this.accordstorage$starts[part];
            IItemHandler handler = simulate ? this.accordstorage$reader(part, inner) : this.accordstorage$handler(part, inner);
            return handler == null ? stack : handler.insertItem(inner, stack, simulate);
        } finally {
            this.calling = false;
        }
    }

    /** @author Accord @reason Faster */
    @Overwrite
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (this.accordstorage$closed(slot)) {
            return ItemStack.EMPTY;
        }
        this.calling = true;
        try {
            int part = this.accordstorage$find(slot), inner = slot - this.accordstorage$starts[part];
            IItemHandler handler = simulate ? this.accordstorage$reader(part, inner) : this.accordstorage$handler(part, inner);
            if (handler == null) {
                return ItemStack.EMPTY;
            }
            ItemStack taken = handler.extractItem(inner, amount, simulate);
            if (!simulate && !taken.isEmpty()) {
                this.accordstorage$rejections.taken(taken, handler.getStackInSlot(inner).isEmpty());
            }
            return taken;
        } finally {
            this.calling = false;
        }
    }

    /** @author Accord @reason Faster */
    @Overwrite
    public int getSlotLimit(int slot) {
        if (this.accordstorage$closed(slot)) {
            return 0;
        }
        this.calling = true;
        try {
            int part = this.accordstorage$find(slot), inner = slot - this.accordstorage$starts[part];
            IItemHandler handler = this.accordstorage$reader(part, inner);
            return handler == null ? 0 : handler.getSlotLimit(inner);
        } finally {
            this.calling = false;
        }
    }

    /** @author Accord @reason Faster */
    @Overwrite
    public boolean isItemValid(int slot, ItemStack stack) {
        if (this.accordstorage$closed(slot)) {
            return false;
        }
        this.calling = true;
        try {
            int part = this.accordstorage$find(slot), inner = slot - this.accordstorage$starts[part];
            IItemHandler handler = this.accordstorage$reader(part, inner);
            return handler != null && handler.isItemValid(inner, stack);
        } finally {
            this.calling = false;
        }
    }
}
