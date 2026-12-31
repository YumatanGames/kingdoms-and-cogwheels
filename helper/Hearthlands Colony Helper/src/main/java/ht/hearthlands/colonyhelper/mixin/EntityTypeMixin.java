package ht.hearthlands.colonyhelper.mixin;

import ht.hearthlands.colonyhelper.RebornFallback;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

/** Every saved creature is looked up here, also riders and creatures kept in items. */
@Mixin(EntityType.class)
public abstract class EntityTypeMixin {
    @Inject(method = "by", at = @At("HEAD"), cancellable = true)
    private static void colonyHelper$turnBack(CompoundTag saved, CallbackInfoReturnable<Optional<EntityType<?>>> cir) {
        EntityType<?> type = RebornFallback.typeFor(saved);
        if (type != null) cir.setReturnValue(Optional.of(type));
    }
}
