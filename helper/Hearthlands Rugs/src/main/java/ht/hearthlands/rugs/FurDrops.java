package ht.hearthlands.rugs;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameRules;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

/**
 * Fur for animals that have some but drop none, and hide for crocodiles, hippos and Komodo dragons. Looting gives up to one more
 * per level, like Naturalist's own drops. Young and tamed animals drop none. The tags decide who gets what.
 */
public final class FurDrops {
    public static final TagKey<EntityType<?>> FUR = tag("drops/fur");
    public static final TagKey<EntityType<?>> MUCH_FUR = tag("drops/much_fur");
    public static final TagKey<EntityType<?>> HIDE = tag("drops/hide");
    /** Drops hide already, but sometimes none: gets one if there is none. */
    public static final TagKey<EntityType<?>> AT_LEAST_ONE_HIDE = tag("drops/at_least_one_hide");

    private FurDrops() {
    }

    private static TagKey<EntityType<?>> tag(String path) {
        return TagKey.create(Registries.ENTITY_TYPE, HearthlandsRugs.id(path));
    }

    static void onDrops(LivingDropsEvent event) {
        LivingEntity animal = event.getEntity();
        if (!(animal.level() instanceof ServerLevel level) || animal.isBaby() || tamed(animal) || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)) {
            return;
        }
        EntityType<?> type = animal.getType();
        RandomSource random = animal.getRandom();
        int looting = event.getSource().getEntity() instanceof LivingEntity killer
                ? EnchantmentHelper.getEnchantmentLevel(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.LOOTING), killer) : 0;
        if (type.is(FUR)) {
            add(event, "fur", random.nextIntBetweenInclusive(1, 2) + random.nextInt(looting + 1));
        } else if (type.is(MUCH_FUR)) {
            add(event, "fur", random.nextIntBetweenInclusive(2, 3) + random.nextInt(looting + 1));
        }
        if (type.is(HIDE)) {
            add(event, "hide", random.nextIntBetweenInclusive(1, 3) + random.nextInt(looting + 1));
        } else if (type.is(AT_LEAST_ONE_HIDE) && event.getDrops().stream().noneMatch(drop -> drop.getItem().is(naturalist("hide")))) {
            add(event, "hide", 1);
        }
    }

    private static boolean tamed(LivingEntity animal) {
        return animal instanceof OwnableEntity pet && pet.getOwnerUUID() != null || animal instanceof AbstractHorse horse && horse.isTamed();
    }

    private static Item naturalist(String path) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("naturalist", path));
    }

    private static void add(LivingDropsEvent event, String path, int count) {
        Item item = naturalist(path);
        if (item != Items.AIR && count > 0) {
            LivingEntity animal = event.getEntity();
            ItemEntity drop = new ItemEntity(animal.level(), animal.getX(), animal.getY(), animal.getZ(), new ItemStack(item, count));
            drop.setDefaultPickUpDelay();
            event.getDrops().add(drop);
        }
    }
}
