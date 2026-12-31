package rekaclient.mods;

import static rekaclient.cosmetics.Motion.clamp;
import static rekaclient.cosmetics.Motion.out;

import java.util.ArrayList;
import java.util.List;
import rekaclient.cosmetics.Colors;
import rekaclient.cosmetics.Motion;
import rekaclient.cosmetics.Painter;
import rekaclient.game.Body;

/** Something that was just eliminated: it breaks into cubes that turn to light and fly away. The unit is a sixteenth of a block, around its feet. */
public final class Shards {
    static final float TIME = 1.55f;
    private static final int MOST = 260;
    private static final float[] SHADES = {0.62f, 0.62f, 0.5f, 1, 0.82f, 0.82f};
    private static final float[] BANDS = {-1, -0.5f, 0, 0.5f, 1};

    /** One cube: its middle, the half of its sides and what is painted on it. */
    private static final class Cube {
        float x, y, z;
        float[] sides;      // Three directions, for all the cubes of a box
        float random;
        boolean isOver;     // Above something else, such as an armor
        final float[][] uv = new float[6][]; // The corners of each side. One point only: it was inside
    }

    private static final class Group {
        Object picture;
        int color;
        final List<Cube> cubes = new ArrayList<>();
    }

    /** A box of the game: a corner, its three sides, and how each face shows the picture. */
    private static final class Box {
        Group group;
        final float[] corner = new float[3];
        final float[][] sides = new float[3][3];
        final float[] lengths = new float[3];
        final float[][] faces = new float[6][]; // u, v, then how they change along each of the two sides
        boolean isOver;

        float middle(int i) { return corner[i] + (sides[0][i] + sides[1][i] + sides[2][i]) / 2; }
        float volume() { return (lengths[0] + 0.01f) * (lengths[1] + 0.01f) * (lengths[2] + 0.01f); }
    }

    final Body body;
    final double start;
    private final List<Group> groups = new ArrayList<>();
    int count;

    public Shards(Body body, double start) {
        this.body = body;
        this.start = start;
        List<Box> boxes = new ArrayList<>();
        for (Body.Skin skin : body.skins) {
            Group group = new Group();
            group.picture = skin.picture;
            group.color = skin.color;
            groups.add(group);
            for (int[] range : skin.boxes) {
                Box box = read(skin.corners, range[0], range[1]);
                if (box == null || boxes.stream().anyMatch(other -> isSame(box, other))) continue;
                box.group = group;
                boxes.add(box);
            }
        }
        for (Box a : boxes) {
            a.isOver = Math.min(a.lengths[0], Math.min(a.lengths[1], a.lengths[2])) < 0.3f;
            for (Box b : boxes) if (a != b && !a.isOver && isAround(a, b)) a.isOver = true;
        }
        float size = 2;
        while (count(boxes, size) > MOST) size *= 1.15f;
        for (Box box : boxes) cut(box, size);
    }

    boolean isEmpty() { return count == 0; }

    /** Drawn again with another picture, such as eyes that shine. */
    private static boolean isSame(Box a, Box b) {
        for (int i = 0; i < 3; i++) if (Math.abs(a.middle(i) - b.middle(i)) > 0.02f) return false;
        return Math.abs(a.volume() / b.volume() - 1) < 0.01f;
    }

    /** The same place, but larger: an armor, a hat, the wool of a sheep. */
    private static boolean isAround(Box a, Box b) {
        for (int i = 0; i < 3; i++) if (Math.abs(a.middle(i) - b.middle(i)) > 0.8f) return false;
        float more = a.volume() / b.volume();
        return more > 1.02f && more < 6;
    }

    // ---------- From the boxes of the game to cubes

