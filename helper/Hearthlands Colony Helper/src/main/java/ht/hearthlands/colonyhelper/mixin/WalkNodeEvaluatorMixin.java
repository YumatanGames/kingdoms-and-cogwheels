package ht.hearthlands.colonyhelper.mixin;

import ht.hearthlands.colonyhelper.VillagerPaths;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.NodeEvaluator;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Makes steps beside a path a little more expensive while a villager is looking for a way. */
@Mixin(WalkNodeEvaluator.class)
public abstract class WalkNodeEvaluatorMixin extends NodeEvaluator implements VillagerPaths.Taste {
    @Unique
    private float colonyHelper$costBeside;
    @Unique
    private final BlockPos.MutableBlockPos colonyHelper$spot = new BlockPos.MutableBlockPos();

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
}
