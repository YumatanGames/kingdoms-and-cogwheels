package ht.hearthlands.colonyhelper.mixin;

import ht.hearthlands.colonyhelper.PenFences;
import ht.hearthlands.colonyhelper.VillagerPaths;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.NodeEvaluator;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Makes steps beside a path a little more expensive while a villager is looking for a way, and keeps penned animals from planning to climb. */
@Mixin(WalkNodeEvaluator.class)
public abstract class WalkNodeEvaluatorMixin extends NodeEvaluator implements VillagerPaths.Taste {
    @Unique
    private float colonyHelper$costBeside;
    @Unique
    private final BlockPos.MutableBlockPos colonyHelper$spot = new BlockPos.MutableBlockPos();

    @Shadow
    protected abstract double getFloorLevel(BlockPos pos);

    @Override
    public void colonyHelper$likePaths(float costBeside) {
        colonyHelper$costBeside = costBeside;
    }

    @Inject(method = "getNeighbors", at = @At("RETURN"))
    private void colonyHelper$weigh(Node[] found, Node from, CallbackInfoReturnable<Integer> cir) {
        float cost = colonyHelper$costBeside;
        if (cost <= 0F) return;
        for (int i = cir.getReturnValueI() - 1; i >= 0; i--) {
            Node node = found[i];
            if (node.costMalus >= 0F && node.costMalus < cost && !VillagerPaths.onPath(this.currentContext, colonyHelper$spot, node.x, node.y, node.z)) node.costMalus = cost;
        }
    }

    /** Big animals stand on more than one block; the highest one carries them. */
    @Unique
    private double colonyHelper$floorUnder(Node node) {
        double highest = Double.NEGATIVE_INFINITY;
        for (int x = 0; x < Math.max(1, this.entityWidth); x++) for (int z = 0; z < Math.max(1, this.entityDepth); z++) {
            highest = Math.max(highest, this.getFloorLevel(colonyHelper$spot.set(node.x + x, node.y, node.z + z)));
        }
        return highest;
    }

    @Inject(method = "getNeighbors", at = @At("RETURN"), cancellable = true)
    private void colonyHelper$stayInPen(Node[] found, Node from, CallbackInfoReturnable<Integer> cir) {
        if (!(this.mob instanceof Animal animal)) return;
        int all = cir.getReturnValueI(), kept = 0;
        boolean asked = false, held = false;
        double floor = 0D;
        for (int i = 0; i < all; i++) {
            Node node = found[i];
            if (node.y > from.y) {
                if (!asked) {
                    asked = true;
                    held = PenFences.holds(animal, new BlockPos(from.x, from.y, from.z));
                    if (held) floor = colonyHelper$floorUnder(from);
                }
                if (held && colonyHelper$floorUnder(node) - floor > PenFences.STEP) continue;
            }
            found[kept++] = node;
        }
        if (kept < all) cir.setReturnValue(kept);
    }
}
