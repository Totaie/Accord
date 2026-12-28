package dev.accords.storage;

import com.tom.storagemod.block.IInventoryCable;
import com.tom.storagemod.block.entity.IInventoryConnector;
import com.tom.storagemod.inventory.BlockFilter;
import com.tom.storagemod.inventory.IInventoryAccess;
import com.tom.storagemod.inventory.MultiInventoryAccess;
import com.tom.storagemod.inventory.NetworkInventory;
import com.tom.storagemod.inventory.PlatformFilteredInventoryAccess;
import com.tom.storagemod.inventory.StoredItemStack;
import com.tom.storagemod.item.IItemFilter;
import com.tom.storagemod.util.Priority;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * The way from one side of a block into the storage network of Tom's Storage behind it. As an item handler it is what
 * Create's chutes see below them: one slot that takes a stack and puts it where it belongs.
 */
public final class StorageRoute implements IItemHandler {

    /** The storage took nothing: ask again after this many ticks. */
    private static final int PATIENCE = 10;

    private final Level level;
    private final BlockPos pos;
    private final Direction face;
    private final NetworkInventory cables = new NetworkInventory();
    private ItemStack refused = ItemStack.EMPTY;
    private long until;

    /** @param pos the block of the network, @param face the side of it where things come in */
    StorageRoute(Level level, BlockPos pos, Direction face) {
        this.level = level;
        this.pos = pos.immutable();
        this.face = face;
    }

    /** For the chutes of Create. @return null when there is no storage network that begins at pos */
    public static IItemHandler below(Level level, BlockPos pos, Object known) {
        if (!level.isLoaded(pos)) {
            return null;
        }
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || state.getBlock() instanceof StorageChuteBlock) {
            return null;
        }
        BlockEntity be = state.hasBlockEntity() ? level.getBlockEntity(pos) : null;
        if (be instanceof IInventoryConnector || be instanceof IInventoryAccess.IInventory
                || state.getBlock() instanceof IInventoryCable cable && cable.canConnectFrom(state, Direction.UP)) {
            return known instanceof StorageRoute route && route.level == level && route.pos.equals(pos) ? route
                    : new StorageRoute(level, pos, Direction.UP);
        }
        return null;
    }

    /** The storage behind that side, up to date; it knows the containers, their filters and priorities. */
    IInventoryAccess storage() {
        if (!level.isLoaded(pos)) {
            return null;
        }
        IInventoryAccess storage = null;
        BlockEntity be = level.getBlockEntity(pos);
        BlockState state = level.getBlockState(pos);
        if (be instanceof IInventoryConnector connector) {
            storage = connector.hasConnectedInventories() ? connector.getMergedHandler() : null;
        } else if (be instanceof IInventoryAccess.IInventory link) {
            storage = link.getInventoryAccess();
        } else if (state.getBlock() instanceof IInventoryCable cable && !(state.getBlock() instanceof StorageChuteBlock)
                && cable.canConnectFrom(state, face)) {
            storage = cables.getAccess(level, pos);
        }
        if (storage != null) {
            // It only knows its slots once it has been asked to look (its own hopper does the same).
            storage.tracker().getChangeTracker(level);
        }
        return storage;
    }

    /**
     * Where a stack belongs. The priorities set with the Inventory Configurator come first; among equals, a container
     * with a filter for it, then one that already holds some of it, then any other.
     */
    static List<IInventoryAccess> places(IInventoryAccess storage, ItemStack stack) {
        IInventoryAccess root = storage.getRootHandler(Collections.newSetFromMap(new IdentityHashMap<>()));
        if (!(root instanceof MultiInventoryAccess network)) {
            return List.of(storage);
        }
        StoredItemStack wanted = new StoredItemStack(stack.copyWithCount(1));
        Map<IInventoryAccess, Integer> rank = new IdentityHashMap<>();
        List<IInventoryAccess> places = new ArrayList<>(network.getConnected());
        for (IInventoryAccess place : places) {
            int first = 2;
            if (place instanceof PlatformFilteredInventoryAccess filtered && filtered.getFilter() instanceof BlockFilter filter
                    && filter.filter.getItem(0).getItem() instanceof IItemFilter) {
                first = 0; // takes nothing but what the filter lets in
            } else if (place.tracker().countItems(wanted) > 0) {
                first = 1;
            }
            rank.put(place, first - 3 * Priority.IPriority.GETTER.apply(place).ordinal());
        }
        places.sort(Comparator.comparingInt(rank::get));
        return places;
    }

    /** @return what found no place */
    static ItemStack push(List<IInventoryAccess> places, ItemStack stack) {
        ItemStack rest = stack.copy();
        for (IInventoryAccess place : places) {
            rest = place.pushStack(rest);
            if (rest.isEmpty()) {
                break;
            }
        }
        return rest;
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (stack.isEmpty() || level.isClientSide) {
            return stack;
        }
        long now = level.getGameTime();
        if (now < until && ItemStack.isSameItemSameComponents(refused, stack)) {
            return stack;
        }
        IInventoryAccess storage = storage();
        ItemStack rest = stack.copy();
        if (storage != null) {
            List<IInventoryAccess> places = places(storage, stack);
            if (!simulate) {
                rest = push(places, stack);
            } else {
                for (IInventoryAccess place : places) {
                    IItemHandler handler = place.getPlatformHandler();
                    rest = ItemHandlerHelper.insertItemStacked(handler, rest, true);
                    if (rest.isEmpty()) {
                        break;
                    }
                }
            }
        }
        if (rest.getCount() == stack.getCount()) {
            refused = stack.copyWithCount(1);
            until = now + PATIENCE;
        }
        return rest;
    }

    @Override
    public int getSlots() {
        return 1;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        return ItemStack.EMPTY;
    }

    @Override
    public int getSlotLimit(int slot) {
        return 64;
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return true;
    }
}
