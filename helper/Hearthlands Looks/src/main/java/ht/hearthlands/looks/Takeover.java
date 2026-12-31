package ht.hearthlands.looks;

import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.trading.MerchantOffers;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Villagers Reborn replaces normal villagers with its own, but forgets their trades, experience,
 * reputation, pockets, bed and workplace. The bed and workplace even stay taken by the villager
 * who is gone. This writes them down when a normal villager appears, and the new one gets them.
 */
final class Takeover {
    private static final String KEPT = "hearthlands_kept";
    private static final List<String> KEYS = List.of("Offers", "Xp", "Gossips", "Inventory");
    private static final Map<String, MemoryModuleType<GlobalPos>> PLACES = new LinkedHashMap<>();

    static {
        PLACES.put("home", MemoryModuleType.HOME);
        PLACES.put("job", MemoryModuleType.JOB_SITE);
        PLACES.put("meeting", MemoryModuleType.MEETING_POINT);
    }

    static void onJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity().getType() == EntityType.VILLAGER && event.getEntity() instanceof Villager villager) keep(villager);
    }

    private static void keep(Villager villager) {
        CompoundTag all = new CompoundTag(), kept = new CompoundTag();
        villager.addAdditionalSaveData(all);
        for (String key : KEYS) if (all.contains(key)) kept.put(key, all.get(key));
        PLACES.forEach((name, memory) -> villager.getBrain().getMemory(memory).flatMap(p -> GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, p).result()).ifPresent(t -> kept.put(name, t)));
        Names.keep(villager, kept);
        villager.getPersistentData().put(KEPT, kept);
    }

    /** For the villager who took over; the mod copies the notes to it. */
    static void giveBack(Entity entity) {
        CompoundTag data = entity.getPersistentData();
        if (!data.contains(KEPT) || !(entity instanceof Villager villager)) return;
        CompoundTag kept = data.getCompound(KEPT);
        data.remove(KEPT);
        Names.giveBack(kept, villager);
        if (kept.contains("Offers")) MerchantOffers.CODEC.parse(villager.registryAccess().createSerializationContext(NbtOps.INSTANCE), kept.get("Offers")).resultOrPartial(HearthlandsLooks.LOG::warn).ifPresent(villager::setOffers);
        if (kept.contains("Xp", Tag.TAG_INT)) villager.setVillagerXp(kept.getInt("Xp"));
        if (kept.contains("Gossips")) villager.setGossips(kept.get("Gossips"));
        if (kept.contains("Inventory")) villager.readInventoryFromTag(kept, villager.registryAccess());
        PLACES.forEach((name, memory) -> {
            if (kept.contains(name)) GlobalPos.CODEC.parse(NbtOps.INSTANCE, kept.get(name)).result().ifPresent(p -> villager.getBrain().setMemory(memory, p));
        });
        // The mod gives the new villager the old job, but its brain is still that of somebody without one,
        // and that brain throws a workplace away at once.
        if (villager.level() instanceof ServerLevel level) villager.refreshBrain(level);
    }

    private Takeover() {}
}
