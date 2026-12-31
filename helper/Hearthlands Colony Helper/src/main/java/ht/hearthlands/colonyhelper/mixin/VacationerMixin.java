package ht.hearthlands.colonyhelper.mixin;

import com.deathfrog.mctradepost.core.colony.buildings.workerbuildings.BuildingResort;
import com.minecolonies.api.crafting.ItemStorage;
import com.minecolonies.api.entity.citizen.Skill;
import ht.hearthlands.colonyhelper.ResortDrinks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.Locale;

/** Lets each guest of the Resort ask for a drink from a longer list. */
@Pseudo
@Mixin(targets = "com.deathfrog.mctradepost.core.entity.ai.workers.minimal.Vacationer", remap = false)
public abstract class VacationerMixin {
    @Shadow
    protected Skill burntSkill;
    @Shadow
    protected BuildingResort resort;
    @Shadow
    List<ItemStorage> storedRemedyItems;

    @Inject(method = "getRemedyItems", at = @At("RETURN"), cancellable = true, require = 0)
    private void colonyHelper$choose(CallbackInfoReturnable<List<ItemStorage>> cir) {
        if (storedRemedyItems != null || burntSkill == null || resort == null) return;
        List<ItemStorage> other = ResortDrinks.choose(cir.getReturnValue(), burntSkill.name().toLowerCase(Locale.ROOT), resort);
        // Kept for the whole stay, so the order doesn't change while the drink is being made.
        storedRemedyItems = other != null ? other : cir.getReturnValue();
        cir.setReturnValue(storedRemedyItems);
    }
}
