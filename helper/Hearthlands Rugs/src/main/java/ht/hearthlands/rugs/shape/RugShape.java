package ht.hearthlands.rugs.shape;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

/**
 * Turns the body of an animal into a rug. Plain Java without Minecraft, so the preview tool draws exactly what the game draws.
 * Model space: 16 units are a block, y points down, the floor is at 24 and the animal looks towards -z.
 *
 * <p>A design is a list of groups separated by " / ", each with key=value pairs. A group with p=(regex) lays out the parts it
 * matches, the group without p describes the hide and the legs. Parts nobody asks for: legs go to the sides, the head's own
 * parts are dropped, everything else becomes the hide.
 */
public final class RugShape {
    /** One face: every vertex is x y z u v. {@code tilt} is how far its part leans forward in the model, in degrees. */
    public record Face(float[][] v, String part, float tilt, int layer) {
    }

    private static final Pattern LEG = Pattern.compile("(?i)(left|right)[a-z_]*(leg|arm)");
    private static final Pattern HEAD = Pattern.compile("/(head|neck|neck2|head2|skull|skullRot|real_head|head_parts)[/#]");

    private RugShape() {
    }

    private static final class Group {
        Pattern parts;
        /** The lower jaw: with open=degrees it stays on the floor and the rest of the head tilts up. */
        Pattern jaw;
        /** What the legs are called, if not left or right leg. */
        Pattern legs = LEG;
        final Map<String, Float> keys = new HashMap<>();

        float get(String key, float other) {
            return keys.getOrDefault(key, other);
        }

        boolean has(String key) {
            return keys.containsKey(key);
        }
    }

    /** The rug in model space, centred on x = z = 0, or on the chain it hangs from. {@code problems} gets a line for every group that matches nothing. */
    public static List<Face> build(List<Face> animal, String design, float size, List<String> problems) {
        List<Group> groups = new ArrayList<>();
        Group hide = new Group();
        for (String text : design.trim().split(" / ")) {
            Group group = new Group();
            for (String pair : text.trim().split(" +")) {
                int eq = pair.indexOf('=');
                if (pair.startsWith("p=")) {
                    group.parts = Pattern.compile(pair.substring(2));
                } else if (pair.startsWith("j=")) {
                    group.jaw = Pattern.compile(pair.substring(2));
                } else if (pair.startsWith("l=")) {
                    group.legs = Pattern.compile(pair.substring(2));
                } else if (eq > 0) {
                    group.keys.put(pair.substring(0, eq), Float.parseFloat(pair.substring(eq + 1)));
                }
            }
            if (group.parts == null) {
                hide = group;
            } else {
                groups.add(group);
            }
        }
        if (hide.has("hang")) {
            return fly(animal, groups, hide.get("hang", 0), size, problems);
        }
        Map<Group, List<Face>> laid = new LinkedHashMap<>();
        groups.forEach(group -> laid.put(group, new ArrayList<>()));
        List<Face> body = new ArrayList<>();
        Map<String, List<Face>> legs = new TreeMap<>();
        for (Face face : animal) {
            boolean taken = false;
            for (Group group : groups) {
                if (group.parts.matcher(face.part()).find()) {
                    laid.get(group).add(face);
                    taken = true;
                }
            }
            if (taken) {
                continue;
            }
            String leg = legOf(face.part(), hide.legs);
            if (leg != null) {
                legs.computeIfAbsent(leg, name -> new ArrayList<>()).add(face);
            } else if (!HEAD.matcher(face.part()).find()) {
                body.add(face);
            }
        }
        List<Face> out = new ArrayList<>();
        float[] b = layHide(body, hide, out);
        layLegs(legs, body, b, hide, out);
        layGroups(laid, b, out, problems);
        float[] all = box(out);
        float longest = Math.max(all[3] - all[0], all[5] - all[2]);
        float scale = hide.has("full") ? 1 : hide.has("size") ? hide.get("size", 1) * 16 / longest : Math.min(1, 64 / longest);
        scale *= size;
        float cx = (all[0] + all[3]) / 2;
        float cz = (all[2] + all[5]) / 2;
        for (Face face : out) {
            for (float[] v : face.v()) {
                v[0] = (v[0] - cx) * scale;
                v[1] = 24 - (24 - v[1]) * scale;
                v[2] = (v[2] - cz) * scale;
            }
        }
        return out;
    }

