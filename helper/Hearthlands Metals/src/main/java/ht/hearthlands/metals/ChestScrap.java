package ht.hearthlands.metals;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;

/** Iron, copper or steel scrap in the game's own treasure chests, as rare as Bonded's scrap was (8%). */
public final class ChestScrap extends LootModifier {
    static final MapCodec<ChestScrap> CODEC = RecordCodecBuilder.mapCodec(i -> codecStart(i).apply(i, ChestScrap::new));
    private static final double CHANCE = 0.08D;

    ChestScrap(LootItemCondition[] conditions) {
        super(conditions);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        ResourceLocation id = context.getQueriedLootTableId();
        RandomSource random = context.getRandom();
        if (id.getNamespace().equals("minecraft") && id.getPath().startsWith("chests/") && random.nextDouble() < CHANCE) {
            int pick = random.nextInt(10);
            String metal = pick < 5 ? "iron" : pick < 8 ? "copper" : "steel";
            loot.add(new ItemStack(BuiltInRegistries.ITEM.get(
                    ResourceLocation.fromNamespaceAndPath(HearthlandsMetals.MOD_ID, metal + "_scrap")), 1 + random.nextInt(2)));
        }
        return loot;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}