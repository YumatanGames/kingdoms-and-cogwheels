package ht.hearthlands.looks.mixin;

import ht.hearthlands.looks.Names;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Villagers Reborn hides the names that Villager Names gives to pillagers and their friends. */
@Pseudo
@Mixin(targets = {"com.javic.slimpatch.entity.HumanPillagerEntity", "com.javic.slimpatch.entity.HumanVindicatorEntity", "com.javic.slimpatch.entity.HumanEvokerEntity"}, remap = false)
public abstract class IllagerNameMixin {
    @Inject(method = "getName", at = @At("HEAD"), cancellable = true, require = 0)
    private void hearthlandsLooks$name(CallbackInfoReturnable<Component> cir) {
        Component name = ((Entity) (Object) this).getCustomName();
        if (name != null && Names.illagers()) cir.setReturnValue(name);
    }

    @Inject(method = {"shouldShowName", "isCustomNameVisible"}, at = @At("HEAD"), cancellable = true, require = 0)
    private void hearthlandsLooks$show(CallbackInfoReturnable<Boolean> cir) {
        if (Names.illagers() && !Names.onlyWhenLookedAt() && ((Entity) (Object) this).hasCustomName()) cir.setReturnValue(true);
    }
}
