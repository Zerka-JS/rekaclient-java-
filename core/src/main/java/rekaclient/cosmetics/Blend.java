package rekaclient.cosmetics;

/**
 * Goes from one movement to another without a jump. The difference between what was on the screen and the start of the new movement
 * becomes zero in a short time, and leaves with the speed that things had.
 */
final class Blend {
    /** Right fist, right turn, left fist, left turn, then the joints. */
    private static final int ARMS = 12, SIZE = ARMS + Joints.COUNT * Joints.CHANNELS;

    private final float[] start = new float[SIZE], speed = new float[SIZE], length = new float[SIZE];
    private double from = -1;
    private float longest;

    void clear() { longest = 0; }

    /** "now" is where things are, "before" is where they were some time ago, and "next" is the start of the new movement. */
    void begin(double time, float duration, HandPose now, HandPose before, float passed, HandPose next) {
        from = time;
        longest = duration;
        float[] gap = gap(now, next), move = gap(now, before);
        for (int i = 0; i < SIZE; i++) {
            float x = gap[i], v = passed > 0 ? move[i] / passed : 0;
            if (x == 0 || x * v > 0) v = 0; // Going away: it would first go too far
            start[i] = x;
            speed[i] = v;
            length[i] = v == 0 ? duration : Math.min(duration, -5 * x / v);
        }
    }

    /** What is between two poses. An angle takes the shortest way. */
    private static float[] gap(HandPose to, HandPose from) {
        float[] gap = new float[SIZE];
        if (to.right != null && from.right != null) {
            put(gap, 0, to.right.fist.minus(from.right.fist));
            put(gap, 3, to.right.turn.times(from.right.turn.back()).axis());
            put(gap, 6, to.left.fist.minus(from.left.fist));
            put(gap, 9, to.left.turn.times(from.left.turn.back()).axis());
        }
        for (int i = 0; i < to.joints.values.length; i++) {
            float difference = to.joints.values[i] - from.joints.values[i];
            gap[ARMS + i] = i % Joints.CHANNELS < Joints.MOVE_X ? difference - 360 * Math.round(difference / 360) : difference;
        }
        return gap;
    }

    private static void put(float[] list, int at, Vec3 v) {
        list[at] = v.x;
        list[at + 1] = v.y;
        list[at + 2] = v.z;
    }

    /** Adds what is left of the difference. */
    void apply(double now, HandPose pose) {
        float time = (float) (now - from);
        if (time >= longest) return;
        if (pose.right != null) {
            pose.right = moved(pose.right, time, 0);
            pose.left = moved(pose.left, time, 6);
        }
        for (int i = 0; i < pose.joints.values.length; i++) pose.joints.values[i] += left(ARMS + i, time);
    }

    private HandPose.Arm moved(HandPose.Arm arm, float time, int at) {
        Vec3 shift = new Vec3(left(at, time), left(at + 1, time), left(at + 2, time)), axis = new Vec3(left(at + 3, time), left(at + 4, time), left(at + 5, time));
        return new HandPose.Arm(arm.fist.plus(shift), Turn.around(axis).times(arm.turn));
    }

    /** The curve of the fifth degree that leaves with the given place and speed, and stops at zero without a shock. */
    private float left(int i, float time) {
        float x = start[i], end = length[i];
        if (x == 0 || time >= end) return 0;
        float sign = Math.signum(x), v = speed[i] * sign;
        x = Math.abs(x);
        float t1 = end, t2 = t1 * t1, t3 = t2 * t1, a0 = Math.max(0, (-8 * v * t1 - 20 * x) / t2);
        float a = -(a0 * t2 + 6 * v * t1 + 12 * x) / (2 * t2 * t3), b = (3 * a0 * t2 + 16 * v * t1 + 30 * x) / (2 * t2 * t2), c = -(3 * a0 * t2 + 12 * v * t1 + 20 * x) / (2 * t3);
        float value = ((((a * time + b) * time + c) * time + a0 / 2) * time + v) * time + x;
        return sign * Math.max(0, value);
    }
}
