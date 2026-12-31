package ht.hearthlands.looks.mixin;

import ht.hearthlands.looks.Dresser;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.behavior.VillagerMakeLove;
import net.minecraft.world.entity.npc.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

/** Children take after their parents. */
@Mixin(VillagerMakeLove.class)
public abstract class VillagerMakeLoveMixin {
    @Inject(method = "breed", at = @At("RETURN"))
    private void hearthlandsLooks$parents(ServerLevel level, Villager parent, Villager partner, CallbackInfoReturnable<Optional<Villager>> cir) {
        cir.getReturnValue().ifPresent(child -> Dresser.onBirth(parent, partner, child));
    }
}
