package ht.hearthlands.colonyhelper;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.List;

/**
 * The game only lets the original villager type gossip. Villagers from other mods (Villagers
 * Reborn) never do, so their villages get no iron golems unless a zombie scares them. This starts
 * the game's own gossip for them; its waiting time of one minute per villager still counts.
 */
final class VillagerTalk {
    private static final double DISTANCE = 3D;

    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % 60L != 23L || !HelperConfig.VILLAGER_TALK.get()) return;
        ColonyHelper.safely("Villager gossip", () -> {
            for (Villager villager : level.getEntities(EntityTypeTest.forClass(Villager.class), VillagerTalk::canTalk)) {
                List<Villager> near = level.getEntitiesOfClass(Villager.class, villager.getBoundingBox().inflate(DISTANCE),
                        other -> other != villager && canTalk(other) && villager.hasLineOfSight(other));
                if (!near.isEmpty()) villager.gossip(level, near.get(level.random.nextInt(near.size())), level.getGameTime());
            }
        });
    }

    private static boolean canTalk(Villager villager) {
        if (villager.getType() == EntityType.VILLAGER || !villager.isAlive() || villager.isSleeping()) return false;
        var brain = villager.getBrain();
        return brain.isActive(Activity.IDLE) || brain.isActive(Activity.MEET) || brain.isActive(Activity.WORK);
    }

    private VillagerTalk() {}
}
