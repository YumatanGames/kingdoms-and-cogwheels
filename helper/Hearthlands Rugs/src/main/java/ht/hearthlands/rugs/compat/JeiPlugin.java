package ht.hearthlands.rugs.compat;

import com.morevanillaish.enchants.heads.MobHeadData;
import ht.hearthlands.rugs.HearthlandsRugs;
import ht.hearthlands.rugs.RugAnimals;
import ht.hearthlands.rugs.RugRecipe;
import ht.hearthlands.rugs.RugSizeRecipe;
import java.util.ArrayList;
import java.util.List;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.ingredients.subtypes.ISubtypeInterpreter;
import mezz.jei.api.ingredients.subtypes.UidContext;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.minecraft.world.item.crafting.ShapelessRecipe;

/** Shows the rug recipe of every animal in JEI. */
@mezz.jei.api.JeiPlugin
public final class JeiPlugin implements IModPlugin {
    @Override
    public ResourceLocation getPluginUid() {
        return HearthlandsRugs.id("jei");
    }

    @Override
    public void registerItemSubtypes(ISubtypeRegistration registration) {
        registration.registerSubtypeInterpreter(HearthlandsRugs.RUG_ITEM.get(), new ISubtypeInterpreter<>() {
            @Override
            public Object getSubtypeData(ItemStack stack, UidContext context) {
                CompoundTag animal = RugAnimals.animal(stack);
                return animal.getString("id") + RugSizeRecipe.step(animal);
            }

            @Override
            public String getLegacyStringSubtypeInfo(ItemStack stack, UidContext context) {
                CompoundTag animal = RugAnimals.animal(stack);
                return animal.getString("id") + RugSizeRecipe.step(animal);
            }
        });
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        if (Minecraft.getInstance().level == null) {
            return;
        }
        List<RecipeHolder<CraftingRecipe>> shown = new ArrayList<>();
        for (RecipeHolder<?> holder : Minecraft.getInstance().level.getRecipeManager().getRecipes()) {
            if (!(holder.value() instanceof RugRecipe recipe)) {
                continue;
            }
            BuiltInRegistries.ENTITY_TYPE.getTag(recipe.animals()).ifPresent(animals -> animals.stream().map(Holder::value).forEach(type -> {
                Ingredient m = recipe.material();
                NonNullList<Ingredient> slots = NonNullList.of(Ingredient.EMPTY, m, Ingredient.of(head(type)), m, m, m, m, m, Ingredient.EMPTY, m);
                shown.add(new RecipeHolder<>(HearthlandsRugs.id("jei/" + BuiltInRegistries.ENTITY_TYPE.getKey(type).toString().replace(':', '/')),
                        new ShapedRecipe("rugs", CraftingBookCategory.MISC, new ShapedRecipePattern(3, 3, slots, java.util.Optional.empty()), RugAnimals.rug(type))));
            }));
        }
        BuiltInRegistries.ENTITY_TYPE.getTag(RugSizeRecipe.THREE_SIZES).ifPresent(animals -> animals.stream().map(Holder::value).forEach(type -> {
            ItemStack rug = RugAnimals.rug(type);
            for (int step = 0; step < RugSizeRecipe.STEPS; step++) {
                ItemStack next = RugSizeRecipe.next(rug);
                shown.add(new RecipeHolder<>(HearthlandsRugs.id("jei/size" + step + "/" + BuiltInRegistries.ENTITY_TYPE.getKey(type).toString().replace(':', '/')),
                        new ShapelessRecipe("rugs", CraftingBookCategory.MISC, next, NonNullList.of(Ingredient.EMPTY, Ingredient.of(rug)))));
                rug = next;
            }
        }));
        registration.addRecipes(RecipeTypes.CRAFTING, shown);
    }

    private static ItemStack head(EntityType<?> type) {
        return type == EntityType.CREEPER ? new ItemStack(Items.CREEPER_HEAD) : type == EntityType.ENDER_DRAGON ? new ItemStack(Items.DRAGON_HEAD) : MobHeadData.create(type);
    }
}
