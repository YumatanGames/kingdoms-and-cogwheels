package ht.hearthlands.colonyhelper;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.colony.buildings.modules.ICraftingBuildingModule;
import com.minecolonies.api.colony.buildings.workerbuildings.IWareHouse;
import com.minecolonies.api.crafting.IRecipeStorage;
import com.minecolonies.api.crafting.ItemStorage;
import com.minecolonies.api.util.InventoryUtils;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Guests of the Trade Post's Resort may get another drink than the one fixed drink per skill.
 * Lists: data/any_mod/resort_drinks/skill.json with "instead_of" and "drinks". A guest only asks
 * for a drink that the colony has, or that the Bartender can make from what is in store, so no
 * request gets stuck on a plant nobody grows.
 */
public final class ResortDrinks extends SimpleJsonResourceReloadListener {
    private static final int STEPS = 4;

    private record Menu(Item insteadOf, List<Item> drinks) {
    }

    private static final Map<String, Menu> MENUS = new HashMap<>();

    private ResortDrinks() {
        super(new Gson(), "resort_drinks");
    }

    static void onReload(AddReloadListenerEvent event) {
        event.addListener(new ResortDrinks());
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        MENUS.clear();
        files.forEach((id, element) -> {
            try {
                JsonObject json = element.getAsJsonObject();
                List<Item> drinks = new ArrayList<>();
                for (JsonElement e : json.getAsJsonArray("drinks")) {
                    Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(e.getAsString()));
                    if (item != Items.AIR) drinks.add(item);
                }
                Item old = BuiltInRegistries.ITEM.get(ResourceLocation.parse(json.get("instead_of").getAsString()));
                if (old != Items.AIR && !drinks.isEmpty()) MENUS.put(id.getPath(), new Menu(old, List.copyOf(drinks)));
            } catch (RuntimeException e) {
                ColonyHelper.LOG.error("Could not read the drinks in {}", id, e);
            }
        });
        if (!MENUS.isEmpty()) ColonyHelper.LOG.info("Resort drinks for {} skills", MENUS.size());
    }

    static int menus() {
        return MENUS.size();
    }

    /** The guest's list with another drink in it, or null when the fixed one stays. */
    public static List<ItemStorage> choose(List<ItemStorage> fixed, String skill, IBuilding resort) {
        Menu menu = HelperConfig.RESORT_DRINKS.get() ? MENUS.get(skill) : null;
        if (menu == null || fixed == null || fixed.isEmpty() || resort.getColony() == null || resort.getColony().getWorld() == null) return null;
        List<Item> served = new ArrayList<>();
        for (Item drink : menu.drinks) if (canServe(resort, new ItemStack(drink), 0)) served.add(drink);
        // One chance in as many drinks for the old one, so the Trade Post's own drinks stay in use.
        int pick = resort.getColony().getWorld().random.nextInt(served.size() + 1);
        if (pick == served.size()) return null;
        List<ItemStorage> out = new ArrayList<>(fixed);
        for (int i = 0; i < out.size(); i++) {
            if (out.get(i).getItem() != menu.insteadOf) continue;
            out.set(i, new ItemStorage(new ItemStack(served.get(pick), out.get(i).getAmount())));
            return out;
        }
        return null;
    }

    /** In store, or the Bartender can make it with things that are in store. */
    static boolean canServe(IBuilding resort, ItemStack wanted, int step) {
        int missing = wanted.getCount() - InventoryUtils.getItemCount(resort.getHandlers(), stack -> ItemStack.isSameItem(stack, wanted));
        for (IWareHouse warehouse : resort.getColony().getServerBuildingManager().getWareHouses()) {
            if (missing <= 0) return true;
            missing -= InventoryUtils.getItemCount(warehouse.getHandlers(), stack -> ItemStack.isSameItem(stack, wanted));
        }
        if (missing <= 0) return true;
        if (step >= STEPS) return false;
        for (ICraftingBuildingModule module : resort.getModulesByType(ICraftingBuildingModule.class)) {
            IRecipeStorage recipe = module.getFirstRecipe(wanted);
            if (recipe == null) continue;
            boolean all = true;
            for (ItemStorage part : recipe.getCleanedInput()) {
                if (!canServe(resort, part.getItemStack().copyWithCount(part.getAmount()), step + 1)) {
                    all = false;
                    break;
                }
            }
            if (all) return true;
        }
        return false;
    }
}