    /**
     * An animal that hangs under a chain as if it was flying: nothing is pressed flat. The chain ends (at y = 8, the top of the
     * block) exactly on its back, at the given z of the model. Groups move and repeat parts: dy, dz, copies, step, stepy.
     */
    private static List<Face> fly(List<Face> animal, List<Group> groups, float hang, float size, List<String> problems) {
        List<Face> out = new ArrayList<>();
        List<Face> rest = new ArrayList<>(animal);
        for (Group g : groups) {
            List<Face> parts = animal.stream().filter(face -> g.parts.matcher(face.part()).find()).toList();
            if (parts.isEmpty()) {
                problems.add("nothing matches " + g.parts);
                continue;
            }
            rest.removeAll(parts);
            List<Face> moved = copy(parts);
            if (g.jaw != null) {
                openMouth(moved, g.jaw, g.get("open", 20));
            }
            for (int i = 0; i < Math.round(g.get("copies", 1)); i++) {
                List<Face> piece = copy(moved);
                for (Face face : piece) {
                    for (float[] v : face.v()) {
                        v[1] += g.get("dy", 0) + i * g.get("stepy", 0);
                        v[2] += g.get("dz", 0) + i * g.get("step", 10);
                    }
                }
                out.addAll(piece);
            }
        }
        out.addAll(copy(rest));
        float back = top(out, 0, hang);
        if (Float.isNaN(back)) {
            problems.add("no back at z = " + hang);
            back = 0;
        }
        for (Face face : out) {
            for (float[] v : face.v()) {
                v[0] *= size;
                v[1] = 8 + (v[1] - back) * size;
                v[2] = (v[2] - hang) * size;
            }
        }
        return out;
    }

    /** The y of the highest surface at a spot, or NaN if nothing is there. */
    public static float top(List<Face> faces, float x, float z) {
        float best = Float.NaN;
        for (Face face : faces) {
            for (int i = 1; i + 1 < face.v().length; i++) {
                float[] a = face.v()[0];
                float[] b = face.v()[i];
                float[] c = face.v()[i + 1];
                float area = (b[2] - c[2]) * (a[0] - c[0]) + (c[0] - b[0]) * (a[2] - c[2]);
                if (Math.abs(area) < 1e-5f) {
                    continue;
                }
                float p = ((b[2] - c[2]) * (x - c[0]) + (c[0] - b[0]) * (z - c[2])) / area;
                float q = ((c[2] - a[2]) * (x - c[0]) + (a[0] - c[0]) * (z - c[2])) / area;
                float r = 1 - p - q;
                if (p >= -1e-4f && q >= -1e-4f && r >= -1e-4f) {
                    float y = p * a[1] + q * b[1] + r * c[1];
                    best = Float.isNaN(best) ? y : Math.min(best, y);
                }
            }
        }
        return best;
    }

    /** The part of the path that names a leg, such as front_right_leg or leftArm, or null. */
    private static String legOf(String path, Pattern legs) {
        for (String name : path.split("[/#]")) {
            if (legs.matcher(name).find()) {
                return name;
            }
        }
        return null;
    }

    /** Presses the body flat; returns its box before pressing, with the x of the finished hide. */
    private static float[] layHide(List<Face> body, Group hide, List<Face> out) {
        if (hide.has("pitch")) { // animals that stand upright lie down first
            List<Face> turned = turn(body, hide.get("pitch", 0), 1, 1);
            body.clear();
            body.addAll(turned);
        }
        if (body.isEmpty()) {
            float w = hide.get("w", 8);
            return new float[]{-w, 0, 0, w, 1, hide.get("l", 12)};
        }
        float[] b = box(body);
        float wide = hide.get("wide", 1.22f);
        float height = Math.max(0.001f, b[4] - b[1]);
        java.util.TreeSet<Integer> levels = new java.util.TreeSet<>(java.util.Comparator.reverseOrder());
        for (Face face : body) {
            if (box(List.of(face))[4] - box(List.of(face))[1] < 0.01f) { // lies level: one of the layers one sees from above
                levels.add(Math.round(face.v()[0][1] * 100));
            }
        }
        for (Face face : copy(body)) {
            for (float[] v : face.v()) {
                float up = (b[4] - v[1]) / height; // 0 at the belly, 1 at the back
                float layers = Math.min(9, levels.headSet(Math.round(v[1] * 100)).size()) * 0.15f;
                v[0] *= wide;
                v[1] = 24 - (up < 0.02f ? 0.25f : 0.6f + hide.get("flat", 1) * 0.6f * up + layers);
            }
            out.add(face);
        }
        return b;
    }

