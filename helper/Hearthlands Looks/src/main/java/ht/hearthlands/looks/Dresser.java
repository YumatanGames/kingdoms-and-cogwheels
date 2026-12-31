package ht.hearthlands.looks;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;

/** Server side: gives everybody their looks once, when they first appear, and new clothes when they grow up. */
public final class Dresser {
    static final String GENES = "hearthlands_genes";
    static final String DONE = "hearthlands_look";
    static final String FATHER = "hearthlands_parent1";
    static final String MOTHER = "hearthlands_parent2";
    static final String NEWBORN = "hearthlands_newborn";
    private static final int WAIT_FOR_PARENTS = 40;
    private static final double SAME_CLOTHES = 48D;
    /** Pictures of the pillagers and vindicators by skin tone: fair, tan, dark. */
    private static final int[][] ILLAGERS = {{6, 7, 8}, {3, 4, 5}, {1, 2}};

    private record Waiting(Entity entity, int until) {
    }

    private static final Queue<Waiting> QUEUE = new ConcurrentLinkedQueue<>();

    static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        Entity entity = event.getEntity();
        if (Names.unsettled(entity) || (People.isVillager(entity) || People.isIllager(entity)) && (!entity.getPersistentData().getBoolean(DONE) || misfit(entity) || entity.getPersistentData().contains("hearthlands_kept")))
            QUEUE.add(new Waiting(entity, entity.level().getServer().getTickCount() + WAIT_FOR_PARENTS));
    }

    /** One tick later, because the mod itself still fills in new villagers while they join. */
    static void onServerTick(ServerTickEvent.Post event) {
        if (QUEUE.isEmpty()) return;
        List<Waiting> now = new ArrayList<>();
        for (Waiting w; (w = QUEUE.poll()) != null; ) now.add(w);
        if (!Rules.ready()) return;
        for (Waiting w : now) safely(() -> {
            if (w.entity.isRemoved() || !(w.entity.level() instanceof ServerLevel level)) return;
            if (!People.isVillager(w.entity) && !People.isIllager(w.entity) || dress(level, (LivingEntity) w.entity, event.getServer().getTickCount() >= w.until)) Names.settle(level, w.entity);
            else QUEUE.add(w);
        });
    }

    /** Children grow up: other clothes, and a beard for some. Skins chosen by a player are not touched. */
    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % 100L != 41L) return;
        safely(() -> {
            for (Villager v : level.getEntities(EntityTypeTest.forClass(Villager.class), v -> People.isVillager(v) && v.getPersistentData().contains(GENES))) {
                wear(v);
                Names.repair(level, v);
                // The mod's children count as adults for the game, so they could have children themselves. A negative age stops that.
                if (v.getAge() >= 0 && People.age(v) != Genes.Age.ADULT) v.setAge(-2400);
            }
        });
    }

    private static void wear(Entity villager) {
        String now = People.path(villager);
        if (!now.isEmpty() && !now.startsWith(Genes.PREFIX)) return;
        Genes genes = genes(villager);
        if (genes == null) return;
        String right = genes.path(People.age(villager));
        if (!right.equals(now)) People.setPath(villager, right);
    }

    static void onServerStopped(ServerStoppedEvent event) {
        QUEUE.clear();
    }

    private static void safely(Runnable action) {
        try {
            action.run();
        } catch (Exception | LinkageError e) {
            HearthlandsLooks.LOG.error("Villager looks failed, skipping it this time", e);
        }
    }

    /** A villager from before who came back as the other sex: gets the same face, eyes and colours, and other hair. */
    private static boolean misfit(Entity entity) {
        if (!People.isVillager(entity)) return false;
        Genes g = genes(entity);
        return g != null && g.man() != People.man(entity);
    }

    /** What a normal villager was the last time this mod saw it, or what the name says; null when neither helps. */
    public static Boolean wasMan(Villager villager) {
        Genes g = genes(villager);
        if (g != null) return g.man();
        Boolean named = Names.man(villager);
        if (named != null) return named;
        // Last, because the mod gives normal villagers a random one for their voice.
        String gender = villager.getPersistentData().getString("slimpatch_gender");
        return gender.isEmpty() ? null : (Boolean) gender.equalsIgnoreCase("male");
    }

    /** Null for villagers without looks from this mod. */
    static Genes genes(Entity villager) {
        CompoundTag data = villager.getPersistentData();
        return data.contains(GENES) ? Genes.load(data.getCompound(GENES)) : null;
    }

    /** False when the parents are not dressed yet and there is still time to wait for them. */
    private static boolean dress(ServerLevel level, LivingEntity who, boolean late) {
        CompoundTag data = who.getPersistentData();
        Takeover.giveBack(who);
        RandomSource r = who.getRandom();
        if (misfit(who)) {
            Genes g = genes(who);
            return keep(who, Rules.child(g, g, People.man(who), r));
        }
        if (data.getBoolean(DONE)) return true;
        if (data.getBoolean(NEWBORN)) {
            data.remove(NEWBORN);
            People.startAsToddler(who, level.getGameTime());
        }
        if (People.isIllager(who)) {
            int[] skins = ILLAGERS[Rules.stranger(climate(level.getBiome(who.blockPosition())), true, r).skin() / 2];
            People.setIllagerSkin(who, skins[r.nextInt(skins.length)]);
            return done(data);
        }
        // Cured zombie villagers and villagers from a grave come back with their picture: read who they were from its name.
        String path = People.path(who);
        Genes known = Genes.read(path);
        if (known != null) return keep(who, known);
        if (data.getBoolean("slimpatch_restored") || data.contains("slimpatch_saved_data")) return done(data);
        if (!path.isEmpty() && !path.contains("/child/")) return done(data);

        boolean man = People.man(who);
        String home = origin(level, (Villager) who);
        List<Genes> parents = new ArrayList<>();
        for (String key : List.of(FATHER, MOTHER)) if (data.contains(key)) add(parents, Genes.load(data.getCompound(key)));
        if (parents.isEmpty()) {
            boolean waiting = false;
            for (UUID id : People.parents(who)) {
                Entity parent = level.getEntity(id);
                if (parent == null || !parent.getPersistentData().getBoolean(DONE)) waiting = true;
                else add(parents, genes(parent));
            }
            if (waiting && !late) return false;
        }
        Genes genes;
        if (parents.isEmpty()) genes = Rules.stranger(home, man, r);
        // Only one parent is a villager here; the other one, often a player, counts as somebody from around here.
        else genes = Rules.child(parents.get(0), parents.size() > 1 ? parents.get(1) : Rules.stranger(home, !parents.get(0).man(), r), man, r);

        Set<String> worn = Rules.set();
        for (Villager other : level.getEntitiesOfClass(Villager.class, who.getBoundingBox().inflate(SAME_CLOTHES), v -> v != who && People.isVillager(v) && People.man(v) == man)) {
            Genes g = genes(other);
            if (g != null) worn.add(g.clothes());
        }
        if (worn.contains(genes.clothes())) genes = genes.dressed(Rules.clothes(man, worn, r), genes.kidClothes());
        return keep(who, genes);
    }

    private static void add(List<Genes> list, Genes genes) {
        if (genes != null) list.add(genes);
    }

    private static boolean keep(LivingEntity who, Genes genes) {
        who.getPersistentData().put(GENES, genes.save());
        People.setPath(who, genes.path(People.age(who)));
        return done(who.getPersistentData());
    }

    private static boolean done(CompoundTag data) {
        data.putBoolean(DONE, true);
        return true;
    }

    /** Desert, snow and so on come from the villager's own type; the many modded biomes only know "plains", so there the land decides. */
    private static String origin(ServerLevel level, Villager villager) {
        ResourceLocation type = BuiltInRegistries.VILLAGER_TYPE.getKey(villager.getVillagerData().getType());
        if (Rules.hasClimate(type.toString())) return type.toString();
        boolean vanilla = type.getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE);
        if (vanilla && !type.getPath().equals("plains")) return type.getPath();
        Holder<Biome> biome = level.getBiome(villager.blockPosition());
        boolean vanillaLand = biome.unwrapKey().map(k -> k.location().getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE)).orElse(true);
        return vanilla && vanillaLand ? "plains" : climate(biome);
    }

    static String climate(Holder<Biome> biome) {
        if (biome.is(Tags.Biomes.IS_SNOWY) || biome.is(Tags.Biomes.IS_ICY)) return "snow";
        if (biome.is(Tags.Biomes.IS_JUNGLE)) return "jungle";
        if (biome.is(Tags.Biomes.IS_SWAMP)) return "swamp";
        if (biome.is(Tags.Biomes.IS_DESERT) || biome.is(Tags.Biomes.IS_BADLANDS)) return "desert";
        if (biome.is(Tags.Biomes.IS_SAVANNA)) return "savanna";
        if (biome.is(Tags.Biomes.IS_TAIGA) || biome.is(Tags.Biomes.IS_COLD_OVERWORLD)) return "taiga";
        if (biome.is(Tags.Biomes.IS_HOT_OVERWORLD)) return biome.is(Tags.Biomes.IS_DRY_OVERWORLD) ? "desert" : "savanna";
        ResourceLocation type = BuiltInRegistries.VILLAGER_TYPE.getKey(VillagerType.byBiome(biome));
        return type.getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE) ? type.getPath() : "plains";
    }

    /** Two villagers had a child: it is still a normal villager then, so it only gets a note about its parents. */
    public static void onBirth(Villager one, Villager two, Villager child) {
        if (!HearthlandsLooks.REBORN) return;
        CompoundTag data = child.getPersistentData();
        // Without this the mod may give the newborn a spouse and children of its own.
        data.putBoolean("slimpatch_skip_natural_family_spawn", true);
        data.putBoolean(NEWBORN, true);
        if (one.getPersistentData().contains(GENES)) data.put(FATHER, one.getPersistentData().getCompound(GENES).copy());
        if (two.getPersistentData().contains(GENES)) data.put(MOTHER, two.getPersistentData().getCompound(GENES).copy());
        Names.onBirth(one, two, child);
    }

    private Dresser() {}
}
