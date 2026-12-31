package ht.hearthlands.looks;

import com.javic.slimpatch.entity.FamilyAgingHandler;
import com.javic.slimpatch.entity.FamilyVillager;
import com.javic.slimpatch.entity.FemaleVillagerEntity;
import com.javic.slimpatch.entity.HumanEvokerEntity;
import com.javic.slimpatch.entity.HumanPillagerEntity;
import com.javic.slimpatch.entity.HumanVindicatorEntity;
import com.javic.slimpatch.entity.HumanWanderingTraderEntity;
import com.javic.slimpatch.entity.MaleVillagerEntity;
import net.minecraft.world.entity.Entity;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** The only class that touches Villagers Reborn. Never use it without checking {@link HearthlandsLooks#REBORN}. */
final class People {
    static boolean isVillager(Entity e) {
        return e instanceof MaleVillagerEntity || e instanceof FemaleVillagerEntity;
    }

    /** Evokers are left out on purpose: they all have the same ghostly grey face. */
    static boolean isIllager(Entity e) {
        return e instanceof HumanPillagerEntity || e instanceof HumanVindicatorEntity;
    }

    static boolean isAnyIllager(Entity e) {
        return isIllager(e) || e instanceof HumanEvokerEntity;
    }

    static boolean isTrader(Entity e) {
        return e instanceof HumanWanderingTraderEntity;
    }

    /** Illagers and traders. */
    static boolean woman(Entity e) {
        return e instanceof HumanPillagerEntity p ? p.isFemale() : e instanceof HumanVindicatorEntity v ? v.isFemale() : e instanceof HumanEvokerEntity k ? k.isFemale() : e instanceof HumanWanderingTraderEntity t && t.isFemale();
    }

    static boolean man(Entity e) {
        return e instanceof MaleVillagerEntity;
    }

    static void setIllagerSkin(Entity e, int skin) {
        if (e instanceof HumanPillagerEntity p) p.setSkinIndex(skin);
        else if (e instanceof HumanVindicatorEntity v) v.setSkinIndex(skin);
    }

    static String path(Entity e) {
        String path = e instanceof MaleVillagerEntity m ? m.getCustomSkinPath() : e instanceof FemaleVillagerEntity f ? f.getCustomSkinPath() : null;
        return path == null ? "" : path;
    }

    static void setPath(Entity e, String path) {
        if (e instanceof MaleVillagerEntity m) m.setCustomSkinPath(path);
        else if (e instanceof FemaleVillagerEntity f) f.setCustomSkinPath(path);
    }

    static Genes.Age age(Entity e) {
        if (!(e instanceof FamilyVillager v)) return Genes.Age.ADULT;
        return switch (v.getAgeStage()) {
            case TODDLER, CHILD -> Genes.Age.KID;
            case TEEN -> Genes.Age.TEEN;
            case ADULT -> Genes.Age.ADULT;
        };
    }

    /** The mod turns a child that was born the normal way into an adult at once; this starts it as a toddler, like the mod's own children. */
    static void startAsToddler(Entity e, long time) {
        if (e instanceof FamilyVillager v) FamilyAgingHandler.initializeForBirth(v, time);
    }

    static List<UUID> parents(Entity e) {
        List<UUID> out = new ArrayList<>(2);
        if (e instanceof FamilyVillager child) {
            if (child.getParentVillagerUuid() != null) out.add(child.getParentVillagerUuid());
            if (child.getParentVillager2Uuid() != null) out.add(child.getParentVillager2Uuid());
        }
        return out;
    }

    private People() {}
}
