package ht.hearthlands.colonyhelper.mixin;

import com.google.common.collect.ImmutableList;
import com.minecolonies.api.entity.citizen.citizenhandlers.ICitizenFoodHandler;
import com.minecolonies.core.entity.citizen.citizenhandlers.CitizenFoodHandler;
import ht.hearthlands.colonyhelper.FoodRanks;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Ranked dishes of other mods count as good food for a colonist's happiness. */
@Mixin(value = CitizenFoodHandler.class, remap = false)
public abstract class CitizenFoodHandlerMixin {
    @Shadow
    public abstract ImmutableList<Item> getLastEatenFoods();

    @Inject(method = "getFoodHappinessStats", at = @At("RETURN"), cancellable = true, require = 0)
    private void colonyHelper$countRanked(CallbackInfoReturnable<ICitizenFoodHandler.CitizenFoodStats> cir) {
        int ranked = 0;
        for (Item food : getLastEatenFoods()) if (FoodRanks.rank(food) > 0) ranked++;
        if (ranked > 0) cir.setReturnValue(new ICitizenFoodHandler.CitizenFoodStats(cir.getReturnValue().diversity(), cir.getReturnValue().quality() + ranked));
    }
}
