package ht.hearthlands.colonyhelper;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.colony.jobs.IJob;
import com.minecolonies.api.colony.jobs.ModJobs;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.core.colony.buildings.modules.AnimalHerdingModule;
import com.minecolonies.core.colony.jobs.JobLumberjack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.items.ItemHandlerHelper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Items are marked at the moment they drop, with where they came from: an animal type, a crop or
 * a tree a forester cut. Only the colonist with the matching job pulls them in. There is no item
 * list, so changed loot tables and new animals work by themselves. Anything a player drops,
 * kills, shears or breaks is never marked.
 */
final class Magnet {
    static final String KEY = "HearthlandsFor";
    static final String NOBODY = "none";
    static final String FARM = "farm";
    static final String FOREST = "forest";
    static final String ANIMAL = "animal|";

    /** Items are taken from here, further out than MineColonies' own pickup, which can delete eggs. */
    private static final double GRAB_DISTANCE = 3.2D;
    private static final double SPEED = 0.45D;
    private static final int SCAN_TICKS = 5;
    private static final int STUCK_TICKS = 20;
    private static final int WALK_BACK_TICKS = 200;
    private static final double WALK_BACK_RANGE = 64D;

    private static final Set<ItemEntity> TRACKED = ConcurrentHashMap.newKeySet();
    private static final Map<ItemEntity, Pull> PULLS = new HashMap<>();
    private static final Map<ResourceKey<Level>, List<Cut>> CUTS = new HashMap<>();
    private static final Map<Integer, Long> TOUCHED_BY_PLAYER = new HashMap<>();
    private static final Map<String, Boolean> HERDS = new HashMap<>();

    private record Cut(BlockPos pos, long time, boolean forester) {}

    private record Worker(AbstractEntityCitizen citizen, IBuilding building, boolean forester, boolean farmer, boolean idle) {}

    private static final class Pull {
        final AbstractEntityCitizen citizen;
        double best = Double.MAX_VALUE;
        int stuck;

        Pull(AbstractEntityCitizen citizen) {
            this.citizen = citizen;
        }
    }

    // ---- marking -------------------------------------------------------------------------

    static void onLivingDrops(LivingDropsEvent event) {
        if (!HelperConfig.MAGNET.get()) return;
        if (!(event.getEntity() instanceof Animal animal) || !(animal.level() instanceof ServerLevel)) return;
        boolean mine = isPlayers(event.getSource().getEntity()) || isPlayers(animal.getKillCredit());
        String mark = mine ? NOBODY : ANIMAL + EntityType.getKey(animal.getType());
        for (ItemEntity drop : event.getDrops()) mark(drop, mark);
    }

    static void onBlockDrops(BlockDropsEvent event) {
        if (!HelperConfig.MAGNET.get() || event.getDrops().isEmpty() || isPlayers(event.getBreaker())) return;
        ServerLevel level = event.getLevel();
        BlockPos pos = event.getPos();
        BlockState state = event.getState();

        if (state.is(BlockTags.CROPS)) {
            boolean playerThere = level.players().stream().anyMatch(p -> isPlayers(p) && p.blockPosition().closerThan(pos, 8D));
            if (!playerThere && IColonyManager.getInstance().getColonyByPosFromWorld(level, pos) != null) {
                for (ItemEntity drop : event.getDrops()) mark(drop, FARM);
            }
        } else if (fromTree(state, event.getDrops()) && foresterCutNear(level, pos)) {
            for (ItemEntity drop : event.getDrops()) mark(drop, FOREST);
        }
    }

    /** Eggs, feathers, wool and scutes: Entity.spawnAtLocation puts them at exactly the animal's x and z. */
    static void onJoin(EntityJoinLevelEvent event) {
        if (!(event.getEntity() instanceof ItemEntity item) || !(event.getLevel() instanceof ServerLevel level)) return;
        if (!HelperConfig.MAGNET.get()) return;
        if (!event.loadedFromDisk() && markOf(item).isEmpty() && item.getOwner() == null) {
            for (Animal animal : level.getEntitiesOfClass(Animal.class, item.getBoundingBox().inflate(0.5D, 2.5D, 0.5D))) {
                if (animal.getX() != item.getX() || animal.getZ() != item.getZ()) continue;
                Long touched = TOUCHED_BY_PLAYER.get(animal.getId());
                boolean mine = touched != null && level.getGameTime() - touched <= 1L;
                mark(item, mine ? NOBODY : ANIMAL + EntityType.getKey(animal.getType()));
                break;
            }
        }
        String mark = markOf(item);
        if (!mark.isEmpty() && !mark.equals(NOBODY)) TRACKED.add(item);
    }

    static void onPlayerUsesAnimal(PlayerInteractEvent.EntityInteract event) {
        if (event.getLevel().isClientSide || !isPlayers(event.getEntity()) || !(event.getTarget() instanceof Animal)) return;
        TOUCHED_BY_PLAYER.put(event.getTarget().getId(), event.getLevel().getGameTime());
    }

