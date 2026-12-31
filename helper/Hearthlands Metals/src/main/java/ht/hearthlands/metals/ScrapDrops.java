package ht.hearthlands.metals;

import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Broken gear leaves one scrap for every two ingots it cost; a leftover half is a chance. */
public final class ScrapDrops {
    public static final double SCRAP_PER_INGOT = 0.5D;
    /** The same rarity Bonded used for its own scrap. */
    private static final float ENEMY_CHANCE = 0.04F;

    private static final boolean MINECOLONIES = ModList.get().isLoaded("minecolonies");

    private ScrapDrops() {
    }

    /** Called just before the broken item disappears. */
    public static void onBreak(ItemStack broken, ServerLevel level, LivingEntity owner) {
        if (owner == null) return;
        boolean colonist = MINECOLONIES && Colonists.isColonist(owner);
        if (!colonist && !(owner instanceof Player)) return;
        try {
            List<ItemStack> scraps = roll(GearCost.of(broken), level.getRandom());
            if (scraps.isEmpty()) return;
            // Wait until the worker's inventory is done with the broken tool.
            level.getServer().tell(new TickTask(level.getServer().getTickCount(), () -> {
                for (ItemStack scrap : scraps) {
                    ItemStack rest = colonist ? Colonists.give(owner, scrap) : scrap;
                    if (!rest.isEmpty()) owner.spawnAtLocation(rest);
                }
            }));
        } catch (RuntimeException | LinkageError e) {
            HearthlandsMetals.LOG.error("Could not drop scrap for {}", broken, e);
        }
    }

    public static List<ItemStack> roll(Map<Metal, Double> cost, RandomSource random) {
        List<ItemStack> scraps = new ArrayList<>();
        cost.forEach((metal, ingots) -> {
            double wanted = ingots * SCRAP_PER_INGOT * metal.perIngot();
            int count = (int) Math.floor(wanted + 1.0E-6D);
            if (random.nextDouble() < wanted - count) count++;
            if (count > 0) scraps.add(new ItemStack(metal.scrapItem(), count));
        });
        return scraps;
    }

    /** Armored enemies rarely leave a scrap of a metal they wear. */
    static void onLivingDrops(LivingDropsEvent event) {
        LivingEntity mob = event.getEntity();
        if (!(mob instanceof Enemy) || !(mob.level() instanceof ServerLevel level) || level.getRandom().nextFloat() >= ENEMY_CHANCE) return;
        ItemStack scrap = wornScrap(mob);
        if (!scrap.isEmpty()) event.getDrops().add(new ItemEntity(level, mob.getX(), mob.getY(), mob.getZ(), scrap));
    }

    public static ItemStack wornScrap(LivingEntity mob) {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.getType() != EquipmentSlot.Type.HUMANOID_ARMOR) continue;
            Map<Metal, Double> cost = GearCost.of(mob.getItemBySlot(slot));
            Metal main = null;
            for (Map.Entry<Metal, Double> entry : cost.entrySet()) {
                if (main == null || entry.getValue() > cost.get(main)) main = entry.getKey();
            }
            if (main != null) return new ItemStack(main.scrapItem());
        }
        return ItemStack.EMPTY;
    }
}