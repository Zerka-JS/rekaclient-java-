package rekaclient.cosmetics;

/** A rotation, as a quaternion: two of them can be mixed without a jump, which angles do not allow. */
final class Turn {
    static final Turn NONE = new Turn(0, 0, 0, 1);

    private final float x, y, z, w;

    private Turn(float x, float y, float z, float w) {
        float length = (float) Math.sqrt(x * x + y * y + z * z + w * w);
        this.x = x / length;
        this.y = y / length;
        this.z = z / length;
        this.w = w / length;
    }

    /** What brings the axes "from" to the axes "to". */
    static Turn between(Vec3[] from, Vec3[] to) {
        float[] m = new float[9];
        for (int i = 0; i < 3; i++) {
            Vec3 a = to[i], b = from[i];
            m[0] += a.x * b.x;
            m[1] += a.x * b.y;
            m[2] += a.x * b.z;
            m[3] += a.y * b.x;
            m[4] += a.y * b.y;
            m[5] += a.y * b.z;
            m[6] += a.z * b.x;
            m[7] += a.z * b.y;
            m[8] += a.z * b.z;
        }
        float trace = m[0] + m[4] + m[8];
        if (trace > 0) return new Turn(m[7] - m[5], m[2] - m[6], m[3] - m[1], 1 + trace);
        if (m[0] > m[4] && m[0] > m[8]) return new Turn(1 + m[0] - m[4] - m[8], m[1] + m[3], m[2] + m[6], m[7] - m[5]);
        if (m[4] > m[8]) return new Turn(m[1] + m[3], 1 + m[4] - m[0] - m[8], m[5] + m[7], m[2] - m[6]);
        return new Turn(m[2] + m[6], m[5] + m[7], 1 + m[8] - m[0] - m[4], m[3] - m[1]);
    }

    /** From an axis, whose length is the angle in radians. */
    static Turn around(Vec3 axis) {
        float angle = axis.length();
        if (angle < 1e-6f) return NONE;
        float s = (float) Math.sin(angle / 2) / angle;
        return new Turn(axis.x * s, axis.y * s, axis.z * s, (float) Math.cos(angle / 2));
    }

    /** The opposite of around(), by the shortest way: the angle is at most half a turn. */
    Vec3 axis() {
        float sign = w < 0 ? -1 : 1, s = (float) Math.sqrt(x * x + y * y + z * z);
        if (s < 1e-6f) return Vec3.ZERO;
        float angle = 2 * (float) Math.atan2(s, Math.abs(w));
        return new Vec3(x, y, z).times(sign * angle / s);
    }

    /** The other one first, then this one. */
    Turn times(Turn o) {
        return new Turn(w * o.x + x * o.w + y * o.z - z * o.y, w * o.y - x * o.z + y * o.w + z * o.x, w * o.z + x * o.y - y * o.x + z * o.w, w * o.w - x * o.x - y * o.y - z * o.z);
    }

    Turn back() { return new Turn(-x, -y, -z, w); }

    Matrix matrix() {
        return new Matrix(1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w), 0,
                2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w), 0,
                2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y), 0);
    }
}
