package rekaclient.cosmetics;

/** A place or a direction. It never changes. */
public final class Vec3 {
    public static final Vec3 ZERO = new Vec3(0, 0, 0);

    public final float x, y, z;

    public Vec3(float x, float y, float z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public Vec3 plus(Vec3 other) { return new Vec3(x + other.x, y + other.y, z + other.z); }
    public Vec3 minus(Vec3 other) { return new Vec3(x - other.x, y - other.y, z - other.z); }
    public Vec3 times(float by) { return new Vec3(x * by, y * by, z * by); }
    public float dot(Vec3 other) { return x * other.x + y * other.y + z * other.z; }
    public Vec3 cross(Vec3 other) { return new Vec3(y * other.z - z * other.y, z * other.x - x * other.z, x * other.y - y * other.x); }
    public float length() { return (float) Math.sqrt(dot(this)); }
    public Vec3 unit() { return times(1 / length()); }
    public boolean isZero() { return x == 0 && y == 0 && z == 0; }
}
