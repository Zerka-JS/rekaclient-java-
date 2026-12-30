package rekaclient.cosmetics;

/** Where the knife goes, with directions that can be read: where the point and the sharp side look. */
final class Hold {
    final Vec3 tip, edge, position;
    final float scale;

    Hold(Vec3 tip, Vec3 edge, Vec3 position, float scale) {
        this.tip = tip;
        this.edge = edge;
        this.position = position;
        this.scale = scale;
    }

    /** The same place with a larger or a smaller knife, in percent: everything grows around the fist. */
    Hold resized(int percent) { return percent == 100 ? this : new Hold(tip, edge, position.times(percent / 100f), scale * percent / 100); }

    /** From the drawing of the knife to this place. */
    Matrix place(Matrix frame, Vec3 at) {
        Vec3 a = tip.unit();
        Vec3 b = edge.minus(a.times(edge.dot(a))).unit();
        Vec3 c = a.cross(b);
        // In the drawing, the point looks towards -x, the edge towards -y and their product towards +z
        Matrix wanted = new Matrix(-a.x, -b.x, c.x, 0, -a.y, -b.y, c.y, 0, -a.z, -b.z, c.z, 0);
        return Matrix.move(at).times(frame).times(wanted).times(Matrix.scale(scale)).times(Matrix.move(0, -8, 0));
    }
}