    private static void layLegs(Map<String, List<Face>> legs, List<Face> body, float[] b, Group hide, List<Face> out) {
        float wide = hide.get("wide", 1.22f);
        float step = 0;
        for (Map.Entry<String, List<Face>> entry : legs.entrySet()) {
            List<Face> leg = copy(entry.getValue());
            float[] c = box(leg);
            step += 0.04f; // every leg a hair higher, so that crossing legs do not flicker
            if (hide.get("splay", 1) == 0) { // spiders: the legs already point to the sides
                int s = c[0] + c[3] > 0 ? 1 : -1;
                double fan = Math.toRadians(hide.get("fan", 0) * s * spread(legs, entry.getKey()));
                float fx = s > 0 ? c[0] : c[3];
                float fz = (c[2] + c[5]) / 2;
                for (Face face : leg) {
                    for (float[] v : face.v()) {
                        double lx = v[0] - fx;
                        double lz = v[2] - fz;
                        v[0] = (float) (lx * Math.cos(fan) + lz * Math.sin(fan)) + fx;
                        v[2] = (float) (-lx * Math.sin(fan) + lz * Math.cos(fan)) + fz;
                        v[1] = 24 - 0.12f - step - 0.7f * (c[4] - v[1]) / Math.max(1, c[4] - c[1]);
                    }
                }
                out.addAll(leg);
                continue;
            }
            int side = entry.getKey().toLowerCase(java.util.Locale.ROOT).contains("left") ? 1 : -1;
            float x = (c[0] + c[3]) / 2;
            float z = (c[2] + c[5]) / 2;
            boolean front = entry.getKey().matches("(?i).*(front|arm).*") || !entry.getKey().matches("(?i).*(hind|back|rear).*")
                    && z < (b[2] + b[5]) / 2;
            float at = front && hide.has("fz") ? b[2] + hide.get("fz", 0) : !front && hide.has("bz") ? b[5] - hide.get("bz", 0) : z;
            float edge = 0;
            for (Face face : body) {
                float z0 = Float.MAX_VALUE;
                float z1 = -Float.MAX_VALUE;
                float x1 = 0;
                for (float[] v : face.v()) {
                    z0 = Math.min(z0, v[2]);
                    z1 = Math.max(z1, v[2]);
                    x1 = Math.max(x1, Math.abs(v[0]));
                }
                if (z0 <= at + 1 && z1 >= at - 1) {
                    edge = Math.max(edge, x1);
                }
            }
            edge = hide.get("edge", (edge == 0 ? Math.max(b[3], -b[0]) : edge) * wide); // edge: the dragon has wings where its legs begin
            double turn = Math.toRadians((front ? 1 : -1) * side * (front ? hide.get("turn", 28) : hide.get("bturn", hide.get("turn", 28))));
            float length = hide.get("leg", 1);
            float limb = hide.get("limb", 1); // the whole leg, not only its length
            for (Face face : leg) {
                for (float[] v : face.v()) {
                    float px = side * (v[1] - c[1]) * length * limb; // hanging down becomes pointing to the side
                    float py = -side * (v[0] - x) * limb;
                    float pz = (v[2] - z) * limb;
                    v[0] = (float) (px * Math.cos(turn) + pz * Math.sin(turn)) + side * (edge - hide.get("in", 2.5f));
                    v[1] = py;
                    v[2] = (float) (-px * Math.sin(turn) + pz * Math.cos(turn)) + at;
                }
            }
            float[] d = box(leg);
            for (Face face : leg) {
                for (float[] v : face.v()) {
                    v[1] = 24 - 0.12f - step - 0.7f * (d[4] - v[1]) / Math.max(1, d[4] - d[1]);
                }
            }
            out.addAll(leg);
        }
    }

    /** 1 for the first leg of its side, -1 for the last, the others evenly in between. */
    private static float spread(Map<String, List<Face>> legs, String name) {
        float[] own = box(legs.get(name));
        int before = 0;
        int side = 0;
        for (Map.Entry<String, List<Face>> other : legs.entrySet()) {
            float[] b = box(other.getValue());
            if (b[0] + b[3] > 0 == own[0] + own[3] > 0) {
                side++;
                if (b[2] < own[2]) {
                    before++;
                }
            }
        }
        return side < 2 ? 0 : 1 - 2F * before / (side - 1);
    }

