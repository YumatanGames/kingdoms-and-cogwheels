package ht.hearthlands.kcwmenu.mixin;

import net.minecraft.client.gui.components.AbstractSelectionList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** The chosen line of a list gets dark wood and a golden frame instead of black and grey. */
@Mixin(AbstractSelectionList.class)
abstract class SelectionListMixin {
    @ModifyVariable(method = "renderSelection", at = @At("HEAD"), argsOnly = true, ordinal = 3, require = 0)
    private int kcwMenu$frame(int colour) {
        return colour == -1 ? 0xFFFFD27A : colour == 0xFF808080 ? 0xFFB97F48 : colour;
    }

    @ModifyVariable(method = "renderSelection", at = @At("HEAD"), argsOnly = true, ordinal = 4, require = 0)
    private int kcwMenu$inside(int colour) {
        return colour == 0xFF000000 ? 0xFF3A2414 : colour;
    }
}
