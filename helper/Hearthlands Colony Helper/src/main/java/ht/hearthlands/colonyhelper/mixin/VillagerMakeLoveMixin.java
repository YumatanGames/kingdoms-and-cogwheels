package ht.hearthlands.colonyhelper.mixin;

import ht.hearthlands.colonyhelper.VillagerRules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.behavior.VillagerMakeLove;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.npc.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(VillagerMakeLove.class)
public abstract class VillagerMakeLoveMixin {
    /** A colonist's empty bed is no reason for villagers to have a child. */
    @Inject(method = "canReach", at = @At("HEAD"), cancellable = true)
    private void colonyHelper$skip(Villager villager, BlockPos pos, Holder<PoiType> type, CallbackInfoReturnable<Boolean> cir) {
        if (villager.level() instanceof ServerLevel level && !VillagerRules.mayClaim(level, villager, pos)) cir.setReturnValue(false);
    }
}
