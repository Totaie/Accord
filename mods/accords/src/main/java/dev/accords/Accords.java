package dev.accords;

import com.mojang.logging.LogUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

import java.util.List;

@Mod(Accords.MOD_ID)
public final class Accords {

    public static final String MOD_ID = "accords";
    public static final Logger LOG = LogUtils.getLogger();

    /** Missiles and flight beacons need the physics ships and the rocket parts. */
    public static final boolean FLIGHT = java.util.stream.Stream.of("sable", "simulated", "rocketnautics")
            .allMatch(id -> net.neoforged.fml.ModList.get().isLoaded(id));

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);

    public static final DeferredBlock<SiegeStandardBlock> SIEGE_STANDARD = BLOCKS.register("siege_standard",
            () -> new SiegeStandardBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_RED)
                    .strength(1.5F, 6.0F)
                    .sound(SoundType.WOOD)
                    .noOcclusion()
                    .pushReaction(PushReaction.BLOCK)));
    public static final DeferredItem<BlockItem> SIEGE_STANDARD_ITEM = ITEMS.register("siege_standard",
            () -> new BlockItem(SIEGE_STANDARD.get(), new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)) {
                @Override
                public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
                    lines.add(Component.translatable("item.accords.siege_standard.desc").withStyle(ChatFormatting.GRAY));
                }
            });

    public Accords(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, AccordsConfig.SPEC);
        Patience.init();
        if (FLIGHT) {
            dev.accords.flight.FlightBlocks.register(modBus);
        }
        if (net.neoforged.fml.ModList.get().isLoaded("toms_storage")) {
            dev.accords.storage.StorageBlocks.register(modBus);
        }
        dev.accords.voice.VoiceVibrations.register(modBus);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(Accords::creativeTabs);
        modBus.addListener(Net::register);
        NeoForge.EVENT_BUS.register(AccordsEvents.class);
        NeoForge.EVENT_BUS.register(OpacHooks.class);
        if (net.neoforged.fml.ModList.get().isLoaded("naturalist")) {
            dev.accords.compat.NaturalistPartsFix.start();
        }
        dev.accords.compat.StuckProjectiles.init();
        if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
            modBus.addListener(dev.accords.compat.OdysseyQuestsFix::onClientSetup);
            dev.accords.client.FrameLog.init();
            dev.accords.client.DevRejoin.init();
            dev.accords.client.BrassClient.init(modBus);
        }
    }

    private static void creativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            event.accept(SIEGE_STANDARD_ITEM.get());
        }
    }

    public static void broadcast(MinecraftServer server, Component message) {
        server.getPlayerList().broadcastSystemMessage(message, false);
    }
}
