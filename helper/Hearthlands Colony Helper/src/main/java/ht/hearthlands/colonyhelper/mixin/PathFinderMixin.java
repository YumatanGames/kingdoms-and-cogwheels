package ht.hearthlands.colonyhelper.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import ht.hearthlands.colonyhelper.DryFeet;
import ht.hearthlands.colonyhelper.VillagerPaths;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.pathfinder.NodeEvaluator;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathFinder;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/**
 * Villagers search like everybody else. Only when that finds a way of some length, they look for a nicer one along the paths.
 * So they reach exactly the places they could reach before, and searching for places out of reach costs nothing extra.
 * When they stand at a river without a bridge, they look again and swim after all.
 */
@Mixin(PathFinder.class)
public abstract class PathFinderMixin {
    @Shadow
    @Final
    private NodeEvaluator nodeEvaluator;

    @WrapMethod(method = "findPath(Lnet/minecraft/world/level/PathNavigationRegion;Lnet/minecraft/world/entity/Mob;Ljava/util/Set;FIF)Lnet/minecraft/world/level/pathfinder/Path;")
    private Path colonyHelper$likePaths(PathNavigationRegion region, Mob mob, Set<BlockPos> targets, float range, int accuracy, float depth, Operation<Path> original) {
        Path plain = original.call(region, mob, targets, range, accuracy, depth);
        if (plain == null) {
            return null;
        }
        if (!plain.canReach()) {
            if (!DryFeet.stoppedByWater(region, mob, plain)) {
                return plain;
            }
            Path swim = DryFeet.swimming(mob, () -> original.call(region, mob, targets, range, accuracy, depth));
            return swim != null && (swim.canReach() || swim.getDistToTarget() + 1F < plain.getDistToTarget()) ? swim : plain;
        }
        if (plain.getNodeCount() < VillagerPaths.SHORT_WALK) {
            return plain;
        }
        float cost = VillagerPaths.costBeside(mob);
        if (cost <= 0F || !(nodeEvaluator instanceof VillagerPaths.Taste taste) || !VillagerPaths.near(region, plain)) {
            return plain;
        }
        taste.colonyHelper$likePaths(cost);
        try {
            Path nicer = original.call(region, mob, targets, range, accuracy, depth);
            return nicer != null && nicer.canReach() ? nicer : plain;
        } finally {
            taste.colonyHelper$likePaths(0F);
        }
    }
}