    private static void layGroups(Map<Group, List<Face>> laid, float[] b, List<Face> out, List<String> problems) {
        float front = b[2];
        for (Map.Entry<Group, List<Face>> entry : laid.entrySet()) {
            Group g = entry.getKey();
            List<Face> faces = copy(entry.getValue());
            if (faces.isEmpty()) {
                if (!g.has("opt")) {
                    problems.add("nothing matches " + g.parts);
                }
                continue;
            }
            if (g.has("top")) {
                faces = clip(faces, g.get("top", 0), -1);
            }
            if (g.has("bottom")) {
                faces = clip(faces, g.get("bottom", 0), 1);
            }
            float pitch = g.get("pitch", 0) - (g.has("level") ? faces.get(0).tilt() * g.get("level", 1) : 0);
            faces = turn(faces, pitch, g.get("sx", 1), g.get("sz", 1));
            if (g.jaw != null) {
                openMouth(faces, g.jaw, g.get("open", 20));
            }
            float[] c = box(faces);
            if (g.has("cut")) {
                faces = clip(faces, c[4] - g.get("cut", 0), 1);
                c = box(faces);
            }
            float height = Math.max(0.001f, c[4] - c[1]);
            float press = g.get("thick", height) / height;
            float back = g.has("chain") ? front + g.get("chain", 0) : b[2] + g.get("z", 0);
            float slope = g.get("slope", 0);
            float taper = g.get("taper", 1);
            for (Face face : faces) {
                for (float[] v : face.v()) {
                    float t = c[5] == c[2] ? 0 : (v[2] - c[2]) / (c[5] - c[2]);
                    v[1] = 24 - g.get("y", 0.1f) - (c[4] - v[1]) * press * (1 - (1 - taper) * t) - slope * t;
                    v[2] = back + (v[2] - c[5]);
                }
            }
            front = back - (c[5] - c[2]);
            int copies = Math.round(g.get("copies", 1));
            for (int i = 0; i < copies; i++) { // the dragon's neck and tail are one piece, many times
                List<Face> piece = copy(faces);
                for (Face face : piece) {
                    for (float[] v : face.v()) {
                        v[2] += i * g.get("step", 10);
                    }
                }
                out.addAll(piece);
            }
        }
    }

    private static void openMouth(List<Face> head, Pattern jaw, float degrees) {
        List<Face> lower = head.stream().filter(face -> jaw.matcher(face.part()).find()).toList();
        if (lower.isEmpty()) {
            return;
        }
        float[] j = box(lower);
        double cos = Math.cos(Math.toRadians(degrees));
        double sin = Math.sin(Math.toRadians(degrees));
        for (Face face : head) {
            if (jaw.matcher(face.part()).find()) {
                continue;
            }
            for (float[] v : face.v()) {
                double y = v[1] - j[1]; // the hinge is where the jaw ends, at its upper edge
                double z = v[2] - j[5];
                v[1] = Math.min(j[4], (float) (y * cos + z * sin) + j[1]);
                v[2] = (float) (-y * sin + z * cos) + j[5];
            }
        }
    }

    /** The smallest box around the faces: x0 y0 z0 x1 y1 z1. */
    public static float[] box(List<Face> faces) {
        float[] b = {1e9f, 1e9f, 1e9f, -1e9f, -1e9f, -1e9f};
        for (Face face : faces) {
            for (float[] v : face.v()) {
                for (int i = 0; i < 3; i++) {
                    b[i] = Math.min(b[i], v[i]);
                    b[i + 3] = Math.max(b[i + 3], v[i]);
                }
            }
        }
        return b;
    }

    private static List<Face> copy(List<Face> faces) {
        List<Face> out = new ArrayList<>(faces.size());
        for (Face face : faces) {
            float[][] v = new float[face.v().length][];
            for (int i = 0; i < v.length; i++) {
                v[i] = face.v()[i].clone();
            }
            out.add(new Face(v, face.part(), face.tilt(), face.layer()));
        }
        return out;
    }

    /** Leans the faces around the x axis: 90 lays an upright neck forward with the nape up, -90 turns a face up. */
    private static List<Face> turn(List<Face> faces, float degrees, float sx, float sz) {
        double cos = Math.cos(Math.toRadians(degrees));
        double sin = Math.sin(Math.toRadians(degrees));
        List<Face> out = copy(faces);
        for (Face face : out) {
            for (float[] v : face.v()) {
                double y = v[1] * cos - v[2] * sin;
                double z = v[1] * sin + v[2] * cos;
                v[0] *= sx;
                v[1] = (float) y;
                v[2] = (float) z * sz;
            }
        }
        return out;
    }

    /** Cuts the faces at a height and keeps what is above (sign 1) or below (sign -1) of it. */
    private static List<Face> clip(List<Face> faces, float limit, int sign) {
        List<Face> out = new ArrayList<>();
        for (Face face : faces) {
            List<float[]> kept = new ArrayList<>();
            int n = face.v().length;
            for (int i = 0; i < n; i++) {
                float[] a = face.v()[i];
                float[] c = face.v()[(i + 1) % n];
                float da = sign * (a[1] - limit);
                float dc = sign * (c[1] - limit);
                if (da <= 0) {
                    kept.add(a);
                }
                if (da < 0 && dc > 0 || da > 0 && dc < 0) {
                    float t = da / (da - dc);
                    float[] cut = Arrays.copyOf(a, 5);
                    for (int k = 0; k < 5; k++) {
                        cut[k] = a[k] + t * (c[k] - a[k]);
                    }
                    kept.add(cut);
                }
            }
            if (kept.size() >= 3) {
                out.add(new Face(kept.toArray(new float[0][]), face.part(), face.tilt(), face.layer()));
            }
        }
        return out;
    }
}
