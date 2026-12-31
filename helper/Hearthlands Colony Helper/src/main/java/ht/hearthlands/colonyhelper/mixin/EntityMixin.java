package ht.hearthlands.colonyhelper.mixin;

import ht.hearthlands.colonyhelper.LostItems;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Items that fall into the void count as lost. */
@Mixin(Entity.class)
public abstract class EntityMixin {
    @Inject(method = "onBelowWorld", at = @At("HEAD"))
    private void colonyHelper$lost(CallbackInfo ci) {
        if ((Object) this instanceof ItemEntity item) LostItems.lost(item);
    }
}
