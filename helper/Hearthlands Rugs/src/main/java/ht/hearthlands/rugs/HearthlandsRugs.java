package ht.hearthlands.rugs;

import com.morevanillaish.enchants.heads.MobHeads;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Rugs made of an animal's head and fur or hide. One block for all of them: it remembers the animal, like a mob head does. */
@Mod(HearthlandsRugs.ID)
public final class HearthlandsRugs {
    public static final String ID = "hearthlands_rugs";

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(BuiltInRegistries.BLOCK_ENTITY_TYPE, ID);
    private static final DeferredRegister<RecipeSerializer<?>> RECIPES = DeferredRegister.create(BuiltInRegistries.RECIPE_SERIALIZER, ID);
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ID);

    /** The animal of a rug: its id and everything that decides how it looks. */
    public static final Supplier<DataComponentType<CustomData>> ANIMAL = COMPONENTS.registerComponentType("animal",
            builder -> builder.persistent(CustomData.CODEC).networkSynchronized(CustomData.STREAM_CODEC).cacheEncoding());
    public static final DeferredBlock<RugBlock> RUG = BLOCKS.registerBlock("rug", RugBlock::new, BlockBehaviour.Properties.of()
            .strength(0.2F).sound(SoundType.WOOL).noOcclusion().noCollission().pushReaction(PushReaction.DESTROY).ignitedByLava());
    public static final DeferredBlock<RugHookBlock> RUG_HOOK = BLOCKS.registerBlock("rug_hook", RugHookBlock::new, BlockBehaviour.Properties.of()
            .replaceable().noOcclusion().noCollission().noLootTable().instabreak().pushReaction(PushReaction.DESTROY));
    public static final DeferredItem<RugItem> RUG_ITEM = ITEMS.registerItem("rug", properties -> new RugItem(RUG.get(), properties), new Item.Properties());
    public static final Supplier<BlockEntityType<RugBlockEntity>> RUG_ENTITY = BLOCK_ENTITIES.register("rug",
            () -> BlockEntityType.Builder.of(RugBlockEntity::new, new Block[]{RUG.get()}).build(null));
    public static final Supplier<RecipeSerializer<RugRecipe>> RUG_RECIPE = RECIPES.register("rug", RugRecipe.Serializer::new);
    public static final Supplier<RecipeSerializer<RugSizeRecipe>> SIZE_RECIPE = RECIPES.register("rug_size", () -> new SimpleCraftingRecipeSerializer<>(RugSizeRecipe::new));

    public HearthlandsRugs(IEventBus bus) {
        COMPONENTS.register(bus);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        RECIPES.register(bus);
        bus.addListener(HearthlandsRugs::creativeTab);
        NeoForge.EVENT_BUS.addListener(FurDrops::onDrops);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ID, path);
    }

    private static void creativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS && MobHeads.MOB_HEAD_ITEM != null) {
            RugAnimals.all().forEach(type -> event.accept(RugAnimals.rug(type)));
        }
    }
}
