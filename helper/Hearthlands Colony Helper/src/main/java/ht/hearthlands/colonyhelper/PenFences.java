package ht.hearthlands.colonyhelper;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Animals close to a fence can't get onto a full block, so pens made of fences and blocks hold them. Mules, for example, jump
 * higher than a fence as soon as a block is in their way. Half blocks are fine. Ridden animals, animals on a player's lead and
 * pets that follow somebody are left alone.
 */
public final class PenFences {
    public static final TagKey<Block> FENCES = TagKey.create(Registries.BLOCK, id("pen_fences"));
    /** Cows and most others step this high anyway; horses, camels and big animals higher. */
    public static final double STEP = 0.6D;
    /** Upward speed of a jump that rises 0.7 blocks. */
    private static final double HOP = 0.3D;
    private static final ResourceLocation MODIFIER = id("near_fence");
    private static final int UP_AND_DOWN = 3, EVERY = 10, LOOK_AGAIN = 100;
    private static final short[] NONE = {};

    /** Where the fences of 16x16x16 blocks are, and until when that is believed. */
    private record Seen(long until, short[] fences) {}
    private static final Map<ServerLevel, Long2ObjectOpenHashMap<Seen>> SEEN = new WeakHashMap<>();

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ColonyHelper.MOD_ID, path);
    }

    static void onEntityTick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof Animal animal && (animal.tickCount + animal.getId()) % EVERY == 0 && !animal.level().isClientSide()) {
            ColonyHelper.safely("Pen fences", () -> watch(animal));
        }
    }

    static void onJump(LivingEvent.LivingJumpEvent event) {
        if (event.getEntity() instanceof Animal animal && !animal.level().isClientSide()) {
            ColonyHelper.safely("Pen fences", () -> {
                Vec3 speed = animal.getDeltaMovement();
                if (speed.y > HOP && holds(animal)) animal.setDeltaMovement(speed.x, HOP, speed.z);
            });
        }
    }

    static void onServerStopped(ServerStoppedEvent event) {
        SEEN.clear();
    }

    private static void watch(Animal animal) {
        boolean held = holds(animal);
        AttributeInstance step = animal.getAttribute(Attributes.STEP_HEIGHT);
        if (step != null) {
            boolean low = step.hasModifier(MODIFIER);
            if (held && !low && step.getValue() > STEP) {
                step.addTransientModifier(new AttributeModifier(MODIFIER, STEP / step.getValue() - 1D, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            } else if (!held && low) {
                step.removeModifier(MODIFIER);
            }
        }
        // Goats and frogs leap without a normal jump. They only do it when this is over.
        Brain<?> brain = animal.getBrain();
        if (held && brain.checkMemory(MemoryModuleType.LONG_JUMP_COOLDOWN_TICKS, MemoryStatus.REGISTERED)
                && brain.getMemory(MemoryModuleType.LONG_JUMP_COOLDOWN_TICKS).orElse(0) < 2 * EVERY) {
            brain.setMemory(MemoryModuleType.LONG_JUMP_COOLDOWN_TICKS, 4 * EVERY);
        }
    }

    /** Is this animal kept from climbing where it stands now? */
    public static boolean holds(Animal animal) {
        return holds(animal, animal.blockPosition());
    }

    /** Would it be, if it stood there? */
    public static boolean holds(Animal animal, BlockPos at) {
        return HelperConfig.PENS.get() && animal.level() instanceof ServerLevel level && level.getServer().isSameThread() && onItsOwn(animal) && fenceNear(level, at);
    }

    private static boolean onItsOwn(Animal animal) {
        if (animal.getControllingPassenger() != null || animal.hasPassenger(p -> p instanceof Player) || animal.getLeashHolder() instanceof Player) return false;
        return !(animal instanceof TamableAnimal pet && pet.isTame() && !pet.isOrderedToSit());
    }

    public static boolean fenceNear(ServerLevel level, BlockPos at) {
        int range = HelperConfig.PEN_RANGE.get();
        for (int sx = at.getX() - range >> 4; sx <= at.getX() + range >> 4; sx++) {
            for (int sz = at.getZ() - range >> 4; sz <= at.getZ() + range >> 4; sz++) {
                for (int sy = at.getY() - UP_AND_DOWN >> 4; sy <= at.getY() + UP_AND_DOWN >> 4; sy++) {
                    for (short fence : fences(level, sx, sy, sz)) {
                        if (Math.abs((sx << 4) + (fence & 15) - at.getX()) <= range && Math.abs((sz << 4) + (fence >> 4 & 15) - at.getZ()) <= range
                                && Math.abs((sy << 4) + (fence >> 8 & 15) - at.getY()) <= UP_AND_DOWN) return true;
                    }
                }
            }
        }
        return false;
    }

    private static short[] fences(ServerLevel level, int sx, int sy, int sz) {
        Long2ObjectOpenHashMap<Seen> seen = SEEN.computeIfAbsent(level, l -> new Long2ObjectOpenHashMap<>());
        long key = SectionPos.asLong(sx, sy, sz), now = level.getGameTime();
        Seen known = seen.get(key);
        if (known != null && now < known.until && known.until - now <= LOOK_AGAIN + EVERY) return known.fences;
        LevelChunk chunk = level.getChunkSource().getChunkNow(sx, sz);
        int index = level.getSectionIndexFromSectionY(sy);
        if (chunk == null || index < 0 || index >= chunk.getSectionsCount()) return NONE;
        if (seen.size() > 4096) seen.values().removeIf(s -> now >= s.until);
        short[] found = look(chunk.getSection(index));
        // Not all at the same moment.
        seen.put(key, new Seen(now + LOOK_AGAIN + (sx + sy + sz & 7), found));
        return found;
    }

    private static short[] look(LevelChunkSection section) {
        if (section.hasOnlyAir() || !section.maybeHas(state -> state.is(FENCES))) return NONE;
        short[] found = new short[4096];
        int n = 0;
        for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            if (section.getBlockState(x, y, z).is(FENCES)) found[n++] = (short) (y << 8 | z << 4 | x);
        }
        return java.util.Arrays.copyOf(found, n);
    }

    private PenFences() {}
}
