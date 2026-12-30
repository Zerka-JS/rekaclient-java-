package rekaclient.cosmetics;

import java.io.DataInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.zip.InflaterInputStream;

/**
 * Something to draw. One unit is a sixteenth of a block, y goes up and the player looks towards -z, with their right arm at -x.
 * The shapes and the matrices have x the other way round, see {@link Matrix}.
 */
public final class Model {
    /** From there to the model of the player in this version of the game, where y goes down and starts at the neck. */
    public static final Matrix TO_PLAYER = new Matrix(-1, 0, 0, 0, 0, -1, 0, 24, 0, 0, 1, 0);

    public final Texture texture;
    public final boolean glows; // Stays bright in the dark
    public final float liveliness; // How much faster it moves while the player runs or glides
    final Bone[] bones;

    Model(Texture texture, boolean glows, float liveliness, List<Bone> bones) {
        this.texture = texture;
        this.glows = glows;
        this.liveliness = liveliness;
        this.bones = bones.toArray(new Bone[0]);
    }

    /** What the player does: it changes where the things that they wear go. */
    public static final class Worn {
        public Matrix body = TO_PLAYER, head = TO_PLAYER; // See part()
        public Matrix levelHead = TO_PLAYER; // The head, without looking up or down
        public boolean hasChestplate; // The cape stays outside of it, as in the game
        private float capeTurnX, capeTurnY, capeTurnZ; // In degrees

        /** Where a part of the player's model is: its pivot and its angles in radians, as the game has them. */
        public static Matrix part(float x, float y, float z, float turnX, float turnY, float turnZ) {
            return Matrix.move(x, y, z).times(Matrix.turnZ((float) Math.toDegrees(turnZ))).times(Matrix.turnY((float) Math.toDegrees(turnY)))
                    .times(Matrix.turnX((float) Math.toDegrees(turnX)));
        }

        public void setBody(float x, float y, float z, float turnX, float turnY, float turnZ) { body = part(x, y, z, turnX, turnY, turnZ).times(TO_PLAYER); }

        public void setHead(float x, float y, float z, float turnX, float turnY, float turnZ) {
            head = part(x, y, z, turnX, turnY, turnZ).times(TO_PLAYER);
            levelHead = part(x, y, z, 0, turnY, turnZ).times(TO_PLAYER);
        }

        /** How the wind moves the cape, in degrees and with the names of the game: it rises, it follows the player and it goes to the side. */
        public void setCape(float flap, float lean, float side) {
            // The turns of the game: X by 6 + lean / 2 + flap, then Z by side / 2, then Y the other way. In our axes, x and y go the other way.
            // The bone turns in another order, and it is turned by half a circle when nothing moves.
            Matrix turned = Matrix.turnX(-(6 + lean / 2 + flap)).times(Matrix.turnZ(side / 2)).times(Matrix.turnY(side / 2 + 180));
            capeTurnX = -(float) Math.toDegrees(Math.atan2(turned.get(2, 1), turned.get(2, 2)));
            capeTurnY = -(float) Math.toDegrees(Math.asin(Math.max(-1, Math.min(1, -turned.get(2, 0))))) - 180;
            capeTurnZ = (float) Math.toDegrees(Math.atan2(turned.get(1, 0), turned.get(0, 0)));
        }
    }

    /** Draws something that the player wears, in the axes of the player's model. */
    public void drawWorn(double time, Worn worn, Vertices out) { draw(time, TO_PLAYER, worn, null, out); }

    /** Draws at the given place. The joints are the ones of a knife, or null. */
    public void draw(double time, Matrix world, Joints joints, Vertices out) { draw(time, world, null, joints, out); }

    private void draw(double time, Matrix world, Worn worn, Joints joints, Vertices out) {
        Matrix[] places = places(time, world, worn, joints);
        for (int i = 0; i < bones.length; i++) emit(bones[i].quads, places[i], out);
    }

    Matrix[] places(double time, Matrix world, Worn worn, Joints joints) {
        Matrix[] places = new Matrix[bones.length];
        for (int i = 0; i < bones.length; i++) {
            Bone bone = bones[i];
            Matrix parent = bone.parent < 0 ? world : places[bone.parent];
            float turnX = 0, turnY = 0, turnZ = 0, moveX = 0, moveY = 0, moveZ = 0;
            if (worn != null) {
                switch (bone.role) {
                    case ROOT: parent = world; break;
                    case BODY: parent = worn.body; break;
                    case HEAD: parent = worn.head; break;
                    case CAPE:
                        turnX = worn.capeTurnX;
                        turnY = worn.capeTurnY;
                        turnZ = worn.capeTurnZ;
                        if (worn.hasChestplate) {
                            moveY = 0.85f;
                            moveZ = 1.1f;
                        }
                        break;
                    default:
                }
                if (bone.staysLevel) parent = worn.levelHead;
            } else if (joints != null) {
                float[] values = joints.of(bone.role);
                if (values != null) { // The bones of the game have x the other way round
                    turnX = -values[0];
                    turnY = -values[1];
                    turnZ = values[2];
                    moveX = -values[3];
                    moveY = values[4];
                    moveZ = values[5];
                }
            }
            places[i] = parent.times(bone.place(time, turnX, turnY, turnZ, moveX, moveY, moveZ));
        }
        return places;
    }

