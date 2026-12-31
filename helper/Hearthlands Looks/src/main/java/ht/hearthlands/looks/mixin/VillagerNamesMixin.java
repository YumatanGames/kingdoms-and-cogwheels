package ht.hearthlands.looks.mixin;

import ht.hearthlands.looks.Names;
import io.github.overlordsiii.villagernames.VillagerNames;
import io.github.overlordsiii.villagernames.config.names.NamesConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.concurrent.ThreadLocalRandom;

/** Villager Names only hands out first names that are clearly a man's or a woman's, so the villager can become one. */
@Pseudo
@Mixin(targets = "io.github.overlordsiii.villagernames.util.VillagerUtil", remap = false)
public abstract class VillagerNamesMixin {
    @Inject(method = "pickRandomName", at = @At("HEAD"), cancellable = true, require = 0)
    private static void hearthlandsLooks$sorted(NamesConfig list, CallbackInfoReturnable<String> cir) {
        if (!Names.on() || list != VillagerNames.CONFIG.villagerNamesConfig) return;
        String name = Names.first(ThreadLocalRandom.current().nextBoolean());
        if (name != null) cir.setReturnValue(name);
    }
}