    private static float dot(float[] a, float[] b) { return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]; }

    private static Box read(float[] corners, int from, int to) {
        final int n = Body.NUMBERS;
        Box box = new Box();
        // The largest side gives a corner and two directions
        int best = -1;
        float most = 0.02f;
        float[] a = new float[3], b = new float[3];
        for (int quad = from; quad + 3 < to; quad += 4) {
            for (int i = 0; i < 3; i++) {
                a[i] = 16 * (corners[(quad + 1) * n + i] - corners[quad * n + i]);
                b[i] = 16 * (corners[(quad + 3) * n + i] - corners[quad * n + i]);
            }
            float area = dot(a, a) * dot(b, b);
            if (!(area > most)) continue;
            most = area;
            best = quad;
            System.arraycopy(a, 0, box.sides[0], 0, 3);
            System.arraycopy(b, 0, box.sides[1], 0, 3);
        }
        if (best < 0) return null;
        for (int i = 0; i < 3; i++) box.corner[i] = 16 * corners[best * n + i];
        // The nearest corner that is not on it gives the third one
        float least = Float.MAX_VALUE;
        float[] normal = {box.sides[0][1] * box.sides[1][2] - box.sides[0][2] * box.sides[1][1], box.sides[0][2] * box.sides[1][0] - box.sides[0][0] * box.sides[1][2], box.sides[0][0] * box.sides[1][1] - box.sides[0][1] * box.sides[1][0]};
        float unit = (float) Math.sqrt(dot(normal, normal));
        for (int p = from; p < to; p++) {
            for (int i = 0; i < 3; i++) a[i] = 16 * corners[p * n + i] - box.corner[i];
            float far = dot(a, a);
            if (Math.abs(dot(a, normal)) / unit < 0.02f || far >= least) continue;
            least = far;
            System.arraycopy(a, 0, box.sides[2], 0, 3);
        }
        for (int i = 0; i < 3; i++) box.lengths[i] = (float) Math.sqrt(dot(box.sides[i], box.sides[i]));

        for (int quad = from; quad + 3 < to; quad += 4) {
            int[][] at = new int[4][3];
            for (int j = 0; j < 4; j++) {
                for (int i = 0; i < 3; i++) a[i] = 16 * corners[(quad + j) * n + i] - box.corner[i];
                for (int i = 0; i < 3; i++) at[j][i] = box.lengths[i] > 0 && dot(a, box.sides[i]) / (box.lengths[i] * box.lengths[i]) > 0.5f ? 1 : 0;
            }
            for (int axis = 0; axis < 3; axis++) {
                int side = at[0][axis], u = (axis + 1) % 3, v = (axis + 2) % 3;
                if (at[1][axis] != side || at[2][axis] != side || at[3][axis] != side || box.lengths[u] == 0 || box.lengths[v] == 0) continue;
                float[][] places = new float[4][];
                for (int j = 0; j < 4; j++) places[at[j][u] + 2 * at[j][v]] = new float[]{corners[(quad + j) * n + 3], corners[(quad + j) * n + 4]};
                if (places[0] == null || places[1] == null || places[2] == null) continue;
                box.faces[axis * 2 + side] = new float[]{places[0][0], places[0][1], places[1][0] - places[0][0], places[1][1] - places[0][1], places[2][0] - places[0][0], places[2][1] - places[0][1]};
                break;
            }
        }
        return box;
    }

    private static int parts(float length, float size) { return Math.max(1, Math.round(length / size)); }

    private static int count(List<Box> boxes, float size) {
        int all = 0;
        for (Box box : boxes) {
            int a = parts(box.lengths[0], size), b = parts(box.lengths[1], size), c = parts(box.lengths[2], size);
            all += a * b * c - Math.max(0, a - 2) * Math.max(0, b - 2) * Math.max(0, c - 2);
        }
        return all;
    }

    private void cut(Box box, float size) {
        int[] parts = {parts(box.lengths[0], size), parts(box.lengths[1], size), parts(box.lengths[2], size)}, at = new int[3];
        float[] sides = new float[9];
        for (int i = 0; i < 9; i++) sides[i] = box.sides[i / 3][i % 3] / parts[i / 3] / 2;
        for (at[0] = 0; at[0] < parts[0]; at[0]++)
            for (at[1] = 0; at[1] < parts[1]; at[1]++)
                for (at[2] = 0; at[2] < parts[2]; at[2]++) {
                    Cube cube = new Cube();
                    float[] inside = null;
                    for (int face = 0; face < 6; face++) {
                        int axis = face / 2, u = (axis + 1) % 3, v = (axis + 2) % 3;
                        if (at[axis] != (face % 2 == 0 ? 0 : parts[axis] - 1) || box.faces[face] == null) continue;
                        float[] f = box.faces[face], uv = cube.uv[face] = new float[8];
                        for (int j = 0; j < 4; j++) {
                            float p = (at[u] + (j == 1 || j == 2 ? 1 : 0)) / (float) parts[u], q = (at[v] + (j > 1 ? 1 : 0)) / (float) parts[v];
                            uv[j * 2] = f[0] + f[2] * p + f[4] * q;
                            uv[j * 2 + 1] = f[1] + f[3] * p + f[5] * q;
                        }
                        if (inside == null) inside = new float[]{(uv[0] + uv[4]) / 2, (uv[1] + uv[5]) / 2};
                    }
                    if (inside == null) continue;
                    if (!box.isOver) for (int face = 0; face < 6; face++) if (cube.uv[face] == null) cube.uv[face] = inside;
                    float[] place = new float[3];
                    for (int i = 0; i < 3; i++) place[i] = box.corner[i] + sides[i] * (2 * at[0] + 1) + sides[3 + i] * (2 * at[1] + 1) + sides[6 + i] * (2 * at[2] + 1);
                    cube.x = place[0];
                    cube.y = place[1];
                    cube.z = place[2];
                    cube.sides = sides;
                    cube.isOver = box.isOver;
                    cube.random = Colors.noise(Math.round(place[0] * 5), Math.round(place[1] * 5), Math.round(place[2] * 5));
                    box.group.cubes.add(cube);
                    count++;
                }
    }

    // ---------- Each picture

    void draw(Painter painter, float age, int color, double eyeX, double eyeZ) {
        for (Group group : groups) if (!group.cubes.isEmpty()) painter.paint(group.picture, true, corners -> emit(group, age, false, 0, corners));
        painter.paint(null, true, corners -> { for (Group group : groups) emit(group, age, true, color, corners); });
        painter.paint(null, false, corners -> {
            if (!Float.isNaN(body.ground)) ring(age, color, corners);
            column(age, color, eyeX, eyeZ, corners);
        });
    }

    private void emit(Group group, float age, boolean isLight, int color, Painter.Paint.Corners corners) {
        float tall = Math.max(1, body.height * 16);
        for (Cube cube : group.cubes) {
            float r = cube.random, high = cube.y / tall * 1.8f;
            float t = clamp((age - 0.04f - (0.5f + (high - 1) * 0.3f + Math.max(-0.5f, Math.min(0.5f, cube.x / 16)) * 0.5f) * 0.34f - r * 0.16f) / 0.95f);
            if (t >= 1) continue;
            float glow = clamp(t * 7), size = t > 0 ? 0.86f * (float) Math.pow(1 - t, 0.6) : 1;
            if (cube.isOver) size *= 1 - glow;
            if (isLight ? glow <= 0 || cube.isOver : glow >= 1) continue;
            float angle = t * t * (2.4f + r), wide = 1 + t * (0.5f + r), cos = (float) Math.cos(angle), sin = (float) Math.sin(angle);
            float x = (cube.x * cos - cube.z * sin) * wide, y = cube.y + 16 * t * t * (1.1f + r * 0.9f), z = (cube.x * sin + cube.z * cos) * wide;
            float spin = t * (2 + r * 4), c = (float) Math.cos(spin) * size, s = (float) Math.sin(spin) * size;
            int light = Colors.fade(Colors.mix(0xffffffff, color, t), glow);
            for (int face = 0; face < 6; face++) {
                float[] uv = cube.uv[face];
                if (uv == null || t == 0 && uv.length == 2) continue;
                int axis = face / 2, u = (axis + 1) % 3, v = (axis + 2) % 3;
                float way = face % 2 == 0 ? -1 : 1, shade = shade(cube.sides, axis, way);
                int paint = isLight ? Colors.mix(light, light & 0xff000000, 0.35f * (1 - shade)) : Colors.mix(group.color, group.color & 0xff000000, 1 - shade);
                for (int j = 0; j < 4; j++) {
                    float p = j == 1 || j == 2 ? 1 : -1, q = j > 1 ? 1 : -1;
                    float dx = side(cube.sides, axis, u, v, 0, way, p, q), dy = side(cube.sides, axis, u, v, 1, way, p, q), dz = side(cube.sides, axis, u, v, 2, way, p, q);
                    corners.add(x + dx * c - dz * s, y + dy * size, z + dx * s + dz * c, uv[uv.length == 2 ? 0 : j * 2], uv[uv.length == 2 ? 1 : j * 2 + 1], paint);
                }
            }
        }
    }

    private static float side(float[] sides, int axis, int u, int v, int i, float way, float p, float q) { return sides[axis * 3 + i] * way + sides[u * 3 + i] * p + sides[v * 3 + i] * q; }

    /** As the game does with its blocks: the top has the most light. */
    private static float shade(float[] sides, int axis, float way) {
        float x = sides[axis * 3] * way, y = sides[axis * 3 + 1] * way, z = sides[axis * 3 + 2] * way, ax = Math.abs(x), ay = Math.abs(y), az = Math.abs(z);
        return SHADES[ay >= ax && ay >= az ? y > 0 ? 3 : 2 : ax > az ? 0 : 4];
    }

    private void ring(float age, int color, Painter.Paint.Corners corners) {
        float light = Math.min(1, 1.17f * (1 - clamp(age / 0.8f)));
        if (light <= 0) return;
        final int parts = 36;
        float radius = 16 * (0.3f + out(age / 0.75f) * 2.6f), y = 0.4f - body.ground * 16;
        for (int i = 0; i < parts; i++) {
            double from = Math.PI * 2 * i / parts, to = Math.PI * 2 * (i + 1) / parts;
            float ax = (float) Math.cos(from), az = (float) Math.sin(from), bx = (float) Math.cos(to), bz = (float) Math.sin(to);
            for (int j = 0; j < 4; j++) {
                float inner = radius + 16 * (-0.11f + 0.21f * BANDS[j]), outer = radius + 16 * (-0.11f + 0.21f * BANDS[j + 1]);
                int in = Colors.fade(color, light * Motion.soft(BANDS[j])), out = Colors.fade(color, light * Motion.soft(BANDS[j + 1]));
                corners.add(ax * inner, y, az * inner, 0, 0, in);
                corners.add(bx * inner, y, bz * inner, 0, 0, in);
                corners.add(bx * outer, y, bz * outer, 0, 0, out);
                corners.add(ax * outer, y, az * outer, 0, 0, out);
            }
        }
    }

    /** Always seen from the front. */
    private void column(float age, int color, double eyeX, double eyeZ, Painter.Paint.Corners corners) {
        float light = Motion.arch(age / 1.1f) * 0.75f;
        if (light <= 0) return;
        double lookX = eyeX - body.x, lookZ = eyeZ - body.z, far = Math.max(1e-3, Math.sqrt(lookX * lookX + lookZ * lookZ));
        float sideX = (float) (-lookZ / far), sideZ = (float) (lookX / far), tall = 16 * 3.6f * out(age / 0.4f);
        for (int pass = 0; pass < 2; pass++) {
            float wide = 16 * (pass == 0 ? 0.95f : 0.3f);
            int paint = pass == 0 ? color : Colors.mix(color, 0xffffffff, 0.62f);
            for (int up = 0; up < 5; up++)
                for (int j = 0; j < 4; j++)
                    for (int k = 0; k < 4; k++) {
                        float v = (up + (k > 1 ? 1 : 0)) / 5f, u = BANDS[j + (k == 1 || k == 2 ? 1 : 0)], x = u * wide * (1 - 0.3f * v);
                        corners.add(sideX * x, tall * v, sideZ * x, 0, 0, Colors.fade(paint, light * Motion.soft(u) * Motion.soft(v)));
                    }
        }
    }
}