    private static void emit(float[] quads, Matrix place, Vertices out) {
        float[] m = place.m;
        for (int at = 0; at < quads.length; at += Bone.QUAD) {
            float a = quads[at + 20], b = quads[at + 21], c = quads[at + 22];
            float nx = m[0] * a + m[1] * b + m[2] * c, ny = m[4] * a + m[5] * b + m[6] * c, nz = m[8] * a + m[9] * b + m[10] * c;
            float size = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            nx /= size;
            ny /= size;
            nz /= size;
            for (int corner = at; corner < at + 20; corner += 5) {
                float x = quads[corner], y = quads[corner + 1], z = quads[corner + 2];
                out.add(place.x(x, y, z), place.y(x, y, z), place.z(x, y, z), quads[corner + 3], quads[corner + 4], nx, ny, nz);
            }
        }
    }

    /** How many corners a drawing has. */
    public int cornerCount() {
        int count = 0;
        for (Bone bone : bones) count += bone.quads.length / Bone.QUAD * 4;
        return count;
    }

    // ---- Files, see tools/export-cosmetics

    static Model read(String name) {
        try (DataInputStream in = new DataInputStream(new java.io.BufferedInputStream(new InflaterInputStream(Catalog.open(name))))) {
            boolean glows = in.readUnsignedByte() != 0;
            float liveliness = in.readFloat();
            Image image = readImage(in);
            List<Bone> bones = new ArrayList<>();
            int count = in.readUnsignedShort();
            for (int i = 0; i < count; i++) {
                byte[] text = new byte[in.readUnsignedShort()];
                in.readFully(text);
                int parent = in.readUnsignedByte();
                Vec3 pivot = readVec(in), rotation = readVec(in);
                boolean staysLevel = in.readUnsignedByte() != 0;
                Wave[] waves = null;
                if (in.readUnsignedByte() != 0) {
                    waves = new Wave[6];
                    for (int w = 0; w < 6; w++)
                        waves[w] = new Wave(in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat());
                }
                Cube[] cubes = new Cube[in.readUnsignedShort()];
                for (int c = 0; c < cubes.length; c++) {
                    Vec3 origin = readVec(in), size = readVec(in), turnPivot = readVec(in), turn = readVec(in);
                    float[] faces = new float[24];
                    for (int f = 0; f < faces.length; f++) faces[f] = in.readFloat();
                    cubes[c] = new Cube(origin, size, turnPivot, turn, faces);
                }
                bones.add(new Bone(new String(text, java.nio.charset.StandardCharsets.UTF_8), parent == 255 ? -1 : parent, pivot, rotation, staysLevel, waves,
                        Cube.quadsOf(Arrays.asList(cubes), image.width, image.height), false));
            }
            return new Model(new Texture(image, false), glows, liveliness, bones);
        } catch (IOException e) {
            throw new IllegalStateException("This cosmetic cannot be read: " + name, e);
        }
    }

    /** The same shape as the other capes, with any picture outside. The inside has the color of its lower edge. */
    static Model cape(Image outside) {
        final int inside = 20, gap = 2;
        int color = outside.get(outside.width / 2, outside.height - 1), w = outside.width, h = outside.height;
        Image texture = new Image(w + gap + inside, h);
        texture.put(outside, 0, 0);
        for (int y = 0; y < h; y++) for (int x = w + gap; x < texture.width; x++) {
            float shade = 0.95f + 0.07f * Colors.noise(x - w - gap, y, 18);
            texture.set(x, y, Colors.of(255, (int) Math.min(255, Colors.red(color) * shade), (int) Math.min(255, Colors.green(color) * shade), (int) Math.min(255, Colors.blue(color) * shade)));
        }
        float[] faces = {0, 0, w, h, w + gap, 0, inside, h, 0, 0, 1, h, w - 1, 0, 1, h, 0, 0, w, 1, 0, h - 1, w, 1};
        Cube cube = new Cube(new Vec3(-5.05f, 7.9f, 2.95f), new Vec3(10.1f, 16.1f, 1.05f), Vec3.ZERO, Vec3.ZERO, faces);
        float[] quads = Cube.quadsOf(java.util.Collections.singletonList(cube), texture.width, texture.height), none = new float[0];
        List<Bone> bones = new ArrayList<>();
        bones.add(new Bone("root", -1, Vec3.ZERO, Vec3.ZERO, false, null, none, false));
        bones.add(new Bone("body", 0, new Vec3(0, 24, 0), Vec3.ZERO, false, null, none, false));
        bones.add(new Bone("cape", 1, new Vec3(0, 24, 3), new Vec3(0, 180, 0), false, null, quads, false));
        return new Model(new Texture(texture, false), false, 0, bones);
    }

    static Vec3 readVec(DataInputStream in) throws IOException { return new Vec3(in.readFloat(), in.readFloat(), in.readFloat()); }

    static Image readImage(DataInputStream in) throws IOException {
        Image image = new Image(in.readUnsignedShort(), in.readUnsignedShort());
        byte[] bytes = new byte[image.pixels.length * 4];
        in.readFully(bytes);
        for (int i = 0; i < image.pixels.length; i++)
            image.pixels[i] = Colors.of(bytes[i * 4 + 3] & 255, bytes[i * 4] & 255, bytes[i * 4 + 1] & 255, bytes[i * 4 + 2] & 255);
        return image;
    }
}
