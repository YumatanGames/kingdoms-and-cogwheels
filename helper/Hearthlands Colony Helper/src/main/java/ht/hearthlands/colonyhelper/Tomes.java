package ht.hearthlands.colonyhelper;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;

import java.util.Map;
import java.util.regex.Pattern;

/**
 * One roll for an Ancient Tome per opened chest or killed mob. It runs once on the finished loot,
 * so tables that other mods add to the same chest don't roll again. It works from the table's
 * name, so chests of structure mods are included.
 */
public final class Tomes extends LootModifier {
    static final MapCodec<Tomes> CODEC = RecordCodecBuilder.mapCodec(i -> codecStart(i).apply(i, Tomes::new));

    private static final ResourceLocation TOME = ResourceLocation.fromNamespaceAndPath("minecolonies", "ancienttome");

    private static final Pattern HARD = Pattern.compile(
            "end_city|ancient_city|stronghold|bastion|fortress|mansion|vault|trial_chambers|citadel|castle|boss|lich|warden|keep|desert_pyramid|jungle_temple");
    private static final Pattern VILLAGE = Pattern.compile("village|hamlet|house|farm|tavern|camp|cottage");

    /** Chance per kill by a player. */
    private static final Map<String, Double> MOBS = Map.of(
            "entities/evoker", 0.08D,
            "entities/illusioner", 0.08D,
            "entities/witch", 0.015D,
            "entities/wither_skeleton", 0.01D,
            "entities/elder_guardian", 0.10D,
            "entities/piglin_brute", 0.05D,
            "entities/warden", 0.50D);

    Tomes(LootItemCondition[] conditions) {
        super(conditions);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        ResourceLocation id = context.getQueriedLootTableId();
        double chance = chestChance(id);
        if (chance <= 0D && context.hasParam(LootContextParams.LAST_DAMAGE_PLAYER)) chance = mobChance(id);
        if (chance > 0D && context.getRandom().nextDouble() < chance) {
            Item tome = BuiltInRegistries.ITEM.get(TOME);
            if (tome != Items.AIR) loot.add(new ItemStack(tome));
        }
        return loot;
    }

    public static double mobChance(ResourceLocation id) {
        if (!HelperConfig.TOME_MOBS.get() || !id.getNamespace().equals("minecraft")) return 0D;
        return MOBS.getOrDefault(id.getPath(), 0D);
    }

    /** 0 for anything that isn't a structure chest. */
    public static double chestChance(ResourceLocation id) {
        String path = id.getPath();
        if (!path.startsWith("chests/") && !path.contains("/chests/")) return 0D;
        // MineColonies' own supply chests are a start kit, not treasure.
        if (id.getNamespace().equals("minecolonies") || id.getNamespace().equals("structurize")) return 0D;
        if (path.contains("dispenser") || path.contains("spawn_bonus")) return 0D;
        if (HARD.matcher(path).find()) return HelperConfig.TOME_HARD.get();
        if (VILLAGE.matcher(path).find()) return HelperConfig.TOME_VILLAGE.get();
        return HelperConfig.TOME_NORMAL.get();
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}