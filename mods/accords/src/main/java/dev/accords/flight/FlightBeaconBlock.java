package dev.accords.flight;

import com.mojang.serialization.MapCodec;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** Built onto a ship, it keeps the ship flying where no player is. Lit while it does. */
public final class FlightBeaconBlock extends BaseEntityBlock {

    public static final MapCodec<FlightBeaconBlock> CODEC = simpleCodec(FlightBeaconBlock::new);
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 14, 13);

    public FlightBeaconBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LIT, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel) {
            boolean ship = Sable.HELPER.getContaining(level, pos) instanceof ServerSubLevel;
            String key = !ship ? "no_ship" : state.getValue(LIT) ? "on" : "off";
            player.displayClientMessage(Component.translatable("block.accords.flight_beacon." + key).withStyle(ChatFormatting.GOLD), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new Entity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, FlightBlocks.FLIGHT_BEACON_BE.get(), (l, p, s, be) -> be.tick(l, p, s));
    }

    public static final class Entity extends BlockEntity {

        private int ticks;

        public Entity(BlockPos pos, BlockState state) {
            super(FlightBlocks.FLIGHT_BEACON_BE.get(), pos, state);
        }

        void tick(Level level, BlockPos pos, BlockState state) {
            if (this.ticks++ % 20 != 0) {
                return;
            }
            boolean on = Sable.HELPER.getContaining(level, pos) instanceof ServerSubLevel ship && FlightLoader.beacon(ship);
            if (on != state.getValue(LIT)) {
                level.setBlock(pos, state.setValue(LIT, on), Block.UPDATE_CLIENTS);
            }
        }
    }
}
