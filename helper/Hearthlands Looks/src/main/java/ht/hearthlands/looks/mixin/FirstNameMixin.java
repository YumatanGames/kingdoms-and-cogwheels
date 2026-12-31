package ht.hearthlands.looks.mixin;

import ht.hearthlands.looks.Names;
import net.minecraft.util.RandomSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Wherever Villagers Reborn picks a name, it gets one from Villager Names instead. */
@Pseudo
@Mixin(targets = "com.javic.slimpatch.config.VillagerNameConfig", remap = false)
public abstract class FirstNameMixin {
    @Inject(method = "getRandomMaleName", at = @At("HEAD"), cancellable = true, require = 0)
    private static void hearthlandsLooks$man(RandomSource random, CallbackInfoReturnable<String> cir) {
        String name = Names.first(true);
        if (name != null) cir.setReturnValue(name);
    }

    @Inject(method = "getRandomFemaleName", at = @At("HEAD"), cancellable = true, require = 0)
    private static void hearthlandsLooks$woman(RandomSource random, CallbackInfoReturnable<String> cir) {
        String name = Names.first(false);
        if (name != null) cir.setReturnValue(name);
    }
}
