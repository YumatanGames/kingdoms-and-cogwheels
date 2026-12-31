package ht.hearthlands.looks;

import net.minecraft.nbt.CompoundTag;

import java.util.List;

/**
 * Everything a villager looks like, and can pass on. The clothes are chosen, not inherited. A grey
 * person still carries the hair colour of their youth. The path is the name of the picture that
 * every player's game paints for itself.
 */
public record Genes(boolean man, String clothes, String kidClothes, String hair, String beard, String face, int eyeShape, int skin, String hairColour, String eyeColour, String elder) {
    public static final String PREFIX = "hearthlands_looks:person/";
    static final String NONE = "none";

    enum Age { KID, TEEN, ADULT }

    /** person/m.a.clothes.hair.beard.face.eyes.skin.haircolour.eyecolour.png */
    public String path(Age age) {
        return PREFIX + (man ? "m" : "f") + "." + (age == Age.KID ? "k" : "a") + "." + (age == Age.KID ? kidClothes : clothes) + "." + hair + "." + (age == Age.ADULT ? beard : NONE)
                + "." + face + "." + eyeShape + "." + skin + "." + (age == Age.ADULT && !elder.equals(NONE) ? elder : hairColour) + "." + eyeColour + ".png";
    }

    /** A picture's name back into a person, or null when any part of it is unknown. */
    public static Genes read(String path) {
        String p = path.startsWith(PREFIX) ? path.substring(PREFIX.length()) : path.startsWith("person/") ? path.substring(7) : null;
        if (p == null || !p.endsWith(".png")) return null;
        String[] s = p.substring(0, p.length() - 4).split("\\.");
        if (s.length != 10 || !(s[0].equals("m") || s[0].equals("f")) || !(s[1].equals("k") || s[1].equals("a"))) return null;
        boolean man = s[0].equals("m"), kid = s[1].equals("k");
        try {
            int eyes = Integer.parseInt(s[6]), skin = Integer.parseInt(s[7]);
            if (eyes < 0 || eyes >= Painter.eyeShapes() || skin < 0 || skin >= Parts.SKIN.length) return null;
            if (!Parts.has(Parts.clothes(man, kid), s[2]) || !Parts.has(man ? "hair_m" : "hair_f", s[3]) || !s[4].equals(NONE) && !Parts.has("beard", s[4])
                    || !Parts.has("face", s[5]) || !Parts.HAIR.containsKey(s[8]) || !Parts.EYES.containsKey(s[9])) return null;
            boolean old = s[8].equals("grey") || s[8].equals("white");
            return new Genes(man, kid ? first(man, false) : s[2], kid ? s[2] : first(man, true), s[3], s[4], s[5], eyes, skin, old ? "brown" : s[8], s[9], old ? s[8] : NONE);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String first(boolean man, boolean kid) {
        return Parts.list(Parts.clothes(man, kid) + "/common").getFirst();
    }

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putBoolean("man", man);
        t.putString("clothes", clothes);
        t.putString("kid_clothes", kidClothes);
        t.putString("hair", hair);
        t.putString("beard", beard);
        t.putString("face", face);
        t.putInt("eye_shape", eyeShape);
        t.putInt("skin", skin);
        t.putString("hair_colour", hairColour);
        t.putString("eye_colour", eyeColour);
        t.putString("elder", elder);
        return t;
    }

    /** Null when a part was removed in a later version. */
    static Genes load(CompoundTag t) {
        Genes g = new Genes(t.getBoolean("man"), t.getString("clothes"), t.getString("kid_clothes"), t.getString("hair"), t.getString("beard"), t.getString("face"),
                t.getInt("eye_shape"), t.getInt("skin"), t.getString("hair_colour"), t.getString("eye_colour"), t.getString("elder"));
        for (Age age : List.of(Age.KID, Age.ADULT)) if (read(g.path(age)) == null) return null;
        return Parts.HAIR.containsKey(g.hairColour) ? g : null;
    }

    Genes dressed(String newClothes, String newKidClothes) {
        return new Genes(man, newClothes, newKidClothes, hair, beard, face, eyeShape, skin, hairColour, eyeColour, elder);
    }
}
