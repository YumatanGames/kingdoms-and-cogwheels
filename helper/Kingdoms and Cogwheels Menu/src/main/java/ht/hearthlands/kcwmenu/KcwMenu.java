package ht.hearthlands.kcwmenu;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddPackFindersEvent;

/** The warm wooden menus: a resource pack that is always on and on top. The FancyMenu files are written by {@link Setup}. */
@Mod(value = KcwMenu.ID, dist = Dist.CLIENT)
public final class KcwMenu {
    public static final String ID = "kcw_menu";

    public KcwMenu(IEventBus bus) {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, ScreenEvent.Init.Post.class, SmallButtons::tidy);
        bus.addListener(AddPackFindersEvent.class, event -> {
            if (event.getPackType() == PackType.CLIENT_RESOURCES) {
                event.addPackFinders(ResourceLocation.fromNamespaceAndPath(ID, "resourcepacks/cozy"), PackType.CLIENT_RESOURCES,
                        Component.literal("Kingdoms & Cogwheels Menu"), PackSource.BUILT_IN, true, Pack.Position.TOP);
            }
        });
    }
}
