package rekaclient.cosmetics;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.InflaterInputStream;

/** The shape of a knife, from its .knife file. The colors are not there: Knives adds them. */
final class KnifeMesh {
    private static final Map<String, KnifeMesh> KNOWN = new ConcurrentHashMap<>();

    static final class Part {
        int parent; // -1 for the part that the hand holds
        Vec3 pivot;
        float[] quads;      // The real shape
        float[] boxQuads;   // The same shape with a few boxes, to see it from far away
    }

    final Part[] parts;
    final int size; // Of the texture, in pixels

    /** For each pixel of the texture. */
    final byte[] material; // 0 when nothing uses it
    final float[] shade, shine; // Multiplies the color, and white that is added
    final float[] along, across; // From the handle (0) to the tip (1), and from the back of the blade (0) to its edge (1)
    final float[] x, y; // Its place on the knife

    static KnifeMesh get(String knife) {
        KnifeMesh known = KNOWN.get(knife);
        if (known != null) return known;
        KnifeMesh mesh;
        try {
            mesh = new KnifeMesh(unpack(knife));
        } catch (IOException e) {
            throw new IllegalStateException("This knife cannot be read: " + knife, e);
        }
        KnifeMesh before = KNOWN.putIfAbsent(knife, mesh);
        return before != null ? before : mesh;
    }

    private static ByteBuffer unpack(String knife) throws IOException {
        ByteArrayOutputStream packed = new ByteArrayOutputStream();
        try (InputStream in = Catalog.open("knives/" + knife + ".knife")) { copy(in, packed); }
        byte[] bytes = packed.toByteArray(); // Its real size, then the content
        ByteArrayOutputStream content = new ByteArrayOutputStream();
        copy(new InflaterInputStream(new ByteArrayInputStream(bytes, 4, bytes.length - 4)), content);
        return ByteBuffer.wrap(content.toByteArray()).order(ByteOrder.LITTLE_ENDIAN);
    }

    private static void copy(InputStream in, ByteArrayOutputStream out) throws IOException {
        byte[] buffer = new byte[1 << 16];
        for (int count = in.read(buffer); count >= 0; count = in.read(buffer)) out.write(buffer, 0, count);
    }

    private KnifeMesh(ByteBuffer in) {
        in.getInt(); // The kind of file
        parts = new Part[in.getShort() & 0xffff];
        size = in.getShort() & 0xffff;
        float[][] positions = new float[parts.length][], places = new float[parts.length][];
        int[][] triangles = new int[parts.length][];
        for (int p = 0; p < parts.length; p++) {
            Part part = parts[p] = new Part();
            int parent = in.get() & 255;
            part.parent = parent == 255 ? -1 : parent;
            part.pivot = new Vec3(in.getFloat(), in.getFloat(), in.getFloat());
            int points = in.getInt(), count = in.getInt();
            float[] position = positions[p] = new float[points * 3], normal = new float[points * 3], place = places[p] = new float[points * 2];
            for (int i = 0; i < position.length; i++) position[i] = in.getShort() / 1000f;
            for (int i = 0; i < normal.length; i++) normal[i] = in.get() / 127f;
            for (int i = 0; i < place.length; i++) place[i] = (in.getShort() & 0xffff) / 65535f;
            int[] corners = triangles[p] = new int[count * 3];
            for (int i = 0; i < corners.length; i++) corners[i] = in.getShort() & 0xffff;
            part.quads = quadsOf(position, normal, place, corners);

            float side = in.getFloat();
            int boxes = in.getInt();
            List<Cube> cubes = new ArrayList<>(boxes);
            for (int i = 0; i < boxes; i++) {
                Vec3 origin = new Vec3(in.getFloat(), in.getFloat(), in.getFloat());
                Vec3 boxSize = new Vec3(side, side, in.getFloat());
                float u0 = in.getShort() & 0xffff, v0 = in.getShort() & 0xffff, u1 = in.getShort() & 0xffff, v1 = in.getShort() & 0xffff;
                cubes.add(new Cube(origin, boxSize, Vec3.ZERO, Vec3.ZERO,
                        new float[]{u0, v0, 1, 1, u1, v1, 1, 1, u0, v0, 1, 1, u0, v0, 1, 1, u0, v0, 1, 1, u1, v1, 1, 1}));
            }
            part.boxQuads = Cube.quadsOf(cubes, size, size);
        }

        int pixels = size * size;
        material = new byte[pixels];
        float[] values = plane(in, 1);
        for (int i = 0; i < pixels; i++) material[i] = (byte) values[i];
        shade = plane(in, 128);
        shine = plane(in, 255);
        along = plane(in, 255);
        across = plane(in, 255);
        x = new float[pixels];
        y = new float[pixels];
        for (int p = 0; p < parts.length; p++) locate(positions[p], places[p], triangles[p]);
    }

