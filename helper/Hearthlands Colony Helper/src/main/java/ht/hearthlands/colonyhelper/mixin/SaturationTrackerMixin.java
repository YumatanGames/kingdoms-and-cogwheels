package ht.hearthlands.colonyhelper.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Well-fed animals give more meat, but not more leather. */
@Pseudo
@Mixin(targets = "net.satisfy.farm_and_charm.core.util.SaturationTracker", remap = false)
public abstract class SaturationTrackerMixin {
    @WrapOperation(method = "dropExtraLoot", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean colonyHelper$noLeather(ServerLevel level, Entity entity, Operation<Boolean> original) {
        return !(entity instanceof ItemEntity item && item.getItem().is(Items.LEATHER)) && original.call(level, entity);
    }
}
