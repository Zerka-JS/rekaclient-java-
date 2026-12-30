package rekaclient.cosmetics;

/** A part of a model that moves in one piece. */
public final class Bone {
    /** What the game or a movement does with it. */
    public enum Role { NONE, ROOT, BODY, HEAD, CAPE, GRIP, KNIFE, BLADE, HANDLE }

    /** For each of the four corners: x, y, z, u, v. Then the direction of the face. */
    static final int QUAD = 23;

    final String name;
    final int parent; // -1 for none. The parents always come first
    final Vec3 pivot, rotation;
    final boolean staysLevel; // Does not tilt with the head
    final Wave[] waves; // Three turns, three moves. Null when nothing moves
    final float[] quads; // Next to each other, see QUAD
    final boolean isMesh; // The shape of a knife: the light is in its texture
    final Role role;

    Bone(String name, int parent, Vec3 pivot, Vec3 rotation, boolean staysLevel, Wave[] waves, float[] quads, boolean isMesh) {
        this.name = name;
        this.parent = parent;
        this.pivot = pivot;
        this.rotation = rotation;
        this.staysLevel = staysLevel;
        this.waves = waves;
        this.quads = quads;
        this.isMesh = isMesh;
        this.role = roleOf(name);
    }

    private static Role roleOf(String name) {
        switch (name) {
            case "root": case "waist": return Role.ROOT;
            case "body": return Role.BODY;
            case "head": return Role.HEAD;
            case "cape": return Role.CAPE;
            case "grip": return Role.GRIP;
            case "knife": return Role.KNIFE;
            case "blade": return Role.BLADE;
            case "handle": return Role.HANDLE;
            default: return Role.NONE;
        }
    }

    /** Where the bone goes, inside of its parent. */
    Matrix place(double time, float turnX, float turnY, float turnZ, float moveX, float moveY, float moveZ) {
        float ax = rotation.x + turnX, ay = rotation.y + turnY, az = rotation.z + turnZ;
        if (waves == null) return Matrix.turnAround(pivot, ax, ay, az, moveX, moveY, moveZ);
        return Matrix.turnAround(pivot, ax + waves[0].at(time), ay + waves[1].at(time), az + waves[2].at(time),
                moveX + waves[3].at(time), moveY + waves[4].at(time), moveZ + waves[5].at(time));
    }
}
