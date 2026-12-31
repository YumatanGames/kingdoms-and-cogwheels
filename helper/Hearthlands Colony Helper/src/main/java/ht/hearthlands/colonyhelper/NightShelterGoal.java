package ht.hearthlands.colonyhelper;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;

/**
 * At night the animal walks once to a dry, dark spot with something above it and stays there
 * until morning. Under a roof, under a tree or underground it stays where it is. If it can't
 * reach any cover it rests in place. Getting hurt, food in a hand, a lead or breeding ends it.
 */
final class NightShelterGoal extends Goal {
    /** Same level as following a parent: panic, breeding and being lured come first, strolling after. */
    private static final int PRIORITY = 4;
    private static final int MAX_COVER_HEIGHT = 5;
    private static final int SAMPLES = 200;
    private static final int PATHS_TO_TRY = 3;
    private static final ResourceLocation FAR_SIGHT = ResourceLocation.fromNamespaceAndPath(ColonyHelper.MOD_ID, "shelter_search");
    private static final boolean DEBUG = Boolean.getBoolean("hch.debug");

    private final PathfinderMob mob;
    private final boolean brain;
    private long notBefore = -1L;
    private int walkTicks;
    private boolean resting;

    NightShelterGoal(PathfinderMob mob) {
        this.mob = mob;
        this.brain = mob.getBrain().checkMemory(MemoryModuleType.WALK_TARGET, MemoryStatus.REGISTERED);
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    static void onJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel) || !(event.getEntity() instanceof PathfinderMob mob)) return;
        if (!sheltersAtNight(mob)) return;
        boolean present = mob.goalSelector.getAvailableGoals().stream().anyMatch(g -> g.getGoal() instanceof NightShelterGoal);
        if (!present) mob.goalSelector.addGoal(PRIORITY, new NightShelterGoal(mob));
    }

    private static boolean sheltersAtNight(PathfinderMob mob) {
        ResourceLocation id = EntityType.getKey(mob.getType());
        List<? extends String> list = HelperConfig.SHELTER_ANIMALS.get();
        return list.contains(id.toString()) || (mob instanceof Animal && list.contains(id.getNamespace() + ":*"));
    }

    @Override
    public boolean canUse() {
        Level level = mob.level();
        if (!HelperConfig.SHELTER.get() || !HelperConfig.isNight(level)) {
            notBefore = -1L;
            return false;
        }
        long now = level.getGameTime();
        // Spread the search over the first minute of the night, so a herd doesn't look all at once.
        if (notBefore < 0L) notBefore = now + mob.getRandom().nextInt(1200);
        if (now < notBefore) return false;
        if (disturbed()) {
            notBefore = now + 100L + mob.getRandom().nextInt(200);
            return false;
        }
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        if (!HelperConfig.SHELTER.get() || !HelperConfig.isNight(mob.level())) return false;
        return mob.tickCount % 10 >= 2 || !disturbed();
    }

    private boolean disturbed() {
        if (mob.isInWater() || mob.isInLava() || mob.isOnFire() || mob.isLeashed() || mob.isPassenger() || mob.isVehicle()) return true;
        if (mob.hurtTime > 0 || (mob.getLastHurtByMob() != null && mob.tickCount - mob.getLastHurtByMobTimestamp() < 200)) return true;
        if (mob instanceof Animal animal) {
            if (animal.isInLove()) return true;
            Player player = mob.level().getNearestPlayer(mob, 8D);
            return player != null && (animal.isFood(player.getMainHandItem()) || animal.isFood(player.getOffhandItem()));
        }
        return false;
    }

    @Override
    public void start() {
        walkTicks = 0;
        resting = false;
        if (covered(mob.level(), mob.blockPosition(), 24)) {
            rest();
            return;
        }
        Path path = findShelter();
        if (path == null) {
            rest();
        } else {
            mob.getNavigation().moveTo(path, 1.0D);
        }
    }

    @Override
    public void tick() {
        if (brain) mob.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        if (resting) {
            if (!mob.getNavigation().isDone()) mob.getNavigation().stop();
            return;
        }
        // Give up walking after 30 seconds and rest wherever it got to.
        if (++walkTicks > 300 || mob.getNavigation().isDone()) rest();
    }

    @Override
    public void stop() {
        mob.getNavigation().stop();
        resting = false;
        if (HelperConfig.isNight(mob.level())) notBefore = mob.level().getGameTime() + 100L + mob.getRandom().nextInt(200);
    }

    private void rest() {
        if (DEBUG) ColonyHelper.LOG.info("shelter: {} rests at {} after {} steps", EntityType.getKey(mob.getType()), mob.blockPosition(), walkTicks);
        mob.getNavigation().stop();
        resting = true;
    }

    private record Spot(BlockPos pos, double score) {}

    private Path findShelter() {
        Level level = mob.level();
        BlockPos from = mob.blockPosition();
        int range = HelperConfig.SHELTER_RANGE.get();
        List<Spot> spots = new ArrayList<>();
        for (int i = 0; i < SAMPLES; i++) {
            BlockPos column = from.offset(mob.getRandom().nextInt(range * 2 + 1) - range, 0, mob.getRandom().nextInt(range * 2 + 1) - range);
            if (!level.isLoaded(column)) continue;
            BlockPos pos = floor(level, column);
            if (pos == null || !covered(level, pos, MAX_COVER_HEIGHT)) continue;
            // The edge of a roof is a poor shelter, above all for big animals.
            int open = 0;
            for (Direction side : Direction.Plane.HORIZONTAL) if (!covered(level, pos.relative(side), MAX_COVER_HEIGHT)) open++;
            spots.add(new Spot(pos, Math.sqrt(pos.distSqr(from)) + level.getBrightness(LightLayer.BLOCK, pos) + open * 3D));
        }
        spots.sort(Comparator.comparingDouble(Spot::score));
        if (DEBUG) ColonyHelper.LOG.info("shelter: {} at {} found {} spots, best {}, onGround {}", EntityType.getKey(mob.getType()), from, spots.size(), spots.isEmpty() ? null : spots.get(0), mob.onGround());
        // Animals only plan as far as they can see (16 blocks); allow the whole way to the shelter for this search.
        AttributeInstance sight = mob.getAttribute(Attributes.FOLLOW_RANGE);
        if (sight != null) sight.addOrUpdateTransientModifier(new AttributeModifier(FAR_SIGHT, range * 2D, AttributeModifier.Operation.ADD_VALUE));
        try {
            return firstPath(spots);
        } finally {
            if (sight != null) sight.removeModifier(FAR_SIGHT);
        }
    }

    private Path firstPath(List<Spot> spots) {
        for (int i = 0; i < Math.min(PATHS_TO_TRY, spots.size()); i++) {
            Path path = mob.getNavigation().createPath(spots.get(i).pos, 0);
            if (DEBUG) ColonyHelper.LOG.info("shelter:   path to {}: {} reach {}", spots.get(i).pos, path, path != null && path.canReach());
            if (path == null) continue;
            if (path.canReach() || (path.getEndNode() != null && covered(mob.level(), path.getEndNode().asBlockPos(), MAX_COVER_HEIGHT))) return path;
        }
        return null;
    }

    /** The nearest free, dry standing place in this column, up to 4 blocks higher or lower. */
    private BlockPos floor(Level level, BlockPos column) {
        for (int i = 0; i <= 8; i++) {
            int dy = (i % 2 == 0) ? -(i / 2) : (i + 1) / 2;
            BlockPos pos = column.above(dy);
            BlockState here = level.getBlockState(pos);
            if (!here.getCollisionShape(level, pos).isEmpty() || !here.getFluidState().isEmpty()) continue;
            if (!level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()) continue;
            BlockPos below = pos.below();
            if (level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) return pos;
        }
        return null;
    }

    /** Leaves are asked for by name, because some mods let everyone walk through them. */
    static boolean covered(Level level, BlockPos pos, int maxHeight) {
        for (int up = 1; up <= maxHeight; up++) {
            BlockPos above = pos.above(up);
            BlockState state = level.getBlockState(above);
            if (state.isAir()) continue;
            if (state.is(BlockTags.LEAVES) || !state.getCollisionShape(level, above).isEmpty()) return true;
        }
        return false;
    }
}
