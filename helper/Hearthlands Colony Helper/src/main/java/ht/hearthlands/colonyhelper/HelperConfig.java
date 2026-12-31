package ht.hearthlands.colonyhelper;

import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

/** config/hearthlands_colony_helper-common.toml. A COMMON config is never sent to players. */
final class HelperConfig {
    static final ModConfigSpec SPEC;

    static final ModConfigSpec.IntValue NIGHT_START;
    static final ModConfigSpec.IntValue NIGHT_END;

    static final ModConfigSpec.BooleanValue WARNINGS;
    static final ModConfigSpec.IntValue WARNING_COOLDOWN;
    static final ModConfigSpec.DoubleValue GUARD_HEALTH;
    static final ModConfigSpec.BooleanValue WARNING_SOUND;

    static final ModConfigSpec.BooleanValue MAGNET;
    static final ModConfigSpec.IntValue MAGNET_RANGE;
    static final ModConfigSpec.IntValue ITEM_MINUTES;
    static final ModConfigSpec.IntValue TREE_MINUTES;
    static final ModConfigSpec.ConfigValue<List<? extends String>> EXTRA_TREE_ITEMS;

    static final ModConfigSpec.BooleanValue DAY_EGGS;
    static final ModConfigSpec.DoubleValue EGG_RATE;

    static final ModConfigSpec.BooleanValue SHELTER;
    static final ModConfigSpec.IntValue SHELTER_RANGE;
    static final ModConfigSpec.ConfigValue<List<? extends String>> SHELTER_ANIMALS;

    static final ModConfigSpec.BooleanValue PENS;
    static final ModConfigSpec.IntValue PEN_RANGE;

    static final ModConfigSpec.BooleanValue VILLAGERS;
    static final ModConfigSpec.IntValue VILLAGER_RANGE;
    static final ModConfigSpec.IntValue FIELD_MARGIN;
    static final ModConfigSpec.BooleanValue VILLAGER_TALK;
    static final ModConfigSpec.BooleanValue VILLAGER_TURN_BACK;
    static final ModConfigSpec.BooleanValue PATHS;
    static final ModConfigSpec.DoubleValue PATH_COST;

    static final ModConfigSpec.BooleanValue DRY_FEET;
    static final ModConfigSpec.DoubleValue COLONIST_DIP;
    static final ModConfigSpec.DoubleValue COLONIST_SWIM;
    static final ModConfigSpec.DoubleValue VILLAGER_WATER;
    static final ModConfigSpec.DoubleValue VILLAGER_SHORE;

    static final ModConfigSpec.BooleanValue FOOD_RANKS;
    static final ModConfigSpec.BooleanValue RESORT_DRINKS;
    static final ModConfigSpec.BooleanValue NESTS;
    static final ModConfigSpec.BooleanValue SAME_CROPS;

    static final ModConfigSpec.BooleanValue LOST_ITEMS;
    static final ModConfigSpec.IntValue LOST_PER_TRADER;

    static final ModConfigSpec.DoubleValue TOME_VILLAGE;
    static final ModConfigSpec.DoubleValue TOME_NORMAL;
    static final ModConfigSpec.DoubleValue TOME_HARD;
    static final ModConfigSpec.BooleanValue TOME_MOBS;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();

        b.comment("Night by the world clock (0-24000). Storms don't count as night.").push("night");
        NIGHT_START = b.defineInRange("start", 12500, 0, 24000);
        NIGHT_END = b.defineInRange("end", 23500, 0, 24000);
        b.pop();

        b.comment("Chat warning when a colonist is hurt or fleeing.").push("danger_warnings");
        WARNINGS = b.define("enabled", true);
        WARNING_COOLDOWN = b.comment("Seconds between two warnings about the same colonist.").defineInRange("cooldownSeconds", 30, 5, 600);
        GUARD_HEALTH = b.comment("Guards are only reported below this share of their health.").defineInRange("guardHealth", 0.3D, 0D, 1D);
        WARNING_SOUND = b.define("sound", true);
        b.pop();

        b.comment("Herders, farmers and foresters pull in what belongs to their job.").push("magnet");
        MAGNET = b.define("enabled", true);
        MAGNET_RANGE = b.defineInRange("range", 16, 2, 32);
        ITEM_MINUTES = b.comment("How long these items stay on the ground (normal items: 5 minutes).").defineInRange("itemMinutes", 25, 5, 26);
        TREE_MINUTES = b.comment("How long after cutting a tree things falling around it still belong to the forester.").defineInRange("treeMinutes", 5, 1, 30);
        EXTRA_TREE_ITEMS = b.comment("Extra item ids that count as falling from a tree.")
                .defineListAllowEmpty("extraTreeItems", List.of(), () -> "minecraft:apple", o -> o instanceof String);
        b.pop();

        b.comment("Chickens lay nothing at night and faster by day.").push("eggs");
        DAY_EGGS = b.define("enabled", true);
        EGG_RATE = b.comment("Laying speed by day. 1.0 is the normal speed.").defineInRange("dayRate", 2.0D, 0.1D, 10D);
        b.pop();

