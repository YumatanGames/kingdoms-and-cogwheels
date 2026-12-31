package ht.hearthlands.looks.mixin;

import ht.hearthlands.looks.HearthlandsLooks;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Ravager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** NPC Variety paints its own skins for the game's villager body over everybody, which leaves the people of Villagers Reborn without a face. Ravagers keep theirs. */
@Pseudo
@Mixin(targets = "io.github.overlordsiii.npcvariety.Looks", remap = false)
public abstract class NpcVarietyMixin {
    @Inject(method = "isVaried", at = @At("HEAD"), cancellable = true, require = 0)
    private static void hearthlandsLooks$leaveThem(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (HearthlandsLooks.hasReborn() && !(entity instanceof Ravager)) cir.setReturnValue(false);
    }
}
