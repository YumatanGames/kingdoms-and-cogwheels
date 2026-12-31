package ht.hearthlands.rugs;

import com.morevanillaish.enchants.heads.MobHeadData;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

/** Which animals become rugs, and what a rug remembers of its animal. */
public final class RugAnimals {
    /** Rugs made with fur. */
    public static final TagKey<EntityType<?>> FUR = TagKey.create(Registries.ENTITY_TYPE, HearthlandsRugs.id("rugs/fur"));
    /** Rugs made with hide: animals and monsters without fur. */
    public static final TagKey<EntityType<?>> HIDE = TagKey.create(Registries.ENTITY_TYPE, HearthlandsRugs.id("rugs/hide"));

    /** Heads that are Minecraft's own items instead of mob heads. */
    private static final Map<Item, EntityType<?>> VANILLA_HEADS = Map.of(Items.CREEPER_HEAD, EntityType.CREEPER, Items.DRAGON_HEAD, EntityType.ENDER_DRAGON);

    /** Saved values that decide how an animal looks. Everything else, hunger or cooldowns, stays out, so equal rugs stack. */
    private static final Pattern LOOKS = Pattern.compile("(?i).*(variant|coat|mane|colou?r|gene|type|flower|pattern|texture|breed|marking).*");
    private static final Set<String> NOT_LOOKS = Set.of("sound_variant", "DyeColor", "CollarColor");

    private RugAnimals() {
    }

    public static ItemStack rug(EntityType<?> type) {
        CompoundTag animal = new CompoundTag();
        animal.putString("id", BuiltInRegistries.ENTITY_TYPE.getKey(type).toString());
        return rug(animal);
    }

    public static ItemStack rug(CompoundTag animal) {
        ItemStack stack = new ItemStack(HearthlandsRugs.RUG_ITEM.get());
        stack.set(HearthlandsRugs.ANIMAL.get(), CustomData.of(animal));
        return stack;
    }

    /** The animal of a head, reduced to its looks; empty if the item is no head of an animal. */
    public static CompoundTag fromHead(ItemStack stack) {
        EntityType<?> vanilla = VANILLA_HEADS.get(stack.getItem());
        CompoundTag animal = new CompoundTag();
        if (vanilla != null) {
            animal.putString("id", BuiltInRegistries.ENTITY_TYPE.getKey(vanilla).toString());
            return animal;
        }
        CompoundTag head = MobHeadData.data(stack);
        if (!head.contains("id")) {
            return animal;
        }
        for (String key : head.getAllKeys()) {
            Tag value = head.get(key);
            boolean plain = value instanceof NumericTag || value instanceof StringTag;
            if (key.equals("id") || plain && LOOKS.matcher(key).matches() && !NOT_LOOKS.contains(key) && (!key.startsWith("BH_") || key.equals("BH_Coat"))) {
                animal.put(key, value.copy());
            }
        }
        return animal;
    }

    public static CompoundTag animal(ItemStack stack) {
        CustomData data = stack.get(HearthlandsRugs.ANIMAL.get());
        return data == null ? new CompoundTag() : data.copyTag();
    }

    public static EntityType<?> type(CompoundTag animal) {
        return animal.contains("id") ? EntityType.by(animal).orElse(null) : null;
    }

    /** All animals with a rug, those with fur first. */
    public static Stream<EntityType<?>> all() {
        return Stream.of(FUR, HIDE).flatMap(tag -> BuiltInRegistries.ENTITY_TYPE.getTag(tag).stream()).flatMap(set -> set.stream().map(Holder::value));
    }
}
