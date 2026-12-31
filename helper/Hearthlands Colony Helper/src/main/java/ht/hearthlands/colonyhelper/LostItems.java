package ht.hearthlands.colonyhelper;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.entity.item.ItemExpireEvent;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.TradeWithVillagerEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Tools, weapons and armor that a player lost (lay too long, lava, the void) come back with a
 * wandering trader for a high price. The very same item, once: it leaves the list when it is sold.
 */
public final class LostItems {
    private static final String MARK = "hearthlands_was_players";
    private static final String OFFERED = "hearthlands_lost_items";
    private static final int KEEP = 40;
    /** Experience for the trade; together with one use and no price change it also tells our offers from others. */
    private static final int EXPERIENCE = 6;

    // ---- which items count -----------------------------------------------------------------

    static void onToss(ItemTossEvent event) {
        event.getEntity().getPersistentData().putBoolean(MARK, true);
    }

    static void onDrops(LivingDropsEvent event) {
        if (event.getEntity() instanceof Player) event.getDrops().forEach(item -> item.getPersistentData().putBoolean(MARK, true));
    }

    static void onExpire(ItemExpireEvent event) {
        if (event.getExtraLife() <= 0) lost(event.getEntity());
    }

    /** Also called when an item burns or falls out of the world. */
    public static void lost(ItemEntity entity) {
        if (!HelperConfig.LOST_ITEMS.get() || !(entity.level() instanceof ServerLevel level)) return;
        ColonyHelper.safely("Lost items", () -> {
            ItemStack stack = entity.getItem();
            // Only what a player had, not what a zombie dropped.
            if (!entity.getPersistentData().getBoolean(MARK) || !worthy(stack)) return;
            entity.getPersistentData().remove(MARK);
            Store.of(level.getServer()).add(stack.copyWithCount(1));
            ColonyHelper.LOG.info("Lost item kept for the wandering trader: {}", stack);
        });
    }

    static boolean worthy(ItemStack stack) {
        if (stack.isEmpty() || !stack.isDamageableItem()) return false;
        if (stack.isEnchanted() || stack.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME)) return true;
        if (stack.getItem() instanceof TieredItem tool) return tool.getTier() != Tiers.WOOD && tool.getTier() != Tiers.STONE;
        if (stack.getItem() instanceof ArmorItem armor) return !armor.getMaterial().is(ArmorMaterials.LEATHER);
        return stack.getMaxDamage() >= 250;
    }

    static int price(ItemStack stack) {
        int price = 8 + stack.getMaxDamage() / 100;
        for (var entry : stack.getOrDefault(net.minecraft.core.component.DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY).entrySet()) price += 2 + 2 * entry.getIntValue();
        return Math.min(64, Math.max(10, price));
    }

    // ---- the trader --------------------------------------------------------------------------

    static void onTalk(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof WanderingTrader trader) || !(trader.level() instanceof ServerLevel level) || !HelperConfig.LOST_ITEMS.get()) return;
        ColonyHelper.safely("Lost items at the trader", () -> offer(trader, Store.of(level.getServer())));
    }

    static void offer(WanderingTrader trader, Store store) {
        CompoundTag data = trader.getPersistentData();
        ListTag offered = data.getList(OFFERED, Tag.TAG_STRING);
        // Sold by another trader in the meantime: take it off this one's list.
        for (int i = offered.size() - 1; i >= 0; i--) {
            UUID id = UUID.fromString(offered.getString(i));
            if (store.get(id) == null) offered.remove(i);
        }
        trader.getOffers().removeIf(o -> ours(o) && !store.has(o.getResult()));
        if (!data.contains(OFFERED)) {
            for (Store.Lost lost : store.next(HelperConfig.LOST_PER_TRADER.get())) {
                trader.getOffers().add(new MerchantOffer(new ItemCost(Items.EMERALD, price(lost.stack)), lost.stack.copy(), 1, EXPERIENCE, 0F));
                offered.add(net.minecraft.nbt.StringTag.valueOf(lost.id.toString()));
            }
            data.put(OFFERED, offered);
        }
    }

    private static boolean ours(MerchantOffer offer) {
        return offer.getMaxUses() == 1 && offer.getXp() == EXPERIENCE && offer.getPriceMultiplier() == 0F && worthy(offer.getResult());
    }

    static void onTrade(TradeWithVillagerEvent event) {
        if (!(event.getAbstractVillager() instanceof WanderingTrader trader) || !(trader.level() instanceof ServerLevel level)) return;
        ColonyHelper.safely("Lost item sold", () -> {
            Store store = Store.of(level.getServer());
            ListTag offered = trader.getPersistentData().getList(OFFERED, Tag.TAG_STRING);
            for (int i = 0; i < offered.size(); i++) {
                UUID id = UUID.fromString(offered.getString(i));
                Store.Lost lost = store.get(id);
                if (lost != null && ItemStack.isSameItemSameComponents(lost.stack, event.getMerchantOffer().getResult())) {
                    store.remove(id);
                    return;
                }
            }
        });
    }

    /** Saved with the world. */
    static final class Store extends SavedData {
        record Lost(UUID id, ItemStack stack) {
        }

        private final List<Lost> items = new ArrayList<>();

        static Store of(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Store::new, Store::load), "hearthlands_lost_items");
        }

        void add(ItemStack stack) {
            items.add(new Lost(UUID.randomUUID(), stack));
            while (items.size() > KEEP) items.remove(0);
            setDirty();
        }

        Lost get(UUID id) {
            for (Lost lost : items) if (lost.id.equals(id)) return lost;
            return null;
        }

        boolean has(ItemStack stack) {
            for (Lost lost : items) if (ItemStack.isSameItemSameComponents(lost.stack, stack)) return true;
            return false;
        }

        void remove(UUID id) {
            if (items.removeIf(l -> l.id.equals(id))) setDirty();
        }

        int size() {
            return items.size();
        }

        /** The most valuable first, so good gear isn't stuck behind an old pickaxe. */
        List<Lost> next(int count) {
            return items.stream().sorted((a, b) -> price(b.stack) - price(a.stack)).limit(count).toList();
        }

        private static Store load(CompoundTag tag, HolderLookup.Provider registries) {
            Store store = new Store();
            for (Tag entry : tag.getList("items", Tag.TAG_COMPOUND)) {
                CompoundTag item = (CompoundTag) entry;
                ItemStack.parse(registries, item.getCompound("stack")).ifPresent(stack -> store.items.add(new Lost(item.getUUID("id"), stack)));
            }
            return store;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            ListTag list = new ListTag();
            for (Lost lost : items) {
                CompoundTag item = new CompoundTag();
                item.putUUID("id", lost.id);
                item.put("stack", lost.stack.save(registries));
                list.add(item);
            }
            tag.put("items", list);
            return tag;
        }
    }

    private LostItems() {}
}
