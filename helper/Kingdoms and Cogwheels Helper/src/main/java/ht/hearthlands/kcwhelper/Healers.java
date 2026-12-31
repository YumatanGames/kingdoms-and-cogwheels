package ht.hearthlands.kcwhelper;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Every 3 seconds, armorers patch up hurt Iron Golems near them and clerics look after hurt villagers. */
final class Healers {
    private static final int EVERY = 60;
    private static final double NEAR = 8;

    private Healers() {
    }

    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % EVERY != 0) return;
        List<? extends Villager> healers = level.getEntities(EntityTypeTest.forClass(Villager.class), v -> v.isAlive() && !v.isBaby() && !v.isSleeping()
                && (v.getVillagerData().getProfession() == VillagerProfession.ARMORER || v.getVillagerData().getProfession() == VillagerProfession.CLERIC));
        Set<LivingEntity> done = new HashSet<>();
        for (Villager healer : healers) {
            boolean smith = healer.getVillagerData().getProfession() == VillagerProfession.ARMORER;
            Class<? extends LivingEntity> patients = smith ? IronGolem.class : Villager.class;
            for (LivingEntity hurt : level.getEntitiesOfClass(patients, healer.getBoundingBox().inflate(NEAR), e -> e.isAlive() && e != healer && e.getHealth() < e.getMaxHealth())) {
                if (!done.add(hurt)) continue;
                hurt.heal(smith ? 4 : 1);
                if (smith) hurt.playSound(SoundEvents.IRON_GOLEM_REPAIR, 0.4F, 1);
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, hurt.getX(), hurt.getY(0.7), hurt.getZ(), 4, 0.4, 0.4, 0.4, 0);
            }
        }
    }
}
