package ht.hearthlands.metals.mixin;

import ht.hearthlands.metals.ScrapDrops;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Consumer;

/** The one place where every tool and armor piece breaks, for players and colonists alike. */
@Mixin(ItemStack.class)
public abstract class ItemStackMixin {
    @Inject(method = "hurtAndBreak(ILnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Consumer;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;shrink(I)V"))
    private void hearthlandsMetals$leaveScrap(int damage, ServerLevel level, LivingEntity owner, Consumer<Item> onBreak, CallbackInfo ci) {
        ScrapDrops.onBreak((ItemStack) (Object) this, level, owner);
    }
}