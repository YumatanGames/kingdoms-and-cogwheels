package ht.hearthlands.colonyhelper;

import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.buildingextensions.IBuildingExtension;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.core.colony.buildingextensions.FarmField;
import com.minecolonies.core.colony.buildingextensions.PlantationField;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Tuple;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerSetSpawnEvent;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Lets normal villagers live inside a colony without getting in the colonists' way: they skip
 * beds, job blocks and bells inside huts, the last bed of every player, and colony fields, and
 * they stay near the huts. Works for every mob that extends Villager.
 */
public final class VillagerRules {
    private static final int LOOK_EVERY = 40;
    private static final int MAX_BOX = 160;
    private static final String COLONY_TAG = "hearthlands_colony";
    private static final List<MemoryModuleType<GlobalPos>> CLAIMS =
            List.of(MemoryModuleType.HOME, MemoryModuleType.JOB_SITE, MemoryModuleType.POTENTIAL_JOB_SITE, MemoryModuleType.MEETING_POINT);

    private record Zone(int colony, List<BlockPos> huts, List<BoundingBox> inside, List<BoundingBox> fields) {
    }

    private static final Map<ResourceKey<Level>, List<Zone>> ZONES = new HashMap<>();
    private static final Set<UUID> LED = new HashSet<>();

    private VillagerRules() {
    }

    // ---- what villagers may not use ------------------------------------------------------

    /** Beds, job blocks and bells at this spot belong to the colony or to a player. */
    public static boolean offLimits(ServerLevel level, BlockPos pos) {
        if (!HelperConfig.VILLAGERS.get()) return false;
        try {
            for (Zone zone : ZONES.getOrDefault(level.dimension(), List.of())) {
                for (BoundingBox box : zone.inside) if (box.isInside(pos)) return true;
                for (BoundingBox box : zone.fields) if (box.isInside(pos)) return true;
            }
            return PlayerBeds.of(level).has(level, pos);
        } catch (Exception | LinkageError e) {
            ColonyHelper.LOG.error("Villager rules failed at {}", pos, e);
            return false;
        }
    }

    /** A villager who lives in a colony also ignores everything far away from its huts. */
    public static boolean mayClaim(ServerLevel level, Villager villager, BlockPos pos) {
        if (offLimits(level, pos)) return false;
        if (!HelperConfig.VILLAGERS.get() || !villager.getPersistentData().contains(COLONY_TAG)) return true;
        int colony = villager.getPersistentData().getInt(COLONY_TAG);
        double range = HelperConfig.VILLAGER_RANGE.get();
        for (Zone zone : ZONES.getOrDefault(level.dimension(), List.of())) {
            if (zone.colony != colony) continue;
            for (BoundingBox hut : zone.inside) if (away(hut, pos.getX(), pos.getZ()) <= range) return onLand(level, colony, pos);
            return false;
        }
        return true;
    }

    /** Farmer villagers leave these crops and this farmland alone. */
    public static boolean colonyField(ServerLevel level, BlockPos pos) {
        if (!HelperConfig.VILLAGERS.get()) return false;
        for (Zone zone : ZONES.getOrDefault(level.dimension(), List.of())) {
            for (BoundingBox box : zone.fields) if (box.isInside(pos)) return true;
            for (BoundingBox box : zone.inside) if (box.isInside(pos)) return true;
        }
        return false;
    }

    // ---- keeping the list of huts and fields up to date -----------------------------------

    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % LOOK_EVERY != 7L) return;
        if (!HelperConfig.VILLAGERS.get()) {
            ZONES.clear();
            return;
        }
        ColonyHelper.safely("Villager rules", () -> {
            readColonies(level);
            if (ZONES.getOrDefault(level.dimension(), List.of()).isEmpty() && PlayerBeds.of(level).isEmpty()) return;
            for (Villager villager : level.getEntities(EntityTypeTest.forClass(Villager.class), v -> v.isAlive() && !v.isRemoved())) {
                ColonyHelper.safely("Villager rules for one villager", () -> look(level, villager));
            }
        });
    }

    private static void readColonies(ServerLevel level) {
        List<Zone> zones = new ArrayList<>();
        int margin = HelperConfig.FIELD_MARGIN.get();
        for (IColony colony : IColonyManager.getInstance().getColonies(level)) {
            List<BlockPos> huts = new ArrayList<>();
            List<BoundingBox> inside = new ArrayList<>();
            List<BoundingBox> fields = new ArrayList<>();
            for (IBuilding building : colony.getServerBuildingManager().getBuildings().values()) {
                huts.add(building.getPosition());
                inside.add(box(building));
            }
            for (IBuildingExtension field : colony.getServerBuildingManager().getBuildingExtensions(f -> true)) fields.add(box(field, margin));
            if (!huts.isEmpty()) zones.add(new Zone(colony.getID(), huts, inside, fields));
        }
        ZONES.put(level.dimension(), zones);
    }

    private static BoundingBox box(IBuilding building) {
        BlockPos pos = building.getPosition();
        Tuple<BlockPos, BlockPos> corners = building.getCorners();
        if (corners != null && corners.getA() != null && corners.getB() != null) {
            BoundingBox box = BoundingBox.fromCorners(corners.getA(), corners.getB());
            // A hut block that was never built has no real corners yet.
            if (box.isInside(pos) && box.getXSpan() <= MAX_BOX && box.getZSpan() <= MAX_BOX && box.getXSpan() > 1) return box;
        }
        return new BoundingBox(pos).inflatedBy(3);
    }

    private static BoundingBox box(IBuildingExtension field, int margin) {
        BlockPos pos = field.getPosition();
        if (field instanceof FarmField farm) {
            return new BoundingBox(
                    pos.getX() - farm.getRadius(Direction.WEST) - margin, pos.getY() - 3, pos.getZ() - farm.getRadius(Direction.NORTH) - margin,
                    pos.getX() + farm.getRadius(Direction.EAST) + margin, pos.getY() + 4, pos.getZ() + farm.getRadius(Direction.SOUTH) + margin);
        }
        BoundingBox box = new BoundingBox(pos);
        if (field instanceof PlantationField plantation) for (BlockPos p : plantation.getWorkingPositions()) box.encapsulate(p);
        return box.inflatedBy(margin);
    }

    // ---- one villager ----------------------------------------------------------------------

    private static void look(ServerLevel level, Villager villager) {
        for (MemoryModuleType<GlobalPos> claim : CLAIMS) {
            villager.getBrain().getMemory(claim).ifPresent(at -> {
                if (!at.dimension().equals(level.dimension()) || mayClaim(level, villager, at.pos())) return;
                if (claim == MemoryModuleType.HOME && villager.isSleeping()) villager.stopSleeping();
                villager.releasePoi(claim);
                villager.getBrain().eraseMemory(claim);
            });
        }
        stayNear(villager);
    }

    private static void stayNear(Villager villager) {
        int range = HelperConfig.VILLAGER_RANGE.get();
        CompoundTag data = villager.getPersistentData();
        List<Zone> zones = ZONES.getOrDefault(villager.level().dimension(), List.of());
        Zone mine = null;
        BlockPos nearest = null;
        BoundingBox walls = null;
        double best = Double.MAX_VALUE;
        boolean member = data.contains(COLONY_TAG);
        for (Zone zone : zones) {
            if (member && zone.colony != data.getInt(COLONY_TAG)) continue;
            for (int i = 0; i < zone.huts.size(); i++) {
                double distance = away(zone.inside.get(i), villager.getX(), villager.getZ());
                if (distance < best) {
                    best = distance;
                    nearest = zone.huts.get(i);
                    walls = zone.inside.get(i);
                    mine = zone;
                }
            }
        }
        if (mine == null) {
            // The colony is gone, or this villager lives nowhere near one.
            if (member) free(villager);
            return;
        }
        double distance = best;
        // The game only knows a circle around one spot, so it reaches from the hut block past the farthest wall.
        int circle = range + Math.max(walls.getXSpan(), walls.getZSpan());
        if (villager.isPassenger() || villager.isLeashed() || followsPlayer(villager)) {
            LED.add(villager.getUUID());
            villager.clearRestriction();
            return;
        }
        boolean led = LED.remove(villager.getUUID());
        // The border is the colony's own land, or this many blocks from the huts, whichever comes first.
        if (distance <= range && onLand((ServerLevel) villager.level(), mine.colony, villager.blockPosition())) {
            data.putInt(COLONY_TAG, mine.colony);
            villager.restrictTo(nearest, circle);
        } else if (member && led) {
            // A player took this villager somewhere else on purpose.
            free(villager);
        } else if (member) {
            villager.restrictTo(nearest, circle);
            villager.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(nearest, 0.6F, Math.max(4, range / 2)));
        }
    }

    /** Whether the colony has claimed this spot. Never loads a chunk for it. */
    private static boolean onLand(ServerLevel level, int colony, BlockPos pos) {
        if (!level.isLoaded(pos)) return true;
        IColony owner = IColonyManager.getInstance().getColonyByWorld(colony, level);
        return owner == null || owner.isCoordInColony(level, pos);
    }

    /** Blocks between a spot and the nearest wall of a hut, 0 inside. Measured from the walls, so a big hut has no smaller border. */
    static double away(BoundingBox box, double x, double z) {
        double dx = Math.max(0D, Math.max(box.minX() - x, x - box.maxX() - 1D));
        double dz = Math.max(0D, Math.max(box.minZ() - z, z - box.maxZ() - 1D));
        return Math.sqrt(dx * dx + dz * dz);
    }

    private static void free(Villager villager) {
        villager.getPersistentData().remove(COLONY_TAG);
        villager.clearRestriction();
    }

    // ---- Villagers Reborn: "follow me" and "stay here" --------------------------------------

    private static Method command;
    private static boolean commandLooked;

    private static boolean followsPlayer(Villager villager) {
        if (!commandLooked) {
            commandLooked = true;
            try {
                command = Class.forName("com.javic.slimpatch.entity.CommandableVillager").getMethod("getCommandState");
            } catch (ReflectiveOperationException | LinkageError e) {
                command = null;
            }
        }
        if (command == null || !command.getDeclaringClass().isInstance(villager)) return false;
        try {
            return command.invoke(villager) instanceof Enum<?> state && !state.name().equals("NONE");
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    // ---- beds of players -------------------------------------------------------------------

    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.getRespawnPosition() != null) {
            remember(player, player.server.getLevel(player.getRespawnDimension()), player.getRespawnPosition());
        }
    }

    static void onSetSpawn(PlayerSetSpawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getNewSpawn() != null) {
            remember(player, player.server.getLevel(event.getSpawnLevel()), event.getNewSpawn());
        }
    }

    static void onWakeUp(PlayerWakeUpEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) player.getSleepingPos().ifPresent(pos -> remember(player, player.serverLevel(), pos));
    }

    static void remember(Player player, ServerLevel level, BlockPos pos) {
        // Respawn anchors and commands also set a spawn; those are no beds, so the last bed stays.
        if (level != null && level.isLoaded(pos) && level.getBlockState(pos).getBlock() instanceof BedBlock) {
            PlayerBeds.of(level).put(player.getUUID(), GlobalPos.of(level.dimension(), pos.immutable()));
        }
    }

    static void onServerStopped(ServerStoppedEvent event) {
        ZONES.clear();
        LED.clear();
    }

    /** Saved with the world, so a player's bed is also safe while they are offline. */
    static final class PlayerBeds extends SavedData {
        private static final String NAME = "hearthlands_player_beds";
        private final Map<UUID, GlobalPos> beds = new HashMap<>();

        static PlayerBeds of(ServerLevel level) {
            return level.getServer().overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(PlayerBeds::new, PlayerBeds::load), NAME);
        }

        boolean isEmpty() {
            return beds.isEmpty();
        }

        void put(UUID player, GlobalPos bed) {
            if (!bed.equals(beds.put(player, bed))) setDirty();
        }

        boolean has(ServerLevel level, BlockPos pos) {
            for (GlobalPos bed : beds.values()) {
                // Either half of the bed counts.
                if (bed.dimension().equals(level.dimension()) && bed.pos().getY() == pos.getY() && bed.pos().distManhattan(pos) <= 1) return true;
            }
            return false;
        }

        private static PlayerBeds load(CompoundTag tag, HolderLookup.Provider registries) {
            PlayerBeds data = new PlayerBeds();
            for (String key : tag.getAllKeys()) {
                GlobalPos.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, tag.get(key)).result().ifPresent(bed -> data.beds.put(UUID.fromString(key), bed));
            }
            return data;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            beds.forEach((player, bed) -> GlobalPos.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, bed).result().ifPresent(t -> tag.put(player.toString(), t)));
            return tag;
        }
    }
}
