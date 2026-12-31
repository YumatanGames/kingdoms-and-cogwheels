package ht.hearthlands.colonyhelper;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.jobs.IJob;
import com.minecolonies.api.entity.ai.statemachine.states.CitizenAIState;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.core.entity.ai.minimal.EntityAICitizenAvoidEntity;
import com.minecolonies.core.entity.citizen.EntityCitizen;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Tells the colony's owner and officers who is in danger, from what, and where. */
final class DangerWatch {
    /** During a raid, colonists are collected and sent as one message this often. */
    private static final int RAID_SUMMARY_TICKS = 400;
    private static final int RAID_NAMES = 6;

    private static final Map<Long, Long> LAST_WARNING = new HashMap<>();
    private static final Map<Integer, Map<Integer, MutableComponent>> RAID = new HashMap<>();

    static void onDamage(LivingDamageEvent.Post event) {
        if (!HelperConfig.WARNINGS.get() || event.getNewDamage() <= 0F) return;
        if (!(event.getEntity() instanceof AbstractEntityCitizen citizen) || citizen.level().isClientSide) return;
        ColonyHelper.safely("Danger warning", () -> {
            ICitizenData data = citizen.getCitizenData();
            if (data == null || data.getColony() == null) return;
            DamageSource source = event.getSource();
            Entity attacker = source.getEntity();
            MutableComponent what = attacker != null
                    ? Component.literal(" was hurt by ").append(named(attacker))
                    : Component.literal(" was hurt by ").append(Component.literal(cause(source)));
            warn(data.getColony(), data, citizen, what);
        });
    }

    static void onServerTick(ServerTickEvent.Post event) {
        if (!HelperConfig.WARNINGS.get()) return;
        int tick = event.getServer().getTickCount();
        if (tick % 20 != 10) return;
        ColonyHelper.safely("Danger warning", () -> {
            for (ServerLevel level : event.getServer().getAllLevels()) {
                for (IColony colony : IColonyManager.getInstance().getColonies(level)) checkColony(colony, level);
            }
            if (tick % RAID_SUMMARY_TICKS == 10) sendRaidSummaries();
        });
    }

    private static void checkColony(IColony colony, ServerLevel level) {
        for (ICitizenData data : colony.getCitizenManager().getCitizens()) {
            AbstractEntityCitizen citizen = data.getEntity().orElse(null);
            if (!(citizen instanceof EntityCitizen ec) || !citizen.isAlive()) continue;
            // FLEE itself only lasts a moment, then MineColonies switches between its two running states.
            Object state = ec.getCitizenAI().getState();
            if (state != CitizenAIState.FLEE && !(state instanceof EntityAICitizenAvoidEntity.FleeStates)) continue;
            Monster threat = level.getEntitiesOfClass(Monster.class, citizen.getBoundingBox().inflate(16D)).stream()
                    .filter(Monster::isAlive).min(Comparator.comparingDouble(citizen::distanceToSqr)).orElse(null);
            MutableComponent what = threat != null
                    ? Component.literal(" is fleeing from ").append(named(threat))
                    : Component.literal(" is fleeing");
            warn(colony, data, citizen, what);
        }
    }

    private static void warn(IColony colony, ICitizenData data, AbstractEntityCitizen citizen, MutableComponent what) {
        IJob<?> job = data.getJob();
        if (job != null && job.isGuard() && citizen.getHealth() > citizen.getMaxHealth() * HelperConfig.GUARD_HEALTH.get()) return;

        long now = citizen.level().getGameTime();
        long key = ((long) colony.getID() << 32) | (data.getId() & 0xffffffffL);
        Long last = LAST_WARNING.get(key);
        if (last != null && now - last >= 0 && now - last < HelperConfig.WARNING_COOLDOWN.get() * 20L) return;
        LAST_WARNING.put(key, now);

        BlockPos pos = citizen.blockPosition();
        MutableComponent where = Component.literal(pos.getX() + ", " + pos.getY() + ", " + pos.getZ()).withStyle(ChatFormatting.YELLOW);
        MutableComponent who = Component.empty().append(jobName(data)).append(" " + data.getName()).withStyle(ChatFormatting.WHITE);

        if (colony.getRaiderManager().isRaided()) {
            RAID.computeIfAbsent(colony.getID(), k -> new LinkedHashMap<>()).put(data.getId(), who.append(" (").append(where).append(")"));
            return;
        }
        send(colony, Component.empty().append(Component.literal("[!] ").withStyle(ChatFormatting.RED))
                .append(who).append(what).append(" at ").append(where));
    }

    private static void sendRaidSummaries() {
        for (Map.Entry<Integer, Map<Integer, MutableComponent>> entry : RAID.entrySet()) {
            IColony colony = IColonyManager.getInstance().getAllColonies().stream()
                    .filter(c -> c.getID() == entry.getKey()).findFirst().orElse(null);
            List<MutableComponent> people = new ArrayList<>(entry.getValue().values());
            if (colony == null || people.isEmpty()) continue;
            MutableComponent text = Component.empty().append(Component.literal("[!] ").withStyle(ChatFormatting.RED))
                    .append("In danger during the raid: ");
            for (int i = 0; i < Math.min(RAID_NAMES, people.size()); i++) {
                if (i > 0) text.append(", ");
                text.append(people.get(i));
            }
            if (people.size() > RAID_NAMES) text.append(" and " + (people.size() - RAID_NAMES) + " more");
            send(colony, text);
        }
        RAID.clear();
    }

    private static void send(IColony colony, Component text) {
        ColonyHelper.LOG.info("{}: {}", colony.getName(), text.getString());
        Set<Player> players = new LinkedHashSet<>(colony.getMessagePlayerEntities());
        players.addAll(colony.getImportantMessageEntityPlayers());
        for (Player player : players) {
            player.sendSystemMessage(text);
            if (HelperConfig.WARNING_SOUND.get()) player.playNotifySound(SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.NEUTRAL, 0.7F, 0.8F);
        }
    }

    private static Component jobName(ICitizenData data) {
        if (data.isChild()) return Component.literal("Child");
        IJob<?> job = data.getJob();
        return job == null ? Component.literal("Citizen") : Component.translatable(job.getJobRegistryEntry().getTranslationKey());
    }

    private static Component named(Entity entity) {
        return entity.hasCustomName() || entity instanceof Player ? entity.getDisplayName()
                : Component.literal("a ").append(entity.getType().getDescription());
    }

    private static String cause(DamageSource source) {
        return switch (source.getMsgId()) {
            case "fall" -> "a fall";
            case "lava" -> "lava";
            case "inFire", "onFire", "campfire", "hotFloor" -> "fire";
            case "drown" -> "drowning";
            case "inWall" -> "being stuck in a block";
            case "starve" -> "hunger";
            case "cactus", "sweetBerryBush" -> "thorns";
            case "freeze" -> "the cold";
            case "lightningBolt" -> "lightning";
            case "explosion", "explosion.player" -> "an explosion";
            case "magic", "indirectMagic", "wither" -> "magic";
            default -> "something (" + source.getMsgId() + ")";
        };
    }

    static void onServerStopped(ServerStoppedEvent event) {
        LAST_WARNING.clear();
        RAID.clear();
    }

    private DangerWatch() {}
}
