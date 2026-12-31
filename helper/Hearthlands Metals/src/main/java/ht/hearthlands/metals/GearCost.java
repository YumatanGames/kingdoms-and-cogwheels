package ht.hearthlands.metals;

import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Works out how much metal a piece of gear is made of by reading the game's own recipes, so it
 * follows the pack's changed recipes and any mod that is added later. The cheapest recipe counts,
 * so breaking something can never give back more than it cost.
 */
public final class GearCost {
    private static final int MAX_DEPTH = 12;
    private static final TagKey<Item> NO_SCRAP = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(HearthlandsMetals.MOD_ID, "no_scrap"));
    private static final ResourceLocation TEMPERED_GOLD = ResourceLocation.fromNamespaceAndPath("bonded", "tempered_gold_ingot");

    private static Map<Item, List<Made>> recipes = Map.of();
    private static final Map<Item, Map<Metal, Double>> CACHE = new HashMap<>();

    private record Made(List<Ingredient> parts, int count) {
    }

    private GearCost() {
    }

    static void onServerStarted(ServerStartedEvent event) {
        read(event.getServer());
    }

    static void onDatapackSync(OnDatapackSyncEvent event) {
        // Without a player this is a /reload, so the recipes may have changed.
        if (event.getPlayer() == null) read(event.getPlayerList().getServer());
    }

    static void onServerStopped(ServerStoppedEvent event) {
        recipes = Map.of();
        CACHE.clear();
        PARTS.clear();
    }

    private static void read(MinecraftServer server) {
        CACHE.clear();
        PARTS.clear();
        RegistryAccess access = server.registryAccess();
        Map<Item, List<Made>> found = new IdentityHashMap<>();
        for (RecipeHolder<?> holder : server.getRecipeManager().getRecipes()) {
            Recipe<?> recipe = holder.value();
            try {
                List<Ingredient> parts;
                if (recipe instanceof SmithingTransformRecipe smithing) parts = List.of(smithing.base, smithing.addition);
                else if (recipe instanceof CraftingRecipe crafting) parts = crafting.getIngredients();
                else continue;
                ItemStack result = recipe.getResultItem(access);
                if (result.isEmpty() || parts.isEmpty()) continue;
                found.computeIfAbsent(result.getItem(), i -> new ArrayList<>()).add(new Made(List.copyOf(parts), result.getCount()));
            } catch (RuntimeException e) {
                HearthlandsMetals.LOG.debug("Skipping recipe {}", holder.id(), e);
            }
        }
        recipes = found;
    }

    /** Ingots per metal in one piece of gear; empty for wood, stone, leather, diamonds and so on. */
    public static Map<Metal, Double> of(ItemStack gear) {
        Item item = gear.getItem();
        if (gear.isEmpty() || gear.is(NO_SCRAP)) return Map.of();
        Map<Metal, Double> known = CACHE.get(item);
        if (known == null) {
            known = cost(item, new HashMap<>()).metals;
            Map<Metal, Double> repair = byRepairMaterial(item);
            if (known.isEmpty()) {
                known = repair;
            } else if (!repair.isEmpty()) {
                // A blade forged on an anvil has no normal recipe, so only the handle was counted.
                Metal main = repair.keySet().iterator().next();
                boolean sameMod = main.ingot().getNamespace().equals(BuiltInRegistries.ITEM.getKey(item).getNamespace());
                if (sameMod && main.hasOwnScrap() && !known.containsKey(main)) {
                    known = new HashMap<>(known);
                    known.putAll(repair);
                }
            }
            CACHE.put(item, known);
        }
        return known;
    }

    /**
     * What one item is made of. "Back" is the lowest open step a recipe loop led back to; the
     * result is only remembered when it doesn't depend on such an unfinished step.
     */
    private record Cost(Map<Metal, Double> metals, int back) {
    }

    private static final int NO_LOOP = Integer.MAX_VALUE;
    private static final Map<Item, Cost> PARTS = new HashMap<>();

    private static Cost cost(Item item, Map<Item, Integer> open) {
        Cost done = PARTS.get(item);
        if (done != null) return done;
        Map<Metal, Double> raw = raw(new ItemStack(item));
        List<Made> ways = recipes.get(item);
        if (raw != null || ways == null) {
            // Gear that can only be found still counts when another recipe uses it up.
            done = new Cost(raw != null ? raw : byRepairMaterial(item), NO_LOOP);
            PARTS.put(item, done);
            return done;
        }
        int depth = open.size();
        if (depth >= MAX_DEPTH) return new Cost(Map.of(), 0);
        open.put(item, depth);
        Map<Metal, Double> best = null;
        int back = NO_LOOP;
        for (Made way : ways) {
            Cost sum = sum(way, open);
            back = Math.min(back, sum.back);
            if (sum.metals != null && (best == null || total(sum.metals) < total(best))) best = sum.metals;
        }
        open.remove(item);
        Cost result = new Cost(best == null ? Map.of() : best, back >= depth ? NO_LOOP : back);
        if (result.back == NO_LOOP) PARTS.put(item, result);
        return result;
    }

    /** Metals is null when this recipe needs the very item we are working out. */
    private static Cost sum(Made way, Map<Item, Integer> open) {
        Map<Metal, Double> sum = new HashMap<>();
        int back = NO_LOOP;
        for (Ingredient part : way.parts) {
            if (part.isEmpty()) continue;
            Map<Metal, Double> cheapest = null;
            ItemStack[] options = part.getItems();
            for (int i = 0; i < options.length && i < 12; i++) {
                Integer waiting = open.get(options[i].getItem());
                if (waiting != null) {
                    back = Math.min(back, waiting);
                    continue;
                }
                Cost option = cost(options[i].getItem(), open);
                back = Math.min(back, option.back);
                if (cheapest == null || total(option.metals) < total(cheapest)) cheapest = option.metals;
                if (cheapest.isEmpty()) break;
            }
            if (cheapest == null) return new Cost(null, back);
            cheapest.forEach((metal, ingots) -> sum.merge(metal, ingots / way.count, Double::sum));
        }
        return new Cost(sum, back);
    }

    private static Map<Metal, Double> raw(ItemStack stack) {
        for (Metal metal : Metal.ALL) {
            double worth = metal.worth(stack);
            if (worth > 0D) return Map.of(metal, worth);
        }
        return null;
    }

    /** For gear without a recipe, such as vanilla armor in this pack: the usual amount of its repair material. */
    private static Map<Metal, Double> byRepairMaterial(Item item) {
        Ingredient repair;
        double ingots;
        if (item instanceof ArmorItem armor) {
            repair = armor.getMaterial().value().repairIngredient().get();
            ingots = switch (armor.getType()) {
                case HELMET -> 5D;
                case CHESTPLATE, BODY -> 8D;
                case LEGGINGS -> 7D;
                case BOOTS -> 4D;
            };
        } else if (item instanceof TieredItem tiered) {
            repair = tiered.getTier().getRepairIngredient();
            ingots = item instanceof DiggerItem ? 2D : 1D;
        } else {
            return Map.of();
        }
        for (ItemStack option : repair.getItems()) {
            // Tempered gold is Bonded's own hardened gold.
            Map<Metal, Double> raw = BuiltInRegistries.ITEM.getKey(option.getItem()).equals(TEMPERED_GOLD) ? raw(new ItemStack(Items.GOLD_INGOT)) : raw(option);
            if (raw == null) continue;
            Metal metal = raw.keySet().iterator().next();
            // A netherite upgrade always costs a single ingot.
            return Map.of(metal, metal.id().startsWith("netherite") ? 1D : ingots);
        }
        return Map.of();
    }
    private static double total(Map<Metal, Double> cost) {
        double total = 0D;
        for (double ingots : cost.values()) total += ingots;
        return total;
    }
}