package ht.hearthlands.colonyhelper.mixin;

import ht.hearthlands.colonyhelper.LostItems;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Items that burn or explode count as lost too. */
@Mixin(ItemEntity.class)
public abstract class ItemEntityMixin {
    @Inject(method = "hurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/item/ItemEntity;discard()V"))
    private void colonyHelper$lost(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        LostItems.lost((ItemEntity) (Object) this);
    }
}
