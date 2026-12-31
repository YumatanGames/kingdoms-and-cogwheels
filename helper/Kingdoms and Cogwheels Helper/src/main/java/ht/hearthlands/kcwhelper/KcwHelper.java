package ht.hearthlands.kcwhelper;

import com.mojang.logging.LogUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.slf4j.Logger;

import java.nio.file.Files;

/**
 * Holds the small mods that YANDO's Kingdoms & Cogwheels is made with (inside META-INF/jarjar) and a few
 * things of its own: {@link Repaint}, {@link Towers}, {@link Healers} and {@link FirstStart}. Only made for that modpack.
 */
@Mod(KcwHelper.ID)
public final class KcwHelper {
    public static final String ID = "kcw_helper";
    public static final Logger LOG = LogUtils.getLogger();
    /** This file comes with the modpack. Without it, players are told that they are on their own. */
    private static final String PACK_FILE = "kingdoms_and_cogwheels.txt";
    private static final String WARNING = "Kingdoms & Cogwheels Helper is only made for the modpack YANDO's Kingdoms & Cogwheels. It can break any other game, and there is no support for using it anywhere else.";

    public KcwHelper() {
        NeoForge.EVENT_BUS.addListener(Healers::onLevelTick);
        if (Files.exists(FMLPaths.CONFIGDIR.get().resolve(PACK_FILE))) return;
        LOG.warn(WARNING);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) ->
                event.getEntity().sendSystemMessage(Component.literal(WARNING).withStyle(ChatFormatting.GOLD)));
    }
}
