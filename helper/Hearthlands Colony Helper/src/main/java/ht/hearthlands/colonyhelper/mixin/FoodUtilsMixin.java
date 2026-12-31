package ht.hearthlands.colonyhelper.mixin;

import com.minecolonies.api.util.FoodUtils;
import ht.hearthlands.colonyhelper.FoodRanks;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = FoodUtils.class, remap = false)
public abstract class FoodUtilsMixin {
    @Inject(method = "getFoodTier", at = @At("RETURN"), cancellable = true, require = 0)
    private static void colonyHelper$tier(ItemStack food, CallbackInfoReturnable<Integer> cir) {
        int rank = FoodRanks.rank(food.getItem());
        if (rank > cir.getReturnValueI()) cir.setReturnValue(rank);
    }

    @Inject(method = "getFoodValue(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/food/FoodProperties;D)D", at = @At("RETURN"), cancellable = true, require = 0)
    private static void colonyHelper$filling(ItemStack food, FoodProperties properties, double research, CallbackInfoReturnable<Double> cir) {
        double more = FoodRanks.filling(food);
        if (more > 1D) cir.setReturnValue(cir.getReturnValueD() * more);
    }
}
