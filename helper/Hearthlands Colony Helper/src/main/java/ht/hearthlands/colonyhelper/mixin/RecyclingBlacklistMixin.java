package ht.hearthlands.colonyhelper.mixin;

import ht.hearthlands.colonyhelper.Smeltables;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Adds everything that can be smelted to Trade Post's own never-recycle list. */
@Pseudo
@Mixin(targets = "com.deathfrog.mctradepost.core.recycling.blacklist.RecyclingBlacklistManager", remap = false)
public abstract class RecyclingBlacklistMixin {
    @Inject(method = "isBlacklisted", at = @At("RETURN"), cancellable = true, remap = false)
    private static void colonyHelper$smeltables(ItemStack stack, Level level, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() && Smeltables.keepFromRecycler(stack, level)) cir.setReturnValue(true);
    }
}