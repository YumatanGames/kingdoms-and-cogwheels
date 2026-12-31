package ht.hearthlands.colonyhelper;

import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.core.entity.pathfinding.navigation.AbstractAdvancedPathNavigate;
import com.minecolonies.core.entity.pathfinding.pathresults.PathResult;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathType;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Colonists and normal villagers swim only when there is no reasonable way around. Uses the switches that MineColonies and the game
 * offer for this: every walker has its own list of what a step costs. Raiders keep theirs.
 * Whoever finds no way because of that and ends up on a bank may swim after all.
 */
public final class DryFeet {
    /** MineColonies' own costs for getting into the water and for every further block. */
    private static final double DIP = 24D, SWIM = 4D;
    private static final int MAY_SWIM_TICKS = 600;
    private static final Map<Entity, Long> SWIMMERS = new WeakHashMap<>();

    static void onJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide()) {
            ColonyHelper.safely("Dry feet", () -> teach(event.getEntity()));
        }
    }

    static void onEntityTick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof AbstractEntityCitizen citizen && !citizen.level().isClientSide() && (citizen.tickCount + citizen.getId()) % 10 == 0) {
            ColonyHelper.safely("Dry feet", () -> watch(citizen));
        }
    }

    public static void teach(Entity entity) {
        if (!HelperConfig.DRY_FEET.get()) {
            return;
        }
        if (entity instanceof Villager villager) {
            villager.setPathfindingMalus(PathType.WATER, HelperConfig.VILLAGER_WATER.get().floatValue());
            // Everything next to water, so also every bridge, normally counts as bad as the water itself.
            villager.setPathfindingMalus(PathType.WATER_BORDER, HelperConfig.VILLAGER_SHORE.get().floatValue());
        } else if (entity instanceof AbstractEntityCitizen citizen && citizen.getNavigation() instanceof AbstractAdvancedPathNavigate navigation) {
            navigation.getPathingOptions().withStartSwimCost(HelperConfig.COLONIST_DIP.get()).withSwimCost(HelperConfig.COLONIST_SWIM.get());
        }
    }

    /** A colonist's search gives up after a while. If it did so at a bank, water costs the normal price for half a minute. */
    private static void watch(AbstractEntityCitizen citizen) {
        if (!HelperConfig.DRY_FEET.get() || !(citizen.getNavigation() instanceof AbstractAdvancedPathNavigate navigation)) {
            return;
        }
        long now = citizen.level().getGameTime();
        Long until = SWIMMERS.get(citizen);
        if (until != null) {
            if (now >= until && !citizen.isInWater()) {
                SWIMMERS.remove(citizen);
                teach(citizen);
            }
            return;
        }
        PathResult<?> result = navigation.getPathResult();
        if (result != null && result.failedToReachDestination() && result.hasPath() && endsAtWater(citizen.level(), result.getPath())) {
            SWIMMERS.put(citizen, now + MAY_SWIM_TICKS);
            navigation.getPathingOptions().withStartSwimCost(DIP).withSwimCost(SWIM);
        }
    }

    /** Did a villager's way end on a bank? */
    public static boolean stoppedByWater(BlockGetter level, Mob mob, Path way) {
        return mob instanceof Villager && HelperConfig.DRY_FEET.get() && endsAtWater(level, way);
    }

    private static boolean endsAtWater(BlockGetter level, Path way) {
        if (way.getNodeCount() == 0) {
            return false;
        }
        BlockPos.MutableBlockPos spot = new BlockPos.MutableBlockPos();
        Node end = way.getEndNode();
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                for (int y = -2; y <= 0; y++) {
                    if (level.getFluidState(spot.set(end.x + x, end.y + y, end.z + z)).is(FluidTags.WATER)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** One search in which water costs a villager what Minecraft normally asks for it. */
    public static Path swimming(Mob mob, Supplier<Path> search) {
        mob.setPathfindingMalus(PathType.WATER, PathType.WATER.getMalus());
        try {
            return search.get();
        } finally {
            teach(mob);
        }
    }

    private DryFeet() {}
}
