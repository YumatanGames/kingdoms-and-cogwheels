package ht.hearthlands.looks;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The names of all parts and colours. The pictures lie next to parts.json in the mod's file. */
public final class Parts {
    static final String FOLDER = "/assets/hearthlands_looks/parts/";

    /** From fair to dark. */
    public static final int[] SKIN = {0xF8DAC2, 0xEFC3A0, 0xDEA675, 0xC08552, 0x915836, 0x683E27};
    public static final Map<String, Integer> HAIR = new LinkedHashMap<>();
    public static final Map<String, Integer> EYES = new LinkedHashMap<>();
    private static final Map<String, List<String>> LISTS = new LinkedHashMap<>();

    static {
        HAIR.put("black", 0x221D20);
        HAIR.put("darkbrown", 0x3F2A1E);
        HAIR.put("brown", 0x6A4428);
        HAIR.put("lightbrown", 0x94683C);
        HAIR.put("blond", 0xD2A757);
        HAIR.put("red", 0xA5482A);
        HAIR.put("grey", 0xA9A6A2);
        HAIR.put("white", 0xDAD7D0);
        EYES.put("blue", 0x4A78B8);
        EYES.put("green", 0x4F8A4A);
        EYES.put("hazel", 0x7A5626);
        EYES.put("brown", 0x3E2616);
        EYES.put("grey", 0x6E7E8A);
        try (InputStream in = Parts.class.getResourceAsStream(FOLDER + "parts.json")) {
            JsonObject json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            for (Map.Entry<String, JsonElement> e : json.entrySet()) {
                if (e.getValue() instanceof JsonArray a) LISTS.put(e.getKey(), names(a));
                else for (Map.Entry<String, JsonElement> group : e.getValue().getAsJsonObject().entrySet()) LISTS.put(e.getKey() + "/" + group.getKey(), names(group.getValue().getAsJsonArray()));
            }
        } catch (IOException | RuntimeException e) {
            throw new IllegalStateException("The villager parts are missing", e);
        }
    }

    private static List<String> names(JsonArray array) {
        List<String> out = new ArrayList<>();
        array.forEach(e -> out.add(e.getAsString()));
        return List.copyOf(out);
    }

    /** For example "beard", "hair_m/curly" or "clothes_f/rich". */
    public static List<String> list(String kind) {
        return LISTS.getOrDefault(kind, List.of());
    }

    static String clothes(boolean man, boolean kid) {
        return kid ? man ? "clothes_boy" : "clothes_girl" : man ? "clothes_m" : "clothes_f";
    }

    static boolean has(String kind, String name) {
        return list(kind).contains(name) || LISTS.entrySet().stream().anyMatch(e -> e.getKey().startsWith(kind + "/") && e.getValue().contains(name));
    }

    static boolean curly(boolean man, String hair) {
        return list((man ? "hair_m" : "hair_f") + "/curly").contains(hair);
    }

    static boolean bald(String hair) {
        return list("hair_m/bald").contains(hair);
    }

    private Parts() {}
}
