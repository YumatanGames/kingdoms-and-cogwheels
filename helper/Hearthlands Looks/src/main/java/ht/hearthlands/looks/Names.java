package ht.hearthlands.looks;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.Villager;
import net.neoforged.fml.ModList;

/** Names from the mod Villager Names for the people of Villagers Reborn. Does nothing without either of them. */
public final class Names {
    private static final boolean LOADED = HearthlandsLooks.REBORN && ModList.get().isLoaded("villagernames");

    public static boolean on() {
        return LOADED && NameBook.ready();
    }

    /** Null: let the other mod choose. */
    public static String first(boolean man) {
        return on() ? NameBook.first(man) : null;
    }

    /** A villager who has a woman's name becomes a woman. Null when the name does not tell. */
    public static Boolean man(Villager villager) {
        return on() ? NameBook.man(villager) : null;
    }

    public static boolean illagers() {
        return on() && NameBook.illagers();
    }

    public static boolean onlyWhenLookedAt() {
        return !on() || NameBook.onlyWhenLookedAt();
    }

    static boolean unsettled(Entity entity) {
        return on() && NameBook.unsettled(entity);
    }

    static void settle(ServerLevel level, Entity entity) {
        if (on()) NameBook.settle(level, entity);
    }

    static void repair(ServerLevel level, Villager villager) {
        if (on() && NameBook.garbled(villager)) NameBook.repair(level, villager);
    }

    static void onBirth(Villager one, Villager two, Villager child) {
        if (on()) NameBook.onBirth(one, two, child);
    }

    static void keep(Villager villager, CompoundTag kept) {
        if (on()) NameBook.keep(villager, kept);
    }

    static void giveBack(CompoundTag kept, Villager villager) {
        if (on()) NameBook.giveBack(kept, villager);
    }

    private Names() {}
}
