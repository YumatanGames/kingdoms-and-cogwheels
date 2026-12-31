package ht.hearthlands.colonyhelper.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.interactionhandling.IInteractionResponseHandler;
import com.minecolonies.api.crafting.ItemStorage;
import com.minecolonies.core.colony.buildings.modules.RestaurantMenuModule;
import com.minecolonies.core.entity.ai.workers.service.EntityAIWorkCook;
import ht.hearthlands.colonyhelper.FoodRanks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The cook doesn't call a menu poor when it has ranked dishes of other mods. */
@Mixin(value = EntityAIWorkCook.class, remap = false)
public abstract class EntityAIWorkCookMixin {
    @WrapWithCondition(method = "checkForImportantJobs", require = 0, at = @At(value = "INVOKE",
            target = "Lcom/minecolonies/api/colony/ICitizenData;triggerInteraction(Lcom/minecolonies/api/colony/interactionhandling/IInteractionResponseHandler;)V"))
    private boolean colonyHelper$goodMenu(ICitizenData cook, IInteractionResponseHandler interaction, @Local RestaurantMenuModule module) {
        for (ItemStorage dish : module.getMenu()) if (FoodRanks.rank(dish.getItem()) > 0) return false;
        return true;
    }
}
