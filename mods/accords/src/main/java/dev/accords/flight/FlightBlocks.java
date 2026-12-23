package dev.accords.flight;

import dev.accords.Accords;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

/** The launch console and the flight beacon. Needs Sable, Simulated and Cosmonautics, so it is only loaded when they are there. */
public final class FlightBlocks {

    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Accords.MOD_ID);

    public static final DeferredBlock<LaunchConsoleBlock> LAUNCH_CONSOLE = Accords.BLOCKS.register("launch_console",
            () -> new LaunchConsoleBlock(brass().noOcclusion().lightLevel(s -> s.getValue(LaunchConsoleBlock.POWERED) ? 9 : 5)));
    public static final DeferredBlock<FlightBeaconBlock> FLIGHT_BEACON = Accords.BLOCKS.register("flight_beacon",
            () -> new FlightBeaconBlock(brass().noOcclusion().lightLevel(s -> s.getValue(FlightBeaconBlock.LIT) ? 10 : 0)));

    public static final DeferredItem<BlockItem> LAUNCH_CONSOLE_ITEM = item("launch_console", LAUNCH_CONSOLE);
    public static final DeferredItem<BlockItem> FLIGHT_BEACON_ITEM = item("flight_beacon", FLIGHT_BEACON);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LaunchConsoleBlockEntity>> LAUNCH_CONSOLE_BE =
            BLOCK_ENTITIES.register("launch_console", () -> BlockEntityType.Builder.of(LaunchConsoleBlockEntity::new, LAUNCH_CONSOLE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FlightBeaconBlock.Entity>> FLIGHT_BEACON_BE =
            BLOCK_ENTITIES.register("flight_beacon", () -> BlockEntityType.Builder.of(FlightBeaconBlock.Entity::new, FLIGHT_BEACON.get()).build(null));

    private FlightBlocks() {
    }

    private static BlockBehaviour.Properties brass() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_YELLOW).strength(3.0F, 6.0F).sound(SoundType.NETHERITE_BLOCK)
                .requiresCorrectToolForDrops();
    }

    private static DeferredItem<BlockItem> item(String name, DeferredBlock<? extends Block> block) {
        return Accords.ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()) {
            @Override
            public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
                lines.add(Component.translatable("block.accords." + name + ".desc").withStyle(ChatFormatting.GRAY));
            }
        });
    }

    public static void register(IEventBus modBus) {
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.REDSTONE_BLOCKS) {
                e.accept(LAUNCH_CONSOLE_ITEM.get());
                e.accept(FLIGHT_BEACON_ITEM.get());
            }
        });
        FlightLoader.init();
        if (ModList.get().isLoaded("computercraft")) {
            modBus.addListener(ConsolePeripheral::register);
        }
    }
}
