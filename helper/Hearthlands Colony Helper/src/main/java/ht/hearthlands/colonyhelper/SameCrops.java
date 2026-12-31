package ht.hearthlands.colonyhelper;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.buildingextensions.IBuildingExtension;
import com.minecolonies.api.colony.buildings.workerbuildings.IWareHouse;
import com.minecolonies.api.tileentities.AbstractTileEntityRack;
import com.minecolonies.core.colony.buildingextensions.FarmField;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Colonists' recipes name one exact item, so an onion of another mod is useless to them. The
 * warehouse swaps such crops for the one the colony uses, one for one. Players can use any of them
 * anyway. Lists: data/any_mod/same_crops/name.json, {"kept item": ["other item", ...]}.
 */
final class SameCrops extends SimpleJsonResourceReloadListener {
    private static final Map<Item, Item> SWAP = new IdentityHashMap<>();

    private SameCrops() {
        super(new Gson(), "same_crops");
    }

    static void onReload(AddReloadListenerEvent event) {
        event.addListener(new SameCrops());
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        SWAP.clear();
        files.forEach((id, element) -> {
            try {
                for (Map.Entry<String, JsonElement> entry : element.getAsJsonObject().entrySet()) {
                    Item kept = BuiltInRegistries.ITEM.get(ResourceLocation.parse(entry.getKey()));
                    if (kept == Items.AIR) continue;
                    for (JsonElement e : entry.getValue().getAsJsonArray()) {
                        Item other = BuiltInRegistries.ITEM.get(ResourceLocation.parse(e.getAsString()));
                        if (other != Items.AIR && other != kept) SWAP.put(other, kept);
                    }
                }
            } catch (RuntimeException e) {
                ColonyHelper.LOG.error("Could not read the crops in {}", id, e);
            }
        });
        if (!SWAP.isEmpty()) ColonyHelper.LOG.info("The warehouse swaps {} kinds of crops", SWAP.size());
    }

    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % 600L != 47L || SWAP.isEmpty() || !HelperConfig.SAME_CROPS.get()) return;
        ColonyHelper.safely("Swapping crops", () -> {
            for (IColony colony : IColonyManager.getInstance().getColonies(level)) {
                Set<Item> planted = planted(colony);
                for (IWareHouse warehouse : colony.getServerBuildingManager().getWareHouses()) sort(level, warehouse, planted);
            }
        });
    }

    /** Onions are their own seeds. What a Farmer plants on a field stays as it is, or the field runs out of seeds. */
    private static Set<Item> planted(IColony colony) {
        Set<Item> seeds = new HashSet<>();
        for (IBuildingExtension field : colony.getServerBuildingManager().getBuildingExtensions(f -> f instanceof FarmField)) {
            if (field instanceof FarmField farm && farm.getSeed() != null) seeds.add(farm.getSeed().getItem());
        }
        return seeds;
    }

    static int sort(ServerLevel level, IWareHouse warehouse, Set<Item> planted) {
        int swapped = 0;
        for (BlockPos pos : List.copyOf(warehouse.getContainers())) {
            if (!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof AbstractTileEntityRack rack)) continue;
            var inventory = rack.getInventory();
            for (int slot = 0; slot < inventory.getSlots(); slot++) {
                ItemStack stack = inventory.getStackInSlot(slot);
                Item kept = SWAP.get(stack.getItem());
                // Nothing with a name or other data on it.
                if (kept == null || planted.contains(stack.getItem()) || !stack.getComponentsPatch().equals(DataComponentPatch.EMPTY)) continue;
                inventory.setStackInSlot(slot, new ItemStack(kept, stack.getCount()));
                swapped += stack.getCount();
            }
        }
        return swapped;
    }
}
