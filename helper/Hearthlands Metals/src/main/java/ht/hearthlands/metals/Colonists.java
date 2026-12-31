package ht.hearthlands.metals;

import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/** Only touched when MineColonies is installed. */
final class Colonists {
    private Colonists() {
    }

    static boolean isColonist(LivingEntity entity) {
        return entity instanceof AbstractEntityCitizen;
    }

    /** Puts the scrap in the colonist's own inventory; workers bring what they don't need to their hut. */
    static ItemStack give(LivingEntity entity, ItemStack scrap) {
        AbstractEntityCitizen citizen = (AbstractEntityCitizen) entity;
        if (citizen.getCitizenData() == null) return scrap;
        return ItemHandlerHelper.insertItem(citizen.getInventoryCitizen(), scrap, false);
    }
}