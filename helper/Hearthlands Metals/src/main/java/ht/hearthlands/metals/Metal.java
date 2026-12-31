package ht.hearthlands.metals;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * One metal that can become scrap.
 *
 * @param id         start of the scrap's item id, for example "iron" for iron_scrap
 * @param tag        name used in the common tags, for example c:ingots/iron
 * @param ingot      the ingot its scrap melts into
 * @param scrap      full id of the scrap item
 * @param perIngot   how many scraps make up one ingot
 */
public record Metal(String id, String tag, ResourceLocation ingot, ResourceLocation scrap, int perIngot) {
    /** The two infused steels come first: they are metals of their own, not steel plus something. */
    public static final List<Metal> ALL = List.of(
            own("diamond_infused_steel", "diamond_infused_steel", "kubejs:diamond_infused_steel_ingot"),
            own("netherite_infused_steel", "netherite_infused_steel", "kubejs:netherite_infused_steel_ingot"),
            own("iron", "iron", "minecraft:iron_ingot"),
            own("gold", "gold", "minecraft:gold_ingot"),
            own("copper", "copper", "minecraft:copper_ingot"),
            own("tin", "tin", "antiquelegacy:tin_ingot"),
            own("bronze", "bronze", "antiquelegacy:bronze_ingot"),
            own("silver", "silver", "galosphere:palladium_ingot"),
            own("steel", "steel", "magistuarmory:steel_ingot"),
            own("mythril", "mythril", "dwarfs_tyranny:mythril_ingot"),
            own("neptunium", "neptunium", "aquaculture:neptunium_ingot"),
            own("thallasium", "thallasium", "betterend:thallasium_ingot"),
            own("terminite", "terminite", "betterend:terminite_ingot"),
            own("aeternium", "aeternium", "betterend:aeternium_ingot"),
            own("cincinnasite", "cincinnasite", "betternether:cincinnasite_ingot"),
            // Plain netherite already has a scrap in the normal game: four of them make an ingot.
            new Metal("netherite", "netherite", ResourceLocation.parse("minecraft:netherite_ingot"),
                    ResourceLocation.parse("minecraft:netherite_scrap"), 4));

    private static Metal own(String id, String tag, String ingot) {
        return new Metal(id, tag, ResourceLocation.parse(ingot),
                ResourceLocation.fromNamespaceAndPath(HearthlandsMetals.MOD_ID, id + "_scrap"), 1);
    }

    public boolean hasOwnScrap() {
        return scrap.getNamespace().equals(HearthlandsMetals.MOD_ID);
    }

    /** How many ingots of this metal one piece of a raw material is worth, or 0. */
    double worth(ItemStack stack) {
        ResourceLocation key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (key.equals(ingot) || stack.is(common("ingots"))) return 1D;
        if (!hasOwnScrap() && key.equals(scrap)) return 1D / perIngot;
        if (stack.is(common("plates"))) return 1D;
        if (stack.is(common("nuggets"))) return 1D / 9D;
        if (stack.is(common("storage_blocks"))) return 9D;
        return 0D;
    }

    private TagKey<Item> common(String kind) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", kind + "/" + tag));
    }

    public Item scrapItem() {
        return BuiltInRegistries.ITEM.get(scrap);
    }
}