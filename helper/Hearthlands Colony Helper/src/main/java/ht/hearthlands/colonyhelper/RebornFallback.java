package ht.hearthlands.colonyhelper;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;

import java.util.List;
import java.util.Map;

/**
 * If the mod Villagers Reborn is ever removed, its people would vanish: the game skips creatures of
 * a type it doesn't know. They are normal villagers with extras, so here they are loaded as what
 * they were before. Nothing has to be saved beforehand, and it works for every place in the world
 * whenever somebody comes by. While the mod is installed this does nothing.
 */
public final class RebornFallback {
    private static final Map<String, EntityType<?>> BEFORE = Map.of(
            "male_villager", EntityType.VILLAGER,
            "female_villager", EntityType.VILLAGER,
            "wandering_trader", EntityType.WANDERING_TRADER,
            "human_zombie_villager", EntityType.ZOMBIE_VILLAGER,
            "pillager", EntityType.PILLAGER,
            "vindicator", EntityType.VINDICATOR,
            "evoker", EntityType.EVOKER);
    /** With these marks the mod would leave the villager alone if it is installed again. */
    private static final List<String> MARKS = List.of("slimpatch_replaced", "slimpatch_forced", "slimpatch_pending_replacement",
            "slimpatch_pending_replacement_loaded_from_disk", "slimpatch_vanilla_replacement_loaded_from_disk");
    private static int turned;

    /** The normal type for a saved creature of the missing mod, or null. Also cleans the saved data. */
    public static EntityType<?> typeFor(CompoundTag saved) {
        String name = saved.getString("id");
        if (!name.startsWith("slimpatch:")) return null;
        ResourceLocation id = ResourceLocation.tryParse(name);
        EntityType<?> type = id == null || BuiltInRegistries.ENTITY_TYPE.containsKey(id) ? null : BEFORE.get(id.getPath());
        if (type == null || !HelperConfig.VILLAGER_TURN_BACK.get()) return null;
        CompoundTag data = saved.getCompound("NeoForgeData");
        MARKS.forEach(data::remove);
        if (type == EntityType.VILLAGER) keepName(saved);
        if (turned++ == 0) ColonyHelper.LOG.info("Villagers Reborn is not installed any more: its people are loaded as normal villagers, traders and illagers");
        return type;
    }

    /** The mod Villager Names gives villagers it doesn't know a new name, unless it finds one that a player chose. */
    private static void keepName(CompoundTag saved) {
        if (!saved.contains("CustomName") || saved.contains("playerName") || saved.contains("firstName")) return;
        try {
            JsonElement name = JsonParser.parseString(saved.getString("CustomName"));
            String text = name.isJsonObject() && name.getAsJsonObject().has("text") ? name.getAsJsonObject().get("text").getAsString() : name.isJsonPrimitive() ? name.getAsString() : "";
            if (!text.isBlank()) saved.putString("playerName", text);
        } catch (RuntimeException e) {
            ColonyHelper.LOG.warn("Could not read the name of a villager: {}", saved.getString("CustomName"));
        }
    }

    private RebornFallback() {}
}
