package ht.hearthlands.treechopdiag.mixin;

import ht.treechop.api.TreeDetectorBuilder;
import ht.treechop.common.util.BlockNeighbors;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * TreeChop's default log search only looks sideways and upwards from each log
 * (HORIZONTAL_AND_ABOVE). Branches that dip below the log they grow from, like
 * the ones on Oh the Biomes orchard trees, are never found and stay floating.
 * This swaps that search for ADJACENTS_AND_DIAGONALS, which TreeChop already
 * defines and which also looks one block downwards, diagonals included.
 */
@Mixin(value = TreeDetectorBuilder.class, remap = false)
public abstract class TreeDetectorBuilderMixin {
    @Redirect(
            method = "*",
            at = @At(
                    value = "FIELD",
                    target = "Lht/treechop/common/util/BlockNeighbors;HORIZONTAL_AND_ABOVE:Lht/treechop/common/util/BlockNeighbors;"
            )
    )
    private static BlockNeighbors hearthlands$searchDownwardsToo() {
        return BlockNeighbors.ADJACENTS_AND_DIAGONALS;
    }
}
