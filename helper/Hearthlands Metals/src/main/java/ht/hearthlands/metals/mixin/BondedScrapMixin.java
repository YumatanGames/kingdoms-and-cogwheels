package ht.hearthlands.metals.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Turns off every source of Bonded's own scrap: chests, enemies, broken gear and upgrades. */
@Pseudo
@Mixin(targets = "com.iamkaf.bonded.loot.ScrapDrops", remap = false)
public abstract class BondedScrapMixin {
    @Inject(method = {"init", "dropFromArmoredEnemy", "dropFromBrokenGear", "dropFromUpgrade"}, at = @At("HEAD"), cancellable = true, remap = false)
    private static void hearthlandsMetals$noOldScrap(CallbackInfo ci) {
        ci.cancel();
    }
}