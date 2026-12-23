package dev.accords.compat;

import com.kishku7.chunksmith.lod.CsLodChunk;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.Holder;
import net.minecraft.core.IdMap;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;

/**
 * Chunksmith's section rebuild, the same result many times faster.
 *
 * <p>The original looks every one of a section's 4,096 blocks up in a map by its text name and writes it through the
 * locked setter, also for sections that are one single block (air). On a first join to the server that made the
 * whole map's far terrain take over an hour to appear (290,000 chunks at 60-80 a second, 2026-12-22). Here a name is
 * looked up once per palette entry and section, and single-block sections are made in one go.
 */
public final class FastLodSections {

    // Chunksmith's own cache is a plain HashMap, so it can't be shared with several threads.
    private static final Map<String, BlockState> BLOCKS = new ConcurrentHashMap<>();

    private FastLodSections() {
    }

    private static BlockState block(Level level, String name) {
        return BLOCKS.computeIfAbsent(name, key -> {
            try {
                return BlockStateParser.parseForBlock(level.registryAccess().registryOrThrow(Registries.BLOCK).asLookup(), key, false).blockState();
            } catch (CommandSyntaxException e) {
                return Blocks.AIR.defaultBlockState();
            }
        });
    }

    private static Holder<Biome> biome(Registry<Biome> registry, String name) {
        Holder<Biome> found = registry.getHolder(ResourceLocation.parse(name)).orElse(null);
        return found != null ? found : registry.getHolderOrThrow(Biomes.PLAINS);
    }

    public static LevelChunkSection rebuild(Level level, CsLodChunk record, CsLodChunk.Section section) {
        Registry<Biome> registry = level.registryAccess().registryOrThrow(Registries.BIOME);
        List<String> blocks = record.getBlockPalette();
        List<String> biomes = record.getBiomePalette();
        PalettedContainer<BlockState> states = section.getUniformBlock() >= 0
                ? new PalettedContainer<>(Block.BLOCK_STATE_REGISTRY, block(level, blocks.get(section.getUniformBlock())),
                        PalettedContainer.Strategy.SECTION_STATES)
                : fill(Block.BLOCK_STATE_REGISTRY, PalettedContainer.Strategy.SECTION_STATES, 16, section.getBlocks(), new BlockState[blocks.size()],
                        i -> block(level, blocks.get(i)), Blocks.AIR.defaultBlockState());
        @SuppressWarnings("unchecked")
        Holder<Biome>[] seen = new Holder[biomes.size()];
        PalettedContainer<Holder<Biome>> climate = section.getUniformBiome() >= 0
                ? new PalettedContainer<>(registry.asHolderIdMap(), biome(registry, biomes.get(section.getUniformBiome())),
                        PalettedContainer.Strategy.SECTION_BIOMES)
                : fill(registry.asHolderIdMap(), PalettedContainer.Strategy.SECTION_BIOMES, 4, section.getBiomes(), seen,
                        i -> biome(registry, biomes.get(i)), registry.getHolderOrThrow(Biomes.PLAINS));
        return new LevelChunkSection(states, climate);
    }

    private static <T> PalettedContainer<T> fill(IdMap<T> ids, PalettedContainer.Strategy strategy, int size, int[] indices, T[] known,
            java.util.function.IntFunction<T> lookup, T blank) {
        PalettedContainer<T> out = new PalettedContainer<>(ids, blank, strategy);
        int n = 0;
        for (int y = 0; y < size; y++) {
            for (int z = 0; z < size; z++) {
                for (int x = 0; x < size; x++) {
                    int i = indices[n++];
                    T value = known[i];
                    if (value == null) {
                        known[i] = value = lookup.apply(i);
                    }
                    if (value != blank) {
                        out.getAndSetUnchecked(x, y, z, value);
                    }
                }
            }
        }
        return out;
    }
}
