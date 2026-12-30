package rekaclient.cosmetics;

/**
 * Three rows of four numbers: a turn and a move. The angles are in degrees.
 * The axes are the ones of the models with x the other way round, as usual in 3D.
 */
public final class Matrix {
    public static final Matrix IDENTITY = new Matrix(1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0);

    final float[] m;

    public Matrix(float... values) {
        if (values.length != 12) throw new IllegalArgumentException("A matrix has 12 numbers");
        m = values;
    }

    public float get(int row, int column) { return m[row * 4 + column]; }

    public Matrix times(Matrix other) {
        float[] result = new float[12];
        for (int row = 0; row < 3; row++)
            for (int column = 0; column < 4; column++) {
                float sum = column == 3 ? m[row * 4 + 3] : 0;
                for (int i = 0; i < 3; i++) sum += m[row * 4 + i] * other.m[i * 4 + column];
                result[row * 4 + column] = sum;
            }
        return new Matrix(result);
    }

    public Vec3 times(Vec3 p) { return new Vec3(x(p.x, p.y, p.z), y(p.x, p.y, p.z), z(p.x, p.y, p.z)); }

    public float x(float px, float py, float pz) { return m[0] * px + m[1] * py + m[2] * pz + m[3]; }
    public float y(float px, float py, float pz) { return m[4] * px + m[5] * py + m[6] * pz + m[7]; }
    public float z(float px, float py, float pz) { return m[8] * px + m[9] * py + m[10] * pz + m[11]; }

    public static Matrix move(float x, float y, float z) { return new Matrix(1, 0, 0, x, 0, 1, 0, y, 0, 0, 1, z); }
    public static Matrix move(Vec3 by) { return move(by.x, by.y, by.z); }
    public static Matrix scale(float x, float y, float z) { return new Matrix(x, 0, 0, 0, 0, y, 0, 0, 0, 0, z, 0); }
    public static Matrix scale(float by) { return scale(by, by, by); }

    public static Matrix turnX(float angle) {
        float s = sin(angle), c = cos(angle);
        return new Matrix(1, 0, 0, 0, 0, c, -s, 0, 0, s, c, 0);
    }

    public static Matrix turnY(float angle) {
        float s = sin(angle), c = cos(angle);
        return new Matrix(c, 0, s, 0, 0, 1, 0, 0, -s, 0, c, 0);
    }

    public static Matrix turnZ(float angle) {
        float s = sin(angle), c = cos(angle);
        return new Matrix(c, -s, 0, 0, s, c, 0, 0, 0, 0, 1, 0);
    }

    /** The rotations of a model turn around x, then y, then z. */
    public static Matrix turn(float x, float y, float z) { return turnZ(z).times(turnY(-y)).times(turnX(-x)); }

    public static Matrix turnAround(Vec3 pivot, float turnX, float turnY, float turnZ, float moveX, float moveY, float moveZ) {
        Matrix turn = turn(turnX, turnY, turnZ);
        // The same as move(pivot + shift) × turn × move(-pivot)
        float[] r = turn.m;
        float px = pivot.x, py = -pivot.y, pz = -pivot.z;
        r[3] = turn.x(px, py, pz) - pivot.x - moveX;
        r[7] = turn.y(px, py, pz) + pivot.y + moveY;
        r[11] = turn.z(px, py, pz) + pivot.z + moveZ;
        return turn;
    }

    public static Matrix turnAround(Vec3 pivot, Vec3 angles) { return turnAround(pivot, angles.x, angles.y, angles.z, 0, 0, 0); }

    private static float sin(float angle) { return (float) Math.sin(Math.toRadians(angle)); }
    private static float cos(float angle) { return (float) Math.cos(Math.toRadians(angle)); }
}
