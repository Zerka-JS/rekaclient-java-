package rekaclient.cosmetics;

import java.util.Arrays;

/** A box, with a part of the texture on each side. */
final class Cube {
    /** The eight corners are numbered x + 2y + 4z. Each side lists its own from the top left, as seen from the outside: -z, +z, -x, +x, +y, -y. */
    private static final int[][] SIDES = {{2, 3, 1, 0}, {7, 6, 4, 5}, {6, 2, 0, 4}, {3, 7, 5, 1}, {6, 7, 3, 2}, {0, 1, 5, 4}};

    final Vec3 origin, size, pivot, rotation;
    final float[] faces; // For each side: u, v, width and height in pixels. Nothing is drawn when both sizes are 0

    Cube(Vec3 origin, Vec3 size, Vec3 pivot, Vec3 rotation, float[] faces) {
        this.origin = origin;
        this.size = size;
        this.pivot = pivot;
        this.rotation = rotation;
        this.faces = faces;
    }

    static float[] quadsOf(Iterable<Cube> cubes, int textureWidth, int textureHeight) {
        float[] all = new float[Bone.QUAD * 64];
        int used = 0;
        for (Cube cube : cubes) {
            if (used + 6 * Bone.QUAD > all.length) all = Arrays.copyOf(all, all.length * 2);
            used = cube.write(all, used, textureWidth, textureHeight);
        }
        return Arrays.copyOf(all, used);
    }

    private int write(float[] out, int at, int textureWidth, int textureHeight) {
        Matrix place = rotation.isZero() ? Matrix.IDENTITY : Matrix.turnAround(pivot, rotation);
        Vec3[] corners = new Vec3[8];
        for (int i = 0; i < 8; i++)
            corners[i] = place.times(new Vec3(-(origin.x + ((i & 1) != 0 ? size.x : 0)), origin.y + ((i & 2) != 0 ? size.y : 0), origin.z + ((i & 4) != 0 ? size.z : 0)));
        for (int side = 0; side < 6; side++) {
            float u = faces[side * 4], v = faces[side * 4 + 1], width = faces[side * 4 + 2], height = faces[side * 4 + 3];
            if (width == 0 && height == 0) continue;
            int[] corner = SIDES[side];
            Vec3 normal = corners[corner[3]].minus(corners[corner[0]]).cross(corners[corner[1]].minus(corners[corner[0]]));
            float length = normal.length();
            if (length < 1e-6f) continue; // A box without thickness has no side there
            for (int i = 0; i < 4; i++) {
                Vec3 p = corners[corner[i]];
                out[at++] = p.x;
                out[at++] = p.y;
                out[at++] = p.z;
                out[at++] = (u + (i == 1 || i == 2 ? width : 0)) / textureWidth;
                out[at++] = (v + (i >= 2 ? height : 0)) / textureHeight;
            }
            out[at++] = normal.x / length;
            out[at++] = normal.y / length;
            out[at++] = normal.z / length;
        }
        return at;
    }
}
