package rekaclient.draw;

/** Draws in the world. The places are the ones of the world, in blocks. */
public interface WorldCanvas {
    /** The thickness is in blocks. Hidden behind the blocks unless it is seen through. */
    void line(double x0, double y0, double z0, double x1, double y1, double z1, float thickness, int color, boolean isSeenThrough);

    /** A flat shape with four corners, that is seen from both sides. */
    void quad(double x0, double y0, double z0, double x1, double y1, double z1, double x2, double y2, double z2, double x3, double y3, double z3, int color, boolean isSeenThrough);
}
