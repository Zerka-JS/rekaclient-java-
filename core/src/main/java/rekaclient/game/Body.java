package rekaclient.game;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** The shape of something alive at some moment, as the game draws it: boxes, with their pictures. */
public final class Body {
    /** All the boxes that have the same picture. */
    public static final class Skin {
        public final Object picture; // Of the game
        public final int color;      // That covers the picture
        public float[] corners = new float[24 * NUMBERS * 8]; // x, y, z from the feet in blocks, then u, v
        private int size;

        Skin(Object picture, int color) {
            this.picture = picture;
            this.color = color;
        }

        /** Four corners make a side, and boxEnds() comes after the sides of a box. */
        public void add(float x, float y, float z, float u, float v) {
            if (size + NUMBERS > corners.length) corners = Arrays.copyOf(corners, corners.length * 2);
            corners[size++] = x;
            corners[size++] = y;
            corners[size++] = z;
            corners[size++] = u;
            corners[size++] = v;
        }

        public final List<int[]> boxes = new ArrayList<>(); // Where each one starts and ends in the list of the corners
        private int start;

        public void boxEnds() {
            if (size > start) boxes.add(new int[]{start / NUMBERS, size / NUMBERS});
            start = size;
        }
    }

    public static final int NUMBERS = 5;

    public double x, y, z;     // Of the feet
    public float height;
    public float ground = Float.NaN; // How far it is under the feet, or nothing when it is too far
    public int light;          // Of the world, as this version of the game counts it
    public final List<Skin> skins = new ArrayList<>();

    public Skin skin(Object picture, int color) {
        for (Skin skin : skins) if (skin.picture.equals(picture) && skin.color == color) return skin;
        Skin skin = new Skin(picture, color);
        skins.add(skin);
        return skin;
    }
}
