package dev.accords.storage;

import com.mojang.serialization.MapCodec;
import com.tom.storagemod.block.IInventoryCable;
import com.tom.storagemod.util.BlockFace;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** An open funnel: whatever falls in, by the stack, goes into the Tom's Storage network it touches and is sorted there. */
public final class StorageChuteBlock extends BaseEntityBlock implements IInventoryCable {

    public static final MapCodec<StorageChuteBlock> CODEC = simpleCodec(StorageChuteBlock::new);
    private static final VoxelShape SHAPE = Shapes.or(Block.box(3, 0, 3, 13, 7, 13), Block.box(0, 7, 0, 16, 9, 16),
            Block.box(0, 9, 0, 16, 16, 2), Block.box(0, 9, 14, 16, 16, 16), Block.box(0, 9, 2, 2, 16, 14), Block.box(14, 9, 2, 16, 16, 14));

    public StorageChuteBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    /** Cables connect to it everywhere but at the open top. */
    @Override
    public boolean canConnectFrom(BlockState state, Direction side) {
        return side != Direction.UP;
    }

    /** It is the end of a line: a network doesn't go on through it. */
    @Override
    public List<BlockFace> nextScan(Level level, BlockState state, BlockPos pos) {
        return List.of();
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (!state.is(next.getBlock()) && level.getBlockEntity(pos) instanceof StorageChuteBlockEntity chute) {
            chute.spill();
        }
        super.onRemove(state, level, pos, next, moved);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    /** More than nothing means: the storage is full, or there is none. */
    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof StorageChuteBlockEntity chute ? chute.fill() : 0;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StorageChuteBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, StorageBlocks.STORAGE_CHUTE_BE.get(), (l, p, s, be) -> be.tick());
    }
}
