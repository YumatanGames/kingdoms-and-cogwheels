package ht.hearthlands.rugs;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RotationSegment;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Invisible and without any body, under the ends of the chains that carry a flying rug. Mods that swing chains leave a chain
 * alone when there is a block below it, and the wings of a dragon are no block. Placed and removed together with the rug;
 * anything can be built in its place.
 */
public class RugHookBlock extends Block {
    /** Where chains end on a flying rug, in blocks from its middle: x to the side, z backwards. See the designs in rugs.txt. */
    private static final List<int[]> DRAGON = List.of(new int[]{6, 0}, new int[]{-6, 0}, new int[]{0, -6}, new int[]{0, 9});
    private static final List<int[]> PHANTOM = List.of(new int[]{1, 0}, new int[]{-1, 0});

    public RugHookBlock(Properties properties) {
        super(properties);
    }

    /** The spots beside the rug itself, on the same level, for its size and direction. */
    public static List<BlockPos> spots(BlockPos rug, BlockState state, CompoundTag animal) {
        float turn = (180 - RotationSegment.convertToDegrees(state.getValue(RugBlock.ROTATION))) * Mth.DEG_TO_RAD;
        float size = RugSizeRecipe.size(animal);
        List<int[]> chains = switch (animal.getString("id")) {
            case "minecraft:ender_dragon" -> DRAGON;
            case "minecraft:phantom" -> PHANTOM;
            default -> List.of();
        };
        return chains.stream().map(chain -> {
            float x = chain[0] * size;
            float z = chain[1] * size;
            return rug.offset(Math.round(x * Mth.cos(turn) + z * Mth.sin(turn)), 0, Math.round(-x * Mth.sin(turn) + z * Mth.cos(turn)));
        }).toList();
    }

    static void place(Level level, BlockPos rug, BlockState state, CompoundTag animal) {
        for (BlockPos spot : spots(rug, state, animal)) {
            if (level.isLoaded(spot) && level.getBlockState(spot).isAir()) {
                level.setBlock(spot, HearthlandsRugs.RUG_HOOK.get().defaultBlockState(), UPDATE_ALL);
            }
        }
    }

    static void remove(Level level, BlockPos rug, BlockState state, CompoundTag animal) {
        for (BlockPos spot : spots(rug, state, animal)) {
            if (level.isLoaded(spot) && level.getBlockState(spot).getBlock() instanceof RugHookBlock) {
                level.setBlock(spot, Blocks.AIR.defaultBlockState(), UPDATE_ALL);
            }
        }
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return true;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }
}