    /** Each line starts with its first value, then come the differences. */
    private float[] plane(ByteBuffer in, float divisor) {
        float[] values = new float[size * size];
        int value = 0;
        for (int i = 0; i < values.length; i++) {
            int difference = in.get() & 255;
            value = i % size == 0 ? difference : value + difference & 255;
            values[i] = value / divisor;
        }
        return values;
    }

    /** Two triangles that share a side make one shape with four corners: half as much work for the graphics card. */
    private static float[] quadsOf(float[] position, float[] normal, float[] place, int[] triangles) {
        int count = triangles.length / 3;
        Map<Long, Integer> sides = new java.util.HashMap<>();
        for (int t = 0; t < count; t++)
            for (int i = 0; i < 3; i++) sides.put(side(triangles[t * 3 + i], triangles[t * 3 + (i + 1) % 3]), t * 3 + i);

        boolean[] isDone = new boolean[count];
        float[] out = new float[count * Bone.QUAD];
        int at = 0;
        for (int t = 0; t < count; t++) {
            if (isDone[t]) continue;
            isDone[t] = true;
            int[] corners = {triangles[t * 3], triangles[t * 3 + 1], triangles[t * 3 + 2], triangles[t * 3 + 2]};
            for (int i = 0; i < 3; i++) {
                int a = triangles[t * 3 + i], b = triangles[t * 3 + (i + 1) % 3];
                Integer other = sides.get(side(b, a)); // The neighbour goes the other way along the side
                if (other == null || isDone[other / 3]) continue;
                isDone[other / 3] = true;
                int far = triangles[other / 3 * 3 + (other % 3 + 2) % 3];
                corners = new int[]{b, triangles[t * 3 + (i + 2) % 3], a, far}; // Cut from b to a, as before
                break;
            }
            for (int corner : corners) {
                out[at++] = -position[corner * 3];
                out[at++] = position[corner * 3 + 1];
                out[at++] = position[corner * 3 + 2];
                out[at++] = place[corner * 2];
                out[at++] = place[corner * 2 + 1];
            }
            out[at++] = -normal[corners[0] * 3];
            out[at++] = normal[corners[0] * 3 + 1];
            out[at++] = normal[corners[0] * 3 + 2];
        }
        return java.util.Arrays.copyOf(out, at);
    }

    private static long side(int from, int to) { return (long) from << 32 | to; }

    /** Tells each pixel where it is on the knife. The ones just around the triangles follow too: they hide the seams. */
    private void locate(float[] position, float[] place, int[] triangles) {
        final float around = 3.5f;
        for (int pass = 0; pass < 2; pass++) { // The pixels that are really on a triangle have the last word
            boolean isInside = pass == 1;
            float margin = isInside ? 0.5f : around;
            for (int t = 0; t < triangles.length; t += 3) {
                int a = triangles[t], b = triangles[t + 1], c = triangles[t + 2];
                float ax = place[a * 2] * size, ay = place[a * 2 + 1] * size, bx = place[b * 2] * size, by = place[b * 2 + 1] * size, cx = place[c * 2] * size, cy = place[c * 2 + 1] * size;
                float area = (bx - ax) * (cy - ay) - (by - ay) * (cx - ax);
                if (Math.abs(area) < 1e-4f) continue;
                int top = limit(Math.min(ay, Math.min(by, cy)) - margin), bottom = limit(Math.max(ay, Math.max(by, cy)) + margin + 1);
                int left = limit(Math.min(ax, Math.min(bx, cx)) - margin), right = limit(Math.max(ax, Math.max(bx, cx)) + margin + 1);
                for (int row = top; row < bottom; row++)
                    for (int column = left; column < right; column++) {
                        float px = column + 0.5f - ax, py = row + 0.5f - ay;
                        float wb = (px * (cy - ay) - py * (cx - ax)) / area, wc = ((bx - ax) * py - (by - ay) * px) / area;
                        if (isInside && (wb < -0.01f || wc < -0.01f || wb + wc > 1.01f)) continue;
                        int index = row * size + column;
                        x[index] = position[a * 3] + wb * (position[b * 3] - position[a * 3]) + wc * (position[c * 3] - position[a * 3]);
                        y[index] = position[a * 3 + 1] + wb * (position[b * 3 + 1] - position[a * 3 + 1]) + wc * (position[c * 3 + 1] - position[a * 3 + 1]);
                    }
            }
        }
    }

    private int limit(float value) { return (int) Math.max(0, Math.min(size, value)); }
}
