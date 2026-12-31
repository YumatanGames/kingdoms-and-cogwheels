package ht.hearthlands.colonyhelper.mixin;

import ht.hearthlands.colonyhelper.VillagerRules;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Smarter Farmers brings its own harvesting, so it needs the same rule. */
@Pseudo
@Mixin(targets = "net.mehvahdjukaar.smarterfarmers.SFHarvestFarmland", remap = false)
public abstract class SmarterFarmersMixin {
    @Inject(method = "getActionForPos", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void colonyHelper$skip(BlockPos pos, ServerLevel level, CallbackInfoReturnable<Object> cir) {
        if (VillagerRules.colonyField(level, pos)) cir.setReturnValue(null);
    }
}
