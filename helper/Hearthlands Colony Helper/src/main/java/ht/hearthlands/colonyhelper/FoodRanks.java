package ht.hearthlands.colonyhelper;

import com.minecolonies.api.items.IMinecoloniesFoodItem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * MineColonies only counts its own dishes as good food. This gives the dishes of other mods a rank
 * by how they are made, read from the game's recipes: 0 raw or simple, 1 a dish of two or three
 * things, 2 four or more, one more when another dish goes into it (at most 3). When there are more
 * recipes, the easiest one counts.
 */
public final class FoodRanks {
    private static final TagKey<Item> NO_RANK = tag("food_without_rank");
    private static final TagKey<Item> NOT_AN_INGREDIENT = tag("not_an_ingredient");
    /** Dishes that are served from a block have no recipe of their own; those are on these lists. */
    private static final List<TagKey<Item>> FIXED = List.of(tag("food_rank_1"), tag("food_rank_2"), tag("food_rank_3"));
    private static final TagKey<Item> RAW = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "crops"));
    /** Magic that makes carrots out of salt is no cooking. */
    private static final Set<String> NO_KITCHEN = Set.of("theurgy");
    private static final double[] FILLING = {1D, 1.25D, 1.5D, 2D};

    private static Map<Item, Integer> ranks = Map.of();

    private static TagKey<Item> tag(String name) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ColonyHelper.MOD_ID, name));
    }

    static void onServerStarted(ServerStartedEvent event) {
        ColonyHelper.safely("Food ranks", () -> read(event.getServer()));
    }

    static void onDatapackSync(OnDatapackSyncEvent event) {
        if (event.getPlayer() == null) ColonyHelper.safely("Food ranks", () -> read(event.getPlayerList().getServer()));
    }

    static void onServerStopped(ServerStoppedEvent event) {
        ranks = Map.of();
    }

    private static boolean in(Item item, TagKey<Item> tag) {
        return item.builtInRegistryHolder().is(tag);
    }

    // ---- reading the recipes -----------------------------------------------------------------

    private static void read(MinecraftServer server) {
        long start = System.nanoTime();
        Map<Item, Integer> work = work(recipes(server));
        Map<Item, Integer> found = new IdentityHashMap<>();
        int[] count = new int[4];
        for (Item item : BuiltInRegistries.ITEM) {
            FoodProperties food = item.components().get(DataComponents.FOOD);
            if (food == null || food.nutrition() <= 0 || food.saturation() <= 0F || item instanceof IMinecoloniesFoodItem) continue;
            int rank = rankOf(item, food, work.getOrDefault(item, 0));
            found.put(item, rank);
            count[rank]++;
        }
        ranks = found;
        ColonyHelper.LOG.info("Ranked the food of other mods in {} ms: {} simple, {} rank 1, {} rank 2, {} rank 3", (System.nanoTime() - start) / 1_000_000L, count[0], count[1], count[2], count[3]);
    }

    private static int rankOf(Item item, FoodProperties food, int work) {
        if (in(item, NO_RANK)) return 0;
        for (int i = FIXED.size(); i > 0; i--) if (in(item, FIXED.get(i - 1))) return i;
        // A sweet or a snack is no meal, however long the recipe.
        return food.nutrition() < 3 ? 0 : food.nutrition() < 5 ? Math.min(work, 1) : work;
    }

    /** For every item the ways to make it, each way as the kinds of things that go in. */
    private static Map<Item, List<Set<Item>>> recipes(MinecraftServer server) {
        Map<Item, List<Set<Item>>> ways = new IdentityHashMap<>();
        for (RecipeHolder<?> holder : server.getRecipeManager().getRecipes()) {
            if (NO_KITCHEN.contains(holder.id().getNamespace())) continue;
            try {
                Recipe<?> recipe = holder.value();
                ItemStack result = recipe.getResultItem(server.registryAccess());
                if (result == null || result.isEmpty()) continue;
                Set<Item> kinds = Collections.newSetFromMap(new IdentityHashMap<>());
                for (Ingredient part : recipe.getIngredients()) {
                    if (part.isEmpty() || part.getItems().length == 0) continue;
                    Item kind = part.getItems()[0].getItem();
                    if (!in(kind, NOT_AN_INGREDIENT)) kinds.add(kind);
                }
                if (!kinds.isEmpty() && !kinds.contains(result.getItem())) ways.computeIfAbsent(result.getItem(), i -> new ArrayList<>()).add(kinds);
            } catch (RuntimeException | LinkageError e) {
                ColonyHelper.LOG.debug("Skipping recipe {}", holder.id(), e);
            }
        }
        return ways;
    }

    /** How much work goes into each item, by its easiest way. Works upwards from the raw things. */
    private static Map<Item, Integer> work(Map<Item, List<Set<Item>>> ways) {
        Map<Item, Integer> work = new IdentityHashMap<>();
        for (List<Set<Item>> list : ways.values()) for (Set<Item> kinds : list) for (Item kind : kinds) if (!ways.containsKey(kind) || in(kind, RAW)) work.put(kind, 0);
        settle(ways, work);
        // Many raw things also come out of something made of them: eggs out of an egg crate, milk out of a
        // bottle filled from a bucket. Those count as raw. Things that aren't food go first, so that a
        // slice of pie gets its rank from the pie once eggs and milk are known.
        for (int food = 0; food < 2; food++) {
            for (Item item : ways.keySet()) {
                if (work.containsKey(item)) continue;
                FoodProperties properties = item.components().get(DataComponents.FOOD);
                boolean fits = food == 0 ? properties == null : properties == null || properties.nutrition() < 5;
                if (fits && goesRound(ways, item)) work.put(item, 0);
            }
            settle(ways, work);
        }
        return work;
    }

    /** Whether something that this item is made of is itself made of this item. */
    private static boolean goesRound(Map<Item, List<Set<Item>>> ways, Item item) {
        for (Set<Item> kinds : ways.get(item)) {
            for (Item kind : kinds) for (Set<Item> back : ways.getOrDefault(kind, List.of())) if (back.contains(item)) return true;
        }
        return false;
    }

    private static void settle(Map<Item, List<Set<Item>>> ways, Map<Item, Integer> work) {
        boolean changed = true;
        while (changed) {
            changed = false;
            for (Map.Entry<Item, List<Set<Item>>> entry : ways.entrySet()) {
                Integer old = work.get(entry.getKey());
                if (old != null && old == 0) continue;
                int best = old == null ? Integer.MAX_VALUE : old;
                for (Set<Item> kinds : entry.getValue()) best = Math.min(best, effort(kinds, work));
                if (best != Integer.MAX_VALUE && (old == null || best < old)) {
                    work.put(entry.getKey(), best);
                    changed = true;
                }
            }
        }
    }

    private static int effort(Set<Item> kinds, Map<Item, Integer> work) {
        int inner = 0;
        for (Item kind : kinds) {
            Integer part = work.get(kind);
            if (part == null) return Integer.MAX_VALUE;
            inner = Math.max(inner, part);
        }
        // One thing only: a slice of a cake, or fried meat. As good as what it comes from.
        return kinds.size() == 1 ? inner : Math.min(3, (kinds.size() >= 4 ? 2 : 1) + (inner > 0 ? 1 : 0));
    }

    // ---- asked by the mixins ------------------------------------------------------------------

    /** 0 to 3. MineColonies' own dishes keep their own rank and return 0 here. */
    public static int rank(Item item) {
        return HelperConfig.FOOD_RANKS.get() ? ranks.getOrDefault(item, 0) : 0;
    }

    /** Good dishes fill a colonist more, like MineColonies' own (which count double). */
    public static double filling(ItemStack stack) {
        return FILLING[rank(stack.getItem())];
    }

    private FoodRanks() {}
}
