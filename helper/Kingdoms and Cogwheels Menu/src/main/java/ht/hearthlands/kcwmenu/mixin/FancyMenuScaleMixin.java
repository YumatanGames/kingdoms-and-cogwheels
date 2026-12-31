package ht.hearthlands.kcwmenu.mixin;

import ht.hearthlands.kcwmenu.NormalSize;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** FancyMenu sets Minecraft's own scale again whenever a screen opens, so it needs the same rule. See {@link NormalSize}. */
@Pseudo
@Mixin(targets = "de.keksuccino.fancymenu.util.rendering.RenderingUtils", remap = false)
public abstract class FancyMenuScaleMixin {
    @ModifyArg(method = "resetGuiScale", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/Window;setGuiScale(D)V"))
    private static double kcw$normalSize(double biggest) {
        return NormalSize.of(Minecraft.getInstance(), biggest);
    }
}
