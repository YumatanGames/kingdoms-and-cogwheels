package ht.hearthlands.rugs.client;

import java.io.BufferedReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import ht.hearthlands.rugs.HearthlandsRugs;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * Reads assets/hearthlands_rugs/rugs.txt, one line per animal: id | model + model | picture + picture | hidden parts | design.
 * The id may carry conditions, as in {@code naturalist:lion?Mane=1b} or {@code minecraft:cow?picture=cold}; the first line
 * that fits is used. "live" is the model the animal is drawn with, "auto" its own picture.
 */
public final class RugDesigns {
    public record Design(String id, String condition, List<String> models, List<String> pictures, Set<String> hidden, Map<String, float[]> poses, String shape) {
        boolean fits(CompoundTag animal, String picture) {
            for (String part : condition.isEmpty() ? new String[0] : condition.split("&")) {
                String[] pair = part.split("=", 2);
                if (pair[0].equals("picture") ? !picture.contains(pair[1]) : !animal.contains(pair[0]) || !animal.get(pair[0]).toString().equals(pair[1])) {
                    return false;
                }
            }
            return true;
        }
    }

    private static final ResourceLocation FILE = HearthlandsRugs.id("rugs.txt");
    private static Map<String, List<Design>> designs = Map.of();

    private RugDesigns() {
    }

    static void load(ResourceManager resources) {
        Map<String, List<Design>> read = new HashMap<>();
        Map<String, String> shapes = new HashMap<>();
        try (BufferedReader reader = resources.openAsReader(FILE)) {
            for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                if (line.isBlank() || line.startsWith("#")) {
                    continue;
                }
                if (line.startsWith("@")) { // @name = design, used by several animals
                    String[] shape = line.split("=", 2);
                    shapes.put(shape[0].trim(), shape[1].trim());
                    continue;
                }
                String[] cell = line.split("\\|", 5);
                String[] id = cell[0].trim().split("\\?", 2);
                String shape = cell[4].trim();
                read.computeIfAbsent(id[0], key -> new ArrayList<>()).add(new Design(id[0], id.length > 1 ? id[1] : "",
                        List.of(cell[1].trim().split(" *\\+ *")), List.of(cell[2].trim().split(" *\\+ *")), hidden(cell[3]), poses(cell[3]),
                        shape.startsWith("@") ? shapes.get(shape) : shape));
            }
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read " + FILE, e);
        }
        designs = read;
    }

    private static Set<String> hidden(String cell) {
        return java.util.Arrays.stream(cell.trim().split(",")).filter(part -> !part.contains(":")).collect(java.util.stream.Collectors.toSet());
    }

    /** Parts that are turned instead of hidden, written as name:x:y:z in degrees. */
    private static Map<String, float[]> poses(String cell) {
        Map<String, float[]> poses = new HashMap<>();
        for (String part : cell.trim().split(",")) {
            String[] turn = part.split(":");
            if (turn.length == 4) {
                poses.put(turn[0], new float[]{Float.parseFloat(turn[1]), Float.parseFloat(turn[2]), Float.parseFloat(turn[3])});
            }
        }
        return poses;
    }

    /** The design for this animal, or null if it has none. */
    public static Design find(CompoundTag animal, String picture) {
        for (Design design : designs.getOrDefault(animal.getString("id"), List.of())) {
            if (design.fits(animal, picture)) {
                return design;
            }
        }
        return null;
    }

    public static Set<String> ids() {
        return designs.keySet();
    }
}
