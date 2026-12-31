package ht.hearthlands.rugs;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/** A huge rug alone in the crafting grid gets one step smaller, and the smallest becomes the largest again. */
public class RugSizeRecipe extends CustomRecipe {
    /** Animals whose rug has three sizes. */
    public static final TagKey<EntityType<?>> THREE_SIZES = TagKey.create(Registries.ENTITY_TYPE, HearthlandsRugs.id("three_sizes"));
    public static final String KEY = "rug_size";
    public static final int STEPS = 3;

    public RugSizeRecipe(CraftingBookCategory category) {
        super(category);
    }

    /** 0 is the full size, 1 is two thirds, 2 is one third. With thirds the chains above a flying rug still fit the blocks. */
    public static int step(CompoundTag animal) {
        return Math.clamp(animal.getInt(KEY), 0, STEPS - 1);
    }

    public static float size(CompoundTag animal) {
        return (STEPS - step(animal)) / (float) STEPS;
    }

    public static boolean hasSizes(CompoundTag animal) {
        EntityType<?> type = RugAnimals.type(animal);
        return type != null && type.is(THREE_SIZES);
    }

    /** The same rug one step further; empty if it has only one size. */
    public static ItemStack next(ItemStack rug) {
        CompoundTag animal = RugAnimals.animal(rug);
        if (!rug.is(HearthlandsRugs.RUG_ITEM.get()) || !hasSizes(animal)) {
            return ItemStack.EMPTY;
        }
        int step = (step(animal) + 1) % STEPS;
        if (step == 0) {
            animal.remove(KEY); // like a fresh one, so they stack
        } else {
            animal.putInt(KEY, step);
        }
        return RugAnimals.rug(animal);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return !assemble(input, level.registryAccess()).isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        return input.ingredientCount() == 1 && input.size() == 1 ? next(input.getItem(0)) : ItemStack.EMPTY;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 1;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return HearthlandsRugs.SIZE_RECIPE.get();
    }
}
