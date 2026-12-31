package ht.hearthlands.looks;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import org.slf4j.Logger;

/**
 * Part of Kingdoms & Cogwheels: the people of Villagers Reborn are put together from
 * parts (face, eyes, hair, beard, clothes and their colours), fit the climate they come from, and
 * pass their looks on to their children. The server decides, every player's game paints. Needed on
 * the server and on every client. Without Villagers Reborn it does nothing.
 */
@Mod(HearthlandsLooks.MOD_ID)
public class HearthlandsLooks {
    public static final String MOD_ID = "hearthlands_looks";
    public static final Logger LOG = LogUtils.getLogger();
    static final boolean REBORN = ModList.get().isLoaded("slimpatch");

    public static boolean hasReborn() {
        return REBORN;
    }

    public HearthlandsLooks() {
        if (!REBORN) return;
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent event) -> event.addListener(new Rules()));
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, Takeover::onJoin);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, Dresser::onJoin);
        NeoForge.EVENT_BUS.addListener(Dresser::onServerTick);
        NeoForge.EVENT_BUS.addListener(Dresser::onLevelTick);
        NeoForge.EVENT_BUS.addListener(Dresser::onServerStopped);
    }
}
