package ht.hearthlands.colonyhelper;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/**
 * Whatever a furnace or blast furnace can melt is not for the Recycling Center. Gear is the
 * exception: most metal gear also melts, but only into a single nugget.
 */
public final class Smeltables {
    private static Set<Item> items;

    private Smeltables() {
    }

    static void onDatapackSync(OnDatapackSyncEvent event) {
        if (event.getPlayer() == null) items = null;
    }

    static void onServerStopped(ServerStoppedEvent event) {
        items = null;
    }

    public static boolean keepFromRecycler(ItemStack stack, Level level) {
        if (level == null || stack.isEmpty() || stack.getMaxDamage() > 0) return false;
        if (items == null) items = read(level.getRecipeManager());
        return items.contains(stack.getItem());
    }

    private static Set<Item> read(RecipeManager recipes) {
        Set<Item> found = Collections.newSetFromMap(new IdentityHashMap<>());
        for (RecipeHolder<? extends AbstractCookingRecipe> holder : recipes.getAllRecipesFor(RecipeType.SMELTING)) add(found, holder.value());
        for (RecipeHolder<? extends AbstractCookingRecipe> holder : recipes.getAllRecipesFor(RecipeType.BLASTING)) add(found, holder.value());
        return found;
    }

    private static void add(Set<Item> found, AbstractCookingRecipe recipe) {
        for (Ingredient ingredient : recipe.getIngredients()) {
            for (ItemStack option : ingredient.getItems()) found.add(option.getItem());
        }
    }
}