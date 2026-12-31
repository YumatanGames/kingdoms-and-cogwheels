package ht.hearthlands.looks;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.RandomSource;
import net.minecraft.util.profiling.ProfilerFiller;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The shares from data/any_mod/villager_looks/*.json, and how new people and children are put together. */
public final class Rules extends SimpleJsonResourceReloadListener {
    static final List<String> TONES = List.of("fair", "tan", "dark");
    private static final Map<String, Map<String, Integer>> TABLES = new LinkedHashMap<>();
    private static final Map<String, Integer> CHANCES = new LinkedHashMap<>();

    Rules() {
        super(new Gson(), "villager_looks");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        TABLES.clear();
        CHANCES.clear();
        files.forEach((id, element) -> {
            try {
                JsonObject json = element.getAsJsonObject();
                for (String table : List.of("biomes", "hair", "eyes")) for (var e : json.getAsJsonObject(table).entrySet()) {
                    Map<String, Integer> shares = new LinkedHashMap<>();
                    for (var s : e.getValue().getAsJsonObject().entrySet()) if (known(table, s.getKey())) shares.put(s.getKey(), Math.max(0, s.getValue().getAsInt()));
                    TABLES.put(table + "/" + e.getKey(), shares);
                }
                for (var e : json.getAsJsonObject("chances").entrySet()) CHANCES.put(e.getKey(), e.getValue().getAsInt());
            } catch (RuntimeException e) {
                HearthlandsLooks.LOG.error("Could not read the villager looks in {}", id, e);
            }
        });
    }

    private static boolean known(String table, String name) {
        boolean ok = switch (table) {
            case "biomes" -> TONES.contains(name);
            case "hair" -> Parts.HAIR.containsKey(name);
            default -> Parts.EYES.containsKey(name);
        };
        if (!ok) HearthlandsLooks.LOG.warn("Unknown name in the villager looks: {} {}", table, name);
        return ok;
    }

    static boolean ready() {
        return TABLES.containsKey("biomes/plains");
    }

    static boolean hasClimate(String climate) {
        return TABLES.containsKey("biomes/" + climate);
    }

    private static boolean chance(String name, RandomSource r) {
        return r.nextInt(100) < CHANCES.getOrDefault(name, 0);
    }

    private static String roll(String table, String name, String otherwise, RandomSource r) {
        Map<String, Integer> shares = TABLES.get(table + "/" + name);
        int all = shares == null ? 0 : shares.values().stream().mapToInt(i -> i).sum();
        if (all <= 0) return otherwise;
        int n = r.nextInt(all);
        for (var e : shares.entrySet()) if ((n -= e.getValue()) < 0) return e.getKey();
        return otherwise;
    }

    private static String pick(List<String> list, RandomSource r) {
        return list.get(r.nextInt(list.size()));
    }

    static String tone(int skin) {
        return TONES.get(skin / 2);
    }

    /** Somebody new from this climate. */
    static Genes stranger(String climate, boolean man, RandomSource r) {
        String tone = roll("biomes", climate, "fair", r);
        int skin = TONES.indexOf(tone) * 2 + r.nextInt(2);
        String style = man && chance("bald", r) ? "bald" : chance("curly_" + tone, r) ? "curly" : "plain";
        String elder = chance("elders", r) ? r.nextBoolean() ? "grey" : "white" : Genes.NONE;
        return new Genes(man, clothes(man, Set.of(), r), kidClothes(man, r), pick(Parts.list((man ? "hair_m/" : "hair_f/") + style), r), man && chance("beard", r) ? pick(Parts.list("beard"), r) : Genes.NONE,
                pick(Parts.list("face"), r), r.nextInt(Painter.eyeShapes()), skin, roll("hair", tone, "brown", r), roll("eyes", tone, "brown", r), elder);
    }

    static String clothes(boolean man, Set<String> worn, RandomSource r) {
        List<String> all = Parts.list(Parts.clothes(man, false) + (man && chance("rich", r) ? "/rich" : "/common")), free = all.stream().filter(c -> !worn.contains(c)).toList();
        return pick(free.isEmpty() ? all : free, r);
    }

    static String kidClothes(boolean man, RandomSource r) {
        return pick(Parts.list(Parts.clothes(man, true) + "/common"), r);
    }

    /**
     * A child of two people. Skin lies between the parents, everything else comes from one of them.
     * Sons and daughters often have the hairstyle of the parent of their own sex; from the other
     * one they can still get the curls.
     */
    static Genes child(Genes a, Genes b, boolean man, RandomSource r) {
        int low = Math.min(a.skin(), b.skin()), high = Math.max(a.skin(), b.skin()), skin = r.nextInt(5) < 2 ? (r.nextBoolean() ? low : high) : (low + high + r.nextInt(2)) / 2;
        String tone = tone(skin);
        String hairColour = chance("surprise", r) ? roll("hair", tone, a.hairColour(), r) : r.nextBoolean() ? a.hairColour() : b.hairColour();
        Genes same = a.man() == man && (b.man() != man || r.nextBoolean()) ? a : b.man() == man ? b : null;
        String hair;
        if (same != null && r.nextInt(100) < 65 && !Parts.bald(same.hair())) hair = same.hair();
        else {
            Genes from = r.nextBoolean() ? a : b;
            hair = pick(Parts.list((man ? "hair_m/" : "hair_f/") + (Parts.curly(from.man(), from.hair()) ? "curly" : "plain")), r);
        }
        Genes father = a.man() ? a : b.man() ? b : null;
        String beard = Genes.NONE;
        if (man) beard = father != null && !father.beard().equals(Genes.NONE) && r.nextInt(100) < 60 ? father.beard() : chance("beard", r) ? pick(Parts.list("beard"), r) : Genes.NONE;
        return new Genes(man, clothes(man, Set.of(), r), kidClothes(man, r), hair, beard, r.nextBoolean() ? a.face() : b.face(), r.nextBoolean() ? a.eyeShape() : b.eyeShape(), skin,
                hairColour, r.nextBoolean() ? a.eyeColour() : b.eyeColour(), Genes.NONE);
    }

    static Set<String> set() {
        return new HashSet<>();
    }
}
