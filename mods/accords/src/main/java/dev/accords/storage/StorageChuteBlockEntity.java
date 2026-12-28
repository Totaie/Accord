package dev.accords.storage;

import com.tom.storagemod.block.IInventoryCable;
import com.tom.storagemod.block.entity.IInventoryConnector;
import com.tom.storagemod.inventory.IInventoryAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Everything goes through its own 27 slots first, so nothing gets lost when the storage is full or gone. */
public final class StorageChuteBlockEntity extends BlockEntity {

    /** Stacks out of a container above, each time. */
    private static final int STACKS = 9;
    private static final int EVERY = 4;
    /** Full or without a storage: look again only once a second. */
    private static final int PATIENCE = 20;
    private static final Direction[] OUT = {Direction.DOWN, Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    private final ItemStackHandler buffer = new ItemStackHandler(27) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };

    /** For chutes, belts, funnels and pipes: they can put things in, but not take them out again. */
    final IItemHandler intake = new IItemHandler() {
        @Override
        public int getSlots() {
            return buffer.getSlots();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return buffer.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return buffer.insertItem(slot, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return buffer.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return true;
        }
    };

    private final Map<Direction, StorageRoute> ways = new EnumMap<>(Direction.class);
    private long wait;

    public StorageChuteBlockEntity(BlockPos pos, BlockState state) {
        super(StorageBlocks.STORAGE_CHUTE_BE.get(), pos, state);
    }

    void tick() {
        long now = level.getGameTime();
        if ((now + (worldPosition.hashCode() & 1023)) % EVERY != 0) {
            return;
        }
        collect();
        pull();
        if (now >= wait && !isEmpty()) {
            if (!flush()) {
                wait = now + PATIENCE;
            }
        }
    }

    private boolean isEmpty() {
        for (int i = 0; i < buffer.getSlots(); i++) {
            if (!buffer.getStackInSlot(i).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /** What was thrown in, or lies in the funnel. */
    private void collect() {
        AABB funnel = new AABB(worldPosition).setMinY(worldPosition.getY() + 0.5).setMaxY(worldPosition.getY() + 1.5);
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, funnel, e -> e.isAlive() && !e.getItem().isEmpty())) {
            ItemStack rest = ItemHandlerHelper.insertItemStacked(buffer, item.getItem().copy(), false);
            if (rest.isEmpty()) {
                item.discard();
            } else if (rest.getCount() != item.getItem().getCount()) {
                item.setItem(rest);
            }
        }
    }

    /** Out of a container above, but not out of a block of Tom's Storage: things would go round in a circle. */
    private void pull() {
        BlockPos above = worldPosition.above();
        BlockState state = level.getBlockState(above);
        if (state.isAir() || state.getBlock() instanceof IInventoryCable || state.getBlock() instanceof StorageChuteBlock) {
            return;
        }
        BlockEntity be = level.getBlockEntity(above);
        if (be instanceof IInventoryConnector || be instanceof IInventoryAccess.IInventory) {
            return;
        }
        IItemHandler from = level.getCapability(Capabilities.ItemHandler.BLOCK, above, state, be, Direction.DOWN);
        if (from == null) {
            return;
        }
        int left = STACKS;
        for (int i = 0; i < from.getSlots() && left > 0; i++) {
            ItemStack there = from.extractItem(i, 64, true);
            if (there.isEmpty()) {
                continue;
            }
            int fits = there.getCount() - ItemHandlerHelper.insertItemStacked(buffer, there.copy(), true).getCount();
            if (fits <= 0) {
                continue;
            }
            ItemStack rest = ItemHandlerHelper.insertItemStacked(buffer, from.extractItem(i, fits, false), false);
            if (!rest.isEmpty()) {
                Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 1, worldPosition.getZ() + 0.5, rest);
            }
            left--;
        }
    }

    /** @return whether everything found its place */
    private boolean flush() {
        for (Direction side : OUT) {
            StorageRoute way = ways.computeIfAbsent(side, d -> new StorageRoute(level, worldPosition.relative(d), d.getOpposite()));
            IInventoryAccess storage = way.storage();
            if (storage == null) {
                continue;
            }
            boolean all = true;
            List<ItemStack> kinds = new ArrayList<>();
            List<List<IInventoryAccess>> places = new ArrayList<>();
            for (int i = 0; i < buffer.getSlots(); i++) {
                ItemStack stack = buffer.getStackInSlot(i);
                if (stack.isEmpty()) {
                    continue;
                }
                int kind = 0;
                while (kind < kinds.size() && !ItemStack.isSameItemSameComponents(kinds.get(kind), stack)) {
                    kind++;
                }
                if (kind == kinds.size()) {
                    kinds.add(stack.copyWithCount(1));
                    places.add(StorageRoute.places(storage, stack));
                }
                ItemStack rest = StorageRoute.push(places.get(kind), stack);
                if (rest.getCount() != stack.getCount()) {
                    buffer.setStackInSlot(i, rest);
                }
                all &= rest.isEmpty();
            }
            if (all) {
                return true;
            }
        }
        return false;
    }

    int fill() {
        return ItemHandlerHelper.calcRedstoneFromInventory(buffer);
    }

    void spill() {
        for (int i = 0; i < buffer.getSlots(); i++) {
            Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), buffer.getStackInSlot(i));
            buffer.setStackInSlot(i, ItemStack.EMPTY);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.saveAdditional(tag, lookup);
        tag.put("buffer", buffer.serializeNBT(lookup));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.loadAdditional(tag, lookup);
        buffer.deserializeNBT(lookup, tag.getCompound("buffer"));
    }
}
