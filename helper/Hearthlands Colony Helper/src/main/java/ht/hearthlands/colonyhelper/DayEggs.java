package ht.hearthlands.colonyhelper;

import net.minecraft.world.entity.animal.Chicken;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Chicken.aiStep counts eggTime down by one per tick and lays an egg at zero. This runs right
 * after it: at night it gives the tick back, by day it takes extra ticks off.
 */
final class DayEggs {
    static void onEntityTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Chicken chicken) || chicken.level().isClientSide) return;
        if (!HelperConfig.DAY_EGGS.get() || !chicken.isAlive() || chicken.isBaby() || chicken.isChickenJockey()) return;
        if (chicken.level().dimensionType().hasFixedTime()) return;

        if (HelperConfig.isNight(chicken.level())) {
            chicken.eggTime++;
            return;
        }

        double extra = HelperConfig.EGG_RATE.get() - 1D;
        int now = (int) Math.floor(chicken.tickCount * extra);
        int before = (int) Math.floor((chicken.tickCount - 1) * extra);
        if (now != before) chicken.eggTime = Math.max(1, chicken.eggTime - (now - before));
    }

    private DayEggs() {}
}
