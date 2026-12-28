package dev.accords.storage;

import dev.accords.Accords;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

/** Blocks for Tom's Simple Storage. Only loaded when that mod is there. */
public final class StorageBlocks {

    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Accords.MOD_ID);

    public static final DeferredBlock<StorageChuteBlock> STORAGE_CHUTE = Accords.BLOCKS.register("storage_chute",
            () -> new StorageChuteBlock(BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_YELLOW).strength(2.0F, 6.0F)
                    .sound(SoundType.NETHERITE_BLOCK).requiresCorrectToolForDrops().noOcclusion()));

    public static final DeferredItem<BlockItem> STORAGE_CHUTE_ITEM = Accords.ITEMS.register("storage_chute",
            () -> new BlockItem(STORAGE_CHUTE.get(), new Item.Properties()) {
                @Override
                public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
                    lines.add(Component.translatable("block.accords.storage_chute.desc").withStyle(ChatFormatting.GRAY));
                    lines.add(Component.translatable("block.accords.storage_chute.desc2").withStyle(ChatFormatting.GRAY));
                }
            });

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StorageChuteBlockEntity>> STORAGE_CHUTE_BE =
            BLOCK_ENTITIES.register("storage_chute", () -> BlockEntityType.Builder.of(StorageChuteBlockEntity::new, STORAGE_CHUTE.get()).build(null));

    private StorageBlocks() {
    }

    public static void register(IEventBus modBus) {
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.REDSTONE_BLOCKS) {
                e.accept(STORAGE_CHUTE_ITEM.get());
            }
        });
        modBus.addListener((RegisterCapabilitiesEvent e) -> e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, STORAGE_CHUTE_BE.get(),
                (chute, side) -> side == Direction.DOWN ? null : chute.intake));
    }
}