        b.comment("Farm animals look for a covered spot at night and stay there.").push("night_shelter");
        SHELTER = b.define("enabled", true);
        SHELTER_RANGE = b.defineInRange("range", 16, 4, 32);
        SHELTER_ANIMALS = b.comment("Animal ids. modname:* means all animals of that mod.").defineListAllowEmpty("animals", List.of(
                "minecraft:cow", "minecraft:mooshroom", "minecraft:pig", "minecraft:sheep", "minecraft:chicken",
                "minecraft:goat", "minecraft:rabbit", "minecraft:horse", "minecraft:donkey", "minecraft:mule",
                "minecraft:llama", "minecraft:camel", "friendsandfoes:moobloom", "icys-better-horses:*"), () -> "minecraft:cow", o -> o instanceof String);
        b.pop();

        b.comment("Animals close to a fence can't get onto full blocks, so pens made of fences and blocks hold them. Half blocks are fine.",
                "What counts as a fence: block tag hearthlands_colony_helper:pen_fences.").push("pens");
        PENS = b.define("enabled", true);
        PEN_RANGE = b.comment("How close, in blocks.").defineInRange("range", 5, 1, 16);
        b.pop();

        b.comment("Normal villagers that live in a colony. They skip beds, job blocks and bells inside huts, players' last beds, and colony fields.").push("villagers");
        VILLAGERS = b.define("enabled", true);
        VILLAGER_RANGE = b.comment("How far from the nearest hut block they may walk.").defineInRange("range", 32, 8, 128);
        FIELD_MARGIN = b.comment("Blocks around a colony field that count as the field.").defineInRange("fieldMargin", 3, 0, 16);
        VILLAGER_TALK = b.comment("Villagers of other mods gossip like normal ones, so iron golems can appear without a zombie.").define("gossip", true);
        VILLAGER_TURN_BACK = b.comment("If the mod Villagers Reborn is missing, its people are loaded as normal villagers instead of disappearing.").define("turnBackWithoutReborn", true);
        PATHS = b.comment("Villagers like to walk on paths (block tag hearthlands_colony_helper:villager_paths and what MineColonies counts as path, without wooden floors).").define("likePaths", true);
        PATH_COST = b.comment("How much longer a step beside a path feels. 1.0: twice as long as on the path.").defineInRange("offPathCost", 1.0D, 0D, 4D);
        b.pop();

        b.comment("Colonists and normal villagers avoid swimming. One step on grass costs 1. Changes count for everybody who is loaded anew.").push("water");
        DRY_FEET = b.define("enabled", true);
        COLONIST_DIP = b.comment("Colonists: getting into the water (MineColonies: 24).").defineInRange("colonistEnter", 60D, 0D, 1000D);
        COLONIST_SWIM = b.comment("Colonists: every further block of water (MineColonies: 4).").defineInRange("colonistSwim", 16D, 0D, 1000D);
        VILLAGER_WATER = b.comment("Villagers: every block of water (Minecraft: 8).").defineInRange("villagerSwim", 32D, 0D, 1000D);
        VILLAGER_SHORE = b.comment("Villagers: every block next to water, bridges too (Minecraft: 8, as bad as the water).").defineInRange("villagerShore", 0D, 0D, 1000D);
        b.pop();

        b.comment("Food and drinks of other mods.").push("food");
        FOOD_RANKS = b.comment("Dishes of other mods count as good food, by how much goes into them.").define("ranks", true);
        RESORT_DRINKS = b.comment("Guests of the Resort choose from the lists in data/*/resort_drinks.").define("resortDrinks", true);
        SAME_CROPS = b.comment("The warehouse swaps crops of other mods for the ones colonists use (data/*/same_crops).").define("sameCrops", true);
        NESTS = b.comment("The Chicken Farmer empties Farm & Charm's nests and coops at the hut.").define("nests", true);
        b.pop();

        b.comment("Tools, weapons and armor a player lost come back with a wandering trader.").push("lost_items");
        LOST_ITEMS = b.define("enabled", true);
        LOST_PER_TRADER = b.comment("How many of them one trader brings.").defineInRange("perTrader", 1, 1, 5);
        b.pop();

        b.comment("Chance of one Ancient Tome per chest (0.005 is 1 in 200). 0 turns it off.").push("ancient_tomes");
        TOME_VILLAGE = b.defineInRange("villageChests", 0.005D, 0D, 1D);
        TOME_NORMAL = b.defineInRange("structureChests", 0.02D, 0D, 1D);
        TOME_HARD = b.defineInRange("hardStructureChests", 0.08D, 0D, 1D);
        TOME_MOBS = b.define("rareMobDrops", true);
        b.pop();

        SPEC = b.build();
    }

    static boolean isNight(Level level) {
        if (level.dimensionType().hasFixedTime()) return false;
        long time = level.getDayTime() % 24000L;
        int start = NIGHT_START.get();
        int end = NIGHT_END.get();
        return start <= end ? time >= start && time < end : time >= start || time < end;
    }

    private HelperConfig() {}
}
