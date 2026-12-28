package accordserver;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import it.unimi.dsi.fastutil.objects.Reference2BooleanOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.common.extensions.IBlockExtension;

/** Tells whether a fire could burn or light anything at all. In doubt the answer is yes and the game does its own check. */
public final class FireCheck {

    /** Fluids that "Create Crafts and Additions" lets burn. */
    private static final TagKey<Fluid> IGNITES = TagKey.create(Registries.FLUID, ResourceLocation.fromNamespaceAndPath("c", "ignites"));
    /** Only used on the server thread. */
    private static final Reference2BooleanOpenHashMap<Block> BURNABLE = new Reference2BooleanOpenHashMap<>();

    private FireCheck() {}

    /** A fire looks at the blocks up to 2 to each side, 2 below and 5 above it: where it may spread to, and what is beside that. */
    public static boolean canBurnAnything(ServerLevel level, BlockPos fire) {
        int x = fire.getX(), y = fire.getY(), z = fire.getZ();
        // a fire on a ship, or beside one, may cross over
        if (Sable.HELPER.getContaining(level, fire) != null) return true;
        if (Sable.HELPER.getAllIntersecting(level, new BoundingBox3d(x - 3, y - 3, z - 3, x + 4, y + 7, z + 4)).iterator().hasNext()) return true;
        for (int cx = x - 2 >> 4; cx <= x + 2 >> 4; cx++) {
            for (int cz = z - 2 >> 4; cz <= z + 2 >> 4; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) return true;
                int x0 = Math.max(x - 2, cx << 4), x1 = Math.min(x + 2, (cx << 4) + 15);
                int z0 = Math.max(z - 2, cz << 4), z1 = Math.min(z + 2, (cz << 4) + 15);
                for (int by = Math.max(y - 2, level.getMinBuildHeight()); by <= Math.min(y + 5, level.getMaxBuildHeight() - 1); by++) {
                    LevelChunkSection section = chunk.getSection(chunk.getSectionIndex(by));
                    if (section.hasOnlyAir()) continue;
                    for (int bz = z0; bz <= z1; bz++) {
                        for (int bx = x0; bx <= x1; bx++) {
                            if (isBurnable(section.getBlockState(bx & 15, by & 15, bz & 15))) return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    private static boolean isBurnable(BlockState state) {
        return !state.isAir() && (BURNABLE.computeIfAbsent(state.getBlock(), FireCheck::mayBurn)
                || !state.getFluidState().isEmpty() && state.getFluidState().is(IGNITES));
    }

    private static boolean mayBurn(Object key) {
        Block block = (Block) key;
        FireBlock fire = (FireBlock) Blocks.FIRE;
        for (BlockState state : block.getStateDefinition().getPossibleStates()) {
            if (fire.getIgniteOdds(state) > 0 || fire.getBurnOdds(state) > 0) return true;
        }
        // a block with its own rules may depend on anything, so it always counts
        return hasOwn(block, "getFlammability") || hasOwn(block, "getFireSpreadSpeed") || hasOwn(block, "isFlammable");
    }

    private static boolean hasOwn(Block block, String method) {
        try {
            return block.getClass().getMethod(method, BlockState.class, BlockGetter.class, BlockPos.class, Direction.class)
                    .getDeclaringClass() != IBlockExtension.class;
        } catch (ReflectiveOperationException | LinkageError e) {
            return true;
        }
    }
}