    static void onPlayerBreaksLog(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !isPlayers(event.getPlayer())) return;
        if (event.getState().is(BlockTags.LOGS)) addCut(level, event.getPos(), false);
    }

    static String markOf(ItemEntity item) {
        return item.getPersistentData().getString(KEY);
    }

    private static void mark(ItemEntity item, String mark) {
        item.getPersistentData().putString(KEY, mark);
        if (!mark.equals(NOBODY)) item.lifespan = Math.max(item.lifespan, HelperConfig.ITEM_MINUTES.get() * 1200);
    }

    /** MineColonies herders with the looting research kill through a FakePlayer: that is not a player. */
    private static boolean isPlayers(Entity entity) {
        if (entity instanceof Player) return !(entity instanceof FakePlayer);
        return entity instanceof OwnableEntity pet && pet.getOwner() instanceof Player owner && !(owner instanceof FakePlayer);
    }

    // ---- trees ---------------------------------------------------------------------------

    private static boolean fromTree(BlockState state, List<ItemEntity> drops) {
        if (state.is(BlockTags.LEAVES)) return true;
        List<? extends String> extra = HelperConfig.EXTRA_TREE_ITEMS.get();
        for (ItemEntity drop : drops) {
            ItemStack stack = drop.getItem();
            if (stack.is(ItemTags.SAPLINGS) || stack.has(DataComponents.FOOD)) return true;
            if (!extra.isEmpty() && extra.contains(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString())) return true;
        }
        return false;
    }

    static void addCut(ServerLevel level, BlockPos pos, boolean forester) {
        List<Cut> cuts = CUTS.computeIfAbsent(level.dimension(), k -> new ArrayList<>());
        cuts.removeIf(c -> c.forester == forester && c.pos.closerThan(pos, 3D));
        cuts.add(new Cut(pos.immutable(), level.getGameTime(), forester));
        long oldest = level.getGameTime() - HelperConfig.TREE_MINUTES.get() * 1200L;
        cuts.removeIf(c -> c.time < oldest);
    }

    /** True when the nearest tree cut lately was cut by a forester and not by a player. */
    private static boolean foresterCutNear(ServerLevel level, BlockPos pos) {
        long oldest = level.getGameTime() - HelperConfig.TREE_MINUTES.get() * 1200L;
        Cut nearest = null;
        double best = 14D * 14D;
        for (Cut cut : CUTS.getOrDefault(level.dimension(), List.of())) {
            int dy = pos.getY() - cut.pos.getY();
            if (cut.time < oldest || dy < -6 || dy > 48) continue;
            double dx = pos.getX() - cut.pos.getX();
            double dz = pos.getZ() - cut.pos.getZ();
            double dist = dx * dx + dz * dz;
            if (dist < best) {
                best = dist;
                nearest = cut;
            }
        }
        return nearest != null && nearest.forester;
    }

    // ---- pulling -------------------------------------------------------------------------

    static void onServerTick(ServerTickEvent.Post event) {
        if (!HelperConfig.MAGNET.get()) return;
        int tick = event.getServer().getTickCount();
        if (tick % 20 == 0) ColonyHelper.safely("Watching foresters", () -> event.getServer().getAllLevels().forEach(Magnet::watchForesters));
        if (tick % 1200 == 0) TOUCHED_BY_PLAYER.clear();
        if (tick % SCAN_TICKS == 0 && !TRACKED.isEmpty()) {
            TRACKED.removeIf(Entity::isRemoved);
            ColonyHelper.safely("Item magnet", () -> event.getServer().getAllLevels().forEach(level -> assign(level, tick)));
        }
        if (!PULLS.isEmpty()) ColonyHelper.safely("Item magnet", Magnet::pull);
    }

    private static void watchForesters(ServerLevel level) {
        for (IColony colony : IColonyManager.getInstance().getColonies(level)) {
            for (ICitizenData data : colony.getCitizenManager().getCitizens()) {
                if (data.getJob() instanceof JobLumberjack job && job.getTree() != null) addCut(level, job.getTree().getLocation(), true);
            }
        }
    }

    private static void assign(ServerLevel level, int tick) {
        List<ItemEntity> items = new ArrayList<>();
        for (ItemEntity item : TRACKED) {
            if (item.level() == level && item.isAlive() && !PULLS.containsKey(item)) items.add(item);
        }
        if (items.isEmpty()) return;
        List<Worker> workers = workers(level);
        if (workers.isEmpty()) return;

        double range = HelperConfig.MAGNET_RANGE.get();
        List<Worker> walking = new ArrayList<>();
        for (ItemEntity item : items) {
            String mark = markOf(item);
            Worker nearest = null;
            double best = Double.MAX_VALUE;
            for (Worker worker : workers) {
                double dist = worker.citizen.distanceToSqr(item);
                if (dist >= best || !wants(worker, mark, level)) continue;
                best = dist;
                nearest = worker;
            }
            if (nearest == null) continue;
            if (best <= range * range) {
                if (hasRoom(nearest.citizen, item.getItem())) PULLS.put(item, new Pull(nearest.citizen));
            } else if (nearest.forester && nearest.idle && tick % WALK_BACK_TICKS == 0 && best <= WALK_BACK_RANGE * WALK_BACK_RANGE
                    && !walking.contains(nearest) && hasRoom(nearest.citizen, item.getItem())) {
                walking.add(nearest);
                nearest.citizen.getNavigation().moveTo(item.getX(), item.getY(), item.getZ(), 1.0D);
            }
        }
    }

    private static List<Worker> workers(ServerLevel level) {
        List<Worker> out = new ArrayList<>();
        for (IColony colony : IColonyManager.getInstance().getColonies(level)) {
            for (ICitizenData data : colony.getCitizenManager().getCitizens()) {
                IJob<?> job = data.getJob();
                IBuilding building = data.getWorkBuilding();
                if (job == null || building == null) continue;
                AbstractEntityCitizen citizen = data.getEntity().orElse(null);
                if (citizen == null || !citizen.isAlive() || citizen.level() != level || citizen.getCitizenSleepHandler().isAsleep()) continue;
                boolean forester = job instanceof JobLumberjack;
                boolean farmer = ModJobs.FARMER_ID.equals(job.getJobRegistryEntry().getKey());
                if (!forester && !farmer && building.getModulesByType(AnimalHerdingModule.class).isEmpty()) continue;
                boolean idle = forester && ((JobLumberjack) job).getTree() == null && citizen.getNavigation().isDone();
                out.add(new Worker(citizen, building, forester, farmer, idle));
            }
        }
        return out;
    }

    private static boolean wants(Worker worker, String mark, ServerLevel level) {
        if (mark.equals(FOREST)) return worker.forester;
        if (mark.equals(FARM)) return worker.farmer;
        return mark.startsWith(ANIMAL) && herds(worker.building, mark.substring(ANIMAL.length()), level);
    }

    /** Asks the hut itself whether it keeps this animal, with a throwaway animal that never enters the world. */
    static boolean herds(IBuilding building, String typeId, ServerLevel level) {
        List<AnimalHerdingModule> modules = building.getModulesByType(AnimalHerdingModule.class);
        if (modules.isEmpty()) return false;
        String key = building.getBuildingType().getRegistryName() + "|" + typeId;
        return HERDS.computeIfAbsent(key, k -> {
            ResourceLocation id = ResourceLocation.tryParse(typeId);
            if (id == null) return false;
            Entity sample = BuiltInRegistries.ENTITY_TYPE.get(id).create(level);
            if (!(sample instanceof Animal animal)) return false;
            for (AnimalHerdingModule module : modules) if (module.isCompatible(animal)) return true;
            return false;
        });
    }

    private static boolean hasRoom(AbstractEntityCitizen citizen, ItemStack stack) {
        return ItemHandlerHelper.insertItem(citizen.getInventoryCitizen(), stack.copy(), true).getCount() < stack.getCount();
    }

    private static void pull() {
        double range = HelperConfig.MAGNET_RANGE.get() + 4D;
        Iterator<Map.Entry<ItemEntity, Pull>> it = PULLS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<ItemEntity, Pull> entry = it.next();
            ItemEntity item = entry.getKey();
            Pull pull = entry.getValue();
            AbstractEntityCitizen citizen = pull.citizen;
            if (!item.isAlive() || !citizen.isAlive() || citizen.level() != item.level()) {
                it.remove();
                continue;
            }
            Vec3 way = citizen.position().add(0D, 0.8D, 0D).subtract(item.position());
            double dist = way.length();
            if (dist > range) {
                it.remove();
                continue;
            }
            if (dist < pull.best - 0.1D) {
                pull.best = dist;
                pull.stuck = 0;
            } else {
                pull.stuck++;
            }
            // A fence or wall in the way: hand it over instead of leaving it stuck there.
            if (dist <= GRAB_DISTANCE || pull.stuck > STUCK_TICKS) {
                it.remove();
                collect(citizen, item);
                continue;
            }
            item.setPickUpDelay(5);
            item.setDeltaMovement(way.scale(SPEED / dist).add(0D, 0.04D, 0D));
            item.hasImpulse = true;
        }
    }

    private static void collect(AbstractEntityCitizen citizen, ItemEntity item) {
        ItemStack stack = item.getItem();
        int before = stack.getCount();
        ItemStack rest = ItemHandlerHelper.insertItem(citizen.getInventoryCitizen(), stack.copy(), false);
        int taken = before - rest.getCount();
        if (taken <= 0) return;
        citizen.take(item, taken);
        if (rest.isEmpty()) {
            item.discard();
        } else {
            item.setItem(rest.copy());
        }
    }

    static void onServerStopped(ServerStoppedEvent event) {
        TRACKED.clear();
        PULLS.clear();
        CUTS.clear();
        TOUCHED_BY_PLAYER.clear();
        HERDS.clear();
    }

    private Magnet() {}
}
