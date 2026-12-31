package ht.hearthlands.looks;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Villager Names keeps everybody's names in one list. This knows who they fit: men, women or both. Entries
 * that are not first names are not handed out; names that were added to the list later go to everybody.
 */
public final class FirstNames {
    private static final int NOT_AGAIN = 400;
    private static Map<String, Character> sorted;
    private static List<String> source;
    private static int size;
    private static final List<String> MEN = new ArrayList<>(), WOMEN = new ArrayList<>();
    private static final Deque<String> RECENT = new ArrayDeque<>();

    /** Null when the list has no name for this person. */
    public static synchronized String pick(List<String> all, boolean man) {
        if (all != source || all.size() != size) split(all);
        List<String> names = man ? MEN : WOMEN;
        if (names.isEmpty()) return null;
        String name = null;
        for (int i = 0; i < 20; i++) if (!RECENT.contains(name = names.get(ThreadLocalRandom.current().nextInt(names.size())))) break;
        RECENT.addLast(name);
        if (RECENT.size() > NOT_AGAIN) RECENT.removeFirst();
        return name;
    }

    /** True for a man's name, false for a woman's, null for both and for unknown ones. */
    public static synchronized Boolean man(String name) {
        Character c = name == null ? null : sorted().get(name);
        return c == null || c == 'e' || c == '?' ? null : c == 'm';
    }

    private static void split(List<String> all) {
        MEN.clear();
        WOMEN.clear();
        for (String name : all) {
            char c = sorted().getOrDefault(name, 'e');
            if (c == 'm' || c == 'e') MEN.add(name);
            if (c == 'f' || c == 'e') WOMEN.add(name);
        }
        source = all;
        size = all.size();
    }

    private static Map<String, Character> sorted() {
        if (sorted != null) return sorted;
        Map<String, Character> map = new HashMap<>();
        try (BufferedReader in = new BufferedReader(new InputStreamReader(FirstNames.class.getResourceAsStream("/names/first_names.txt"), StandardCharsets.UTF_8))) {
            char group = '?';
            for (String line; (line = in.readLine()) != null; ) {
                if (line.startsWith("[")) group = line.charAt(1);
                else if (!line.isEmpty()) map.put(line, group);
            }
        } catch (IOException | NullPointerException e) {
            HearthlandsLooks.LOG.error("The sorted first names could not be read", e);
        }
        return sorted = map;
    }

    private FirstNames() {}
}
