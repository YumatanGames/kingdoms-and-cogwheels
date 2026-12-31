package ht.hearthlands.looks;

/**
 * Puts a person together from parts. Plain arrays of 64 x 64 colours, so the skin tool can use it
 * as well as the game. Shaded parts (skin, hair, beard, face) are grey: 128 means exactly the
 * chosen colour, less is darker, more is lighter. Clothes and hats keep their own colours.
 */
public final class Painter {
    public static final int SIZE = 64;
    /** The eyes are always in this row of the face, with the eyebrows above them. */
    private static final int EYES = 12;

    /** Eye shapes, seen from the front: rows 10, 11 and 12, columns 8 to 15. W white, I iris, B eyebrow, L eyelid, D dark lashes. */
    private static final String[][] EYE_SHAPES = {
            {"........", ".BB..BB.", ".WI..IW."},
            {".BB..BB.", ".LL..LL.", ".WI..IW."},
            {".BB..BB.", ".WI..IW.", ".WI..IW."},
            {"........", ".BB..BB.", ".IW..WI."},
            {"........", "BBB..BBB", ".DI..ID."},
            {".B....B.", "..B..B..", ".WI..IW."},
    };

    public static int eyeShapes() {
        return EYE_SHAPES.length;
    }

    /** Everything that makes a picture; a part may be null. */
    public static int[] paint(int[] face, int[] clothes, int[] bodySkin, int[] hat, int[] hair, int[] beard, int eyeShape, int skinColour, int hairColour, int eyeColour) {
        int[] out = new int[SIZE * SIZE];
        shade(out, face, skinColour);
        copy(out, clothes);
        shade(out, bodySkin, skinColour);
        String[] eyes = EYE_SHAPES[Math.floorMod(eyeShape, EYE_SHAPES.length)];
        for (int row = 0; row < 3; row++) for (int x = 0; x < 8; x++) {
            int at = (EYES - 2 + row) * SIZE + 8 + x;
            switch (eyes[row].charAt(x)) {
                case 'W' -> out[at] = 0xFFF1F1F1;
                case 'I' -> out[at] = 0xFF000000 | eyeColour;
                case 'B' -> out[at] = mix(hairColour, 104);
                case 'L' -> out[at] = mix(skinColour, 106);
                case 'D' -> out[at] = 0xFF2A1D19;
                default -> { }
            }
        }
        shade(out, beard, mix(hairColour, 118));
        shade(out, hair, hairColour);
        copy(out, hat);
        return out;
    }

    private static void copy(int[] out, int[] part) {
        if (part != null) for (int i = 0; i < out.length; i++) if (part[i] >>> 24 > 100) out[i] = part[i] | 0xFF000000;
    }

    private static void shade(int[] out, int[] part, int colour) {
        if (part != null) for (int i = 0; i < out.length; i++) if (part[i] >>> 24 > 100) out[i] = mix(colour, part[i] & 255);
    }

    private static int mix(int colour, int shade) {
        int out = 0xFF;
        for (int s = 16; s >= 0; s -= 8) out = out << 8 | Math.min(255, ((colour >> s) & 255) * shade / 128);
        return out;
    }

    private Painter() {}
}
