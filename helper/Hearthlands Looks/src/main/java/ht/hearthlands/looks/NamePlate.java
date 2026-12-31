package ht.hearthlands.looks;

import net.minecraft.world.entity.npc.Villager;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;

/** Client side: "Ana Silva the Farmer". The job comes from the villager itself, so it is always the current one. */
final class NamePlate {
    static void onNameTag(RenderNameTagEvent event) {
        if (!Names.on() || !(event.getEntity() instanceof Villager v) || !People.isVillager(v)) return;
        String job = NameBook.job(v);
        if (job != null) event.setContent(event.getContent().copy().append(" the " + job));
    }

    private NamePlate() {}
}
