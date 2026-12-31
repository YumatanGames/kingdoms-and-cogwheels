package ht.hearthlands.colonyhelper;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathfindingContext;

/**
 * Normal villagers like to walk on paths, with the same idea MineColonies uses for its citizens: a step beside the path costs more.
 * The search itself stays the game's own, and a way along the paths is only taken when the place can be reached at all.
 */
public final class VillagerPaths {
    /** What MineColonies calls a path. Wooden floors and carpets are in there too, but those are mostly living rooms. */
    private static final TagKey<Block> COLONY_PATHS = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("minecolonies", "pathblocks"));
    private static final TagKey<Block> MORE_PATHS = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("hearthlands_colony_helper", "villager_paths"));

    /** Shorter ways are not worth a second look. */
    public static final int SHORT_WALK = 8;
    private static final int GLANCE = 8;

    /** Implemented by the game's walking search. */
    public interface Taste {
        void colonyHelper$likePaths(float costBeside);
    }

    /** The extra cost of a step beside a path for this one, or 0 if it doesn't care now. */
    public static float costBeside(Mob mob) {
        if (!(mob instanceof Villager villager) || !HelperConfig.PATHS.get()) {
            return 0F;
        }
        var brain = villager.getBrain();
        if (brain.isActive(Activity.PANIC) || brain.isActive(Activity.HIDE) || brain.isActive(Activity.RAID) || brain.isActive(Activity.PRE_RAID)) {
            return 0F; // whoever runs for their life takes the shortest way
        }
        return HelperConfig.PATH_COST.get().floatValue();
    }

    /** Feet at this spot: is the ground (or the slab they stand in) a path? */
    public static boolean onPath(PathfindingContext context, BlockPos.MutableBlockPos spot, int x, int y, int z) {
        return isPath(context.getBlockState(spot.set(x, y - 1, z))) || isPath(context.getBlockState(spot.set(x, y, z)));
    }

    /** Is there a path within a few steps of this way? Looks along lines across it, because roads are long. */
    public static boolean near(BlockGetter level, Path way) {
        BlockPos.MutableBlockPos spot = new BlockPos.MutableBlockPos();
        for (int i = 0; i < way.getNodeCount(); i += 4) {
            Node node = way.getNode(i);
            for (int off = -GLANCE; off <= GLANCE; off++) {
                for (int up = -2; up <= 0; up++) {
                    if (isPath(level.getBlockState(spot.set(node.x + off, node.y + up, node.z))) || isPath(level.getBlockState(spot.set(node.x, node.y + up, node.z + off)))) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public static boolean isPath(BlockState state) {
        if (state.isAir()) {
            return false;
        }
        return state.is(MORE_PATHS) || state.is(COLONY_PATHS) && !state.is(BlockTags.PLANKS) && !state.is(BlockTags.WOODEN_SLABS) && !state.is(BlockTags.WOOL_CARPETS);
    }

    private VillagerPaths() {}
}
