package ht.hearthlands.rugs;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/** The animal's head in the middle of the top row, fur or hide around it, and the bottom middle free: the shape of a pelt. */
public class RugRecipe extends CustomRecipe {
    private static final int HEAD = 1;
    private static final int EMPTY = 7;
    public static final int MATERIALS = 7;

    private final Ingredient material;
    private final TagKey<EntityType<?>> animals;

    public RugRecipe(CraftingBookCategory category, Ingredient material, TagKey<EntityType<?>> animals) {
        super(category);
        this.material = material;
        this.animals = animals;
    }

    public Ingredient material() {
        return material;
    }

    public TagKey<EntityType<?>> animals() {
        return animals;
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return !assemble(input, level.registryAccess()).isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        if (input.width() != 3 || input.height() != 3 || input.ingredientCount() != MATERIALS + 1) {
            return ItemStack.EMPTY;
        }
        for (int slot = 0; slot < 9; slot++) {
            if (slot != HEAD && (slot == EMPTY ? !input.getItem(slot).isEmpty() : !material.test(input.getItem(slot)))) {
                return ItemStack.EMPTY;
            }
        }
        CompoundTag animal = RugAnimals.fromHead(input.getItem(HEAD));
        EntityType<?> type = RugAnimals.type(animal);
        return type != null && type.is(animals) ? RugAnimals.rug(animal) : ItemStack.EMPTY;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width >= 3 && height >= 3;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return HearthlandsRugs.RUG_RECIPE.get();
    }

    public static final class Serializer implements RecipeSerializer<RugRecipe> {
        private static final MapCodec<RugRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                CraftingBookCategory.CODEC.optionalFieldOf("category", CraftingBookCategory.MISC).forGetter(CustomRecipe::category),
                Ingredient.CODEC_NONEMPTY.fieldOf("material").forGetter(RugRecipe::material),
                TagKey.codec(Registries.ENTITY_TYPE).fieldOf("animals").forGetter(RugRecipe::animals)
        ).apply(instance, RugRecipe::new));
        private static final StreamCodec<RegistryFriendlyByteBuf, RugRecipe> STREAM = StreamCodec.composite(
                CraftingBookCategory.STREAM_CODEC, CustomRecipe::category,
                Ingredient.CONTENTS_STREAM_CODEC, RugRecipe::material,
                net.minecraft.resources.ResourceLocation.STREAM_CODEC.map(id -> TagKey.create(Registries.ENTITY_TYPE, id), TagKey::location), RugRecipe::animals,
                RugRecipe::new);

        @Override
        public MapCodec<RugRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, RugRecipe> streamCodec() {
            return STREAM;
        }
    }
}
