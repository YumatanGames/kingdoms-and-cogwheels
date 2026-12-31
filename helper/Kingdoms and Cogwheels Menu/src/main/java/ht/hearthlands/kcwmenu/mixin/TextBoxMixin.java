package ht.hearthlands.kcwmenu.mixin;

import net.minecraft.client.gui.components.FocusableTextWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** The box around "Lighting the lanterns..." and similar messages: dark wood with a honey-coloured frame. */
@Mixin(FocusableTextWidget.class)
abstract class TextBoxMixin {
    @ModifyConstant(method = "renderWidget", constant = @Constant(intValue = 0xFF000000), require = 0)
    private int kcwMenu$inside(int colour) {
        return 0xFF3A2414;
    }

    @ModifyConstant(method = "renderWidget", constant = @Constant(intValue = -6250336), require = 0)
    private int kcwMenu$frame(int colour) {
        return 0xFFB97F48;
    }
}
