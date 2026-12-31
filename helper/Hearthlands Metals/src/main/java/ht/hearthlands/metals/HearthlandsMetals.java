package ht.hearthlands.metals;

import com.mojang.logging.LogUtils;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.RegisterEvent;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;

/** Scrap items and steel blocks for Kingdoms & Cogwheels. */
@Mod(HearthlandsMetals.MOD_ID)
public class HearthlandsMetals {
    public static final String MOD_ID = "hearthlands_metals";
    public static final Logger LOG = LogUtils.getLogger();

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MOD_ID);
    private static final List<DeferredItem<?>> SCRAPS = new ArrayList<>();
    private static final List<DeferredItem<?>> BLOCK_ITEMS = new ArrayList<>();

    static {
        for (Metal metal : Metal.ALL) {
            if (!metal.hasOwnScrap()) continue;
            Item.Properties properties = new Item.Properties();
            if (metal.id().startsWith("netherite")) properties.fireResistant();
            SCRAPS.add(ITEMS.registerSimpleItem(metal.scrap().getPath(), properties));
        }
        block("steel_block", BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK).mapColor(MapColor.COLOR_GRAY), new Item.Properties());
        block("diamond_infused_steel_block", BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLUE)
                .requiresCorrectToolForDrops().strength(10F, 100F).sound(SoundType.METAL), shiny());
        block("netherite_infused_steel_block", BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK)
                .requiresCorrectToolForDrops().strength(50F, 1200F).sound(SoundType.NETHERITE_BLOCK), shiny().fireResistant());
    }

    public HearthlandsMetals(IEventBus modBus) {
        ITEMS.register(modBus);
        BLOCKS.register(modBus);
        modBus.addListener((RegisterEvent event) -> event.register(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS,
                ResourceLocation.fromNamespaceAndPath(MOD_ID, "chest_scrap"), () -> ChestScrap.CODEC));
        modBus.addListener(HearthlandsMetals::fillTabs);

        NeoForge.EVENT_BUS.addListener(GearCost::onServerStarted);
        NeoForge.EVENT_BUS.addListener(GearCost::onDatapackSync);
        NeoForge.EVENT_BUS.addListener(GearCost::onServerStopped);
        NeoForge.EVENT_BUS.addListener(ScrapDrops::onLivingDrops);
    }

    private static Item.Properties shiny() {
        return new Item.Properties().component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
    }

    private static void block(String id, BlockBehaviour.Properties properties, Item.Properties item) {
        DeferredBlock<Block> block = BLOCKS.registerSimpleBlock(id, properties);
        BLOCK_ITEMS.add(ITEMS.register(id, () -> new BlockItem(block.get(), item)));
    }

    /** MineColonies only knows items that are in a creative tab, so the Smelter needs this too. */
    private static void fillTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) SCRAPS.forEach(event::accept);
        if (event.getTabKey() == CreativeModeTabs.BUILDING_BLOCKS) BLOCK_ITEMS.forEach(event::accept);
    }
}