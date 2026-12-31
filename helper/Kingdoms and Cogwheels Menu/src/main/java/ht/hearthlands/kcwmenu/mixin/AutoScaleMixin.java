package ht.hearthlands.kcwmenu.mixin;

import ht.hearthlands.kcwmenu.NormalSize;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** See {@link NormalSize}. */
@Mixin(Minecraft.class)
public abstract class AutoScaleMixin {
    @ModifyArg(method = "resizeDisplay", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/Window;setGuiScale(D)V"))
    private double kcw$normalSize(double biggest) {
        return NormalSize.of((Minecraft) (Object) this, biggest);
    }
}
