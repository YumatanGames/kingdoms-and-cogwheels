package ht.hearthlands.colonyhelper.mixin;

import ht.hearthlands.colonyhelper.VillagerRules;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.behavior.HarvestFarmland;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Farmer villagers don't harvest or plant on colony fields. */
@Mixin(HarvestFarmland.class)
public abstract class HarvestFarmlandMixin {
    @Inject(method = "validPos", at = @At("HEAD"), cancellable = true)
    private void colonyHelper$skip(BlockPos pos, ServerLevel level, CallbackInfoReturnable<Boolean> cir) {
        if (VillagerRules.colonyField(level, pos)) cir.setReturnValue(false);
    }
}
