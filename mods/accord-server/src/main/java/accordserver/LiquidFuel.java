package accordserver;

import dev.simulated_team.simulated.content.blocks.portable_engine.PortableEngineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * Portable Engines burn liquids: out of a tank that touches them, or through a pipe. A liquid burns as long as a bucket of
 * it does in a furnace (data map neoforge:furnace_fuels). Lava stays out of it, so nobody's lava tank runs empty by surprise.
 */
public final class LiquidFuel {

    /** One draught out of a tank, and the most that a pipe fills in ahead (mB). Small: a ship that is told to rest stops soon. */
    private static final int SIP = 25, AHEAD = 50;

    private LiquidFuel() {}

    static void capabilities(RegisterCapabilitiesEvent event) {
        BlockEntityType<?> type = BuiltInRegistries.BLOCK_ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("simulated", "portable_engine"));
        if (type == null) return;
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, type, (be, side) -> be instanceof PortableEngineBlockEntity engine ? new Inlet(engine) : null);
    }

    /** Ticks that 1000 mB of it burn, 0 = it doesn't. */
    private static int ticks(FluidStack fluid) {
        if (fluid.isEmpty() || fluid.is(FluidTags.LAVA)) return 0;
        ItemStack bucket = new ItemStack(fluid.getFluid().getBucket());
        return bucket.isEmpty() || bucket.is(Items.BUCKET) ? 0 : Math.max(0, bucket.getBurnTime(null));
    }

    /** Before every tick of an engine: when the fire is about to go out and there is nothing solid to burn. */
    public static void sip(PortableEngineBlockEntity engine) {
        Level level = ((BlockEntity) engine).getLevel();
        if (level == null || level.isClientSide || engine.getCurrentBurnTime() > 1 || engine.getTotalBurnTime() > 1 || Ships.resting(engine)) return;
        for (Direction side : Direction.values()) {
            BlockPos pos = engine.getBlockPos().relative(side);
            if (!level.isLoaded(pos) || level.getBlockEntity(pos) instanceof PortableEngineBlockEntity) continue;
            IFluidHandler tank = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, side.getOpposite());
            if (tank == null) continue;
            for (int i = 0; i < tank.getTanks(); i++) {
                FluidStack fluid = tank.getFluidInTank(i);
                int ticks = ticks(fluid);
                if (ticks == 0) continue;
                FluidStack drawn = tank.drain(fluid.copyWithAmount(SIP), IFluidHandler.FluidAction.EXECUTE);
                if (drawn.isEmpty()) continue;
                burn(engine, drawn.getAmount(), ticks);
                return;
            }
        }
    }

    private static void burn(PortableEngineBlockEntity engine, int amount, int ticks) {
        engine.setSuperHeated(false);
        engine.setCurrentBurnTime(Math.max(0, engine.getCurrentBurnTime()) + Math.max(1, (int) ((long) amount * ticks / 1000)));
        engine.setChanged();
    }

    /** The end of a pipe: what goes in burns at once, there is nothing to take out again. */
    private record Inlet(PortableEngineBlockEntity engine) implements IFluidHandler {
        @Override public int getTanks() { return 1; }
        @Override public FluidStack getFluidInTank(int tank) { return FluidStack.EMPTY; }
        @Override public int getTankCapacity(int tank) { return AHEAD; }
        @Override public boolean isFluidValid(int tank, FluidStack fluid) { return ticks(fluid) > 0; }
        @Override public FluidStack drain(FluidStack fluid, FluidAction action) { return FluidStack.EMPTY; }
        @Override public FluidStack drain(int amount, FluidAction action) { return FluidStack.EMPTY; }

        @Override
        public int fill(FluidStack fluid, FluidAction action) {
            int ticks = ticks(fluid);
            if (ticks == 0 || engine.isRemoved() || Ships.resting(engine)) return 0;
            int room = AHEAD - (int) Math.ceil(Math.max(0, engine.getCurrentBurnTime()) * 1000.0 / ticks);
            int amount = Math.min(room, fluid.getAmount());
            if (amount <= 0) return 0;
            if (action.execute()) burn(engine, amount, ticks);
            return amount;
        }
    }
}
