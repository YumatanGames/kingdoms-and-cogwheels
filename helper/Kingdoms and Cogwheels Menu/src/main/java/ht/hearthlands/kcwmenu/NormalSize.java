package ht.hearthlands.kcwmenu;

import net.minecraft.client.Minecraft;

/**
 * With the GUI scale on Auto, Minecraft takes the biggest one that still fits, which makes the menus huge. In this pack
 * Auto means a normal size: 3 on a 1080p or 1200p screen, 4 on 1440p, 5 on 4K. A scale the player picked is left alone,
 * and the slider still goes up to Minecraft's own maximum.
 */
public final class NormalSize {
    private NormalSize() {
    }

    public static double of(Minecraft minecraft, double biggest) {
        if (minecraft == null || minecraft.options == null || minecraft.options.guiScale().get() != 0) {
            return biggest;
        }
        int normal = Math.max(2, Math.round(minecraft.getWindow().getHeight() / 400F));
        // Minecraft only uses even scales with its Unicode font.
        if (minecraft.isEnforceUnicode() && normal % 2 != 0) {
            normal++;
        }
        return Math.min(biggest, normal);
    }
}
