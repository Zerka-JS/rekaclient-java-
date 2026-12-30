package rekaclient.draw;

/** Makes the lines of the world out of flat shapes that always face the camera: every graphics card draws them in the same way. */
public abstract class Ribbons implements WorldCanvas {
    private double eyeX, eyeY, eyeZ;

    protected void lookFrom(double x, double y, double z) {
        eyeX = x;
        eyeY = y;
        eyeZ = z;
    }

    @Override public void line(double x0, double y0, double z0, double x1, double y1, double z1, float thickness, int color, boolean isSeenThrough) {
        double dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (length < 1e-6) return;
        double half = thickness / 2, more = half / length; // A bit longer, so that the corners are full
        x0 -= dx * more;
        y0 -= dy * more;
        z0 -= dz * more;
        x1 += dx * more;
        y1 += dy * more;
        z1 += dz * more;
        double[] a = side(x0, y0, z0, dx, dy, dz, half), b = side(x1, y1, z1, dx, dy, dz, half);
        quad(x0 - a[0], y0 - a[1], z0 - a[2], x0 + a[0], y0 + a[1], z0 + a[2], x1 + b[0], y1 + b[1], z1 + b[2], x1 - b[0], y1 - b[1], z1 - b[2], color, isSeenThrough);
    }

    /** Across the line and across the view. */
    private double[] side(double x, double y, double z, double dx, double dy, double dz, double size) {
        double lookX = x - eyeX, lookY = y - eyeY, lookZ = z - eyeZ;
        double sx = dy * lookZ - dz * lookY, sy = dz * lookX - dx * lookZ, sz = dx * lookY - dy * lookX;
        double length = Math.sqrt(sx * sx + sy * sy + sz * sz);
        if (length < 1e-9) return new double[3]; // The camera is on the line
        return new double[]{sx / length * size, sy / length * size, sz / length * size};
    }
}
