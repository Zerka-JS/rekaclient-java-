package rekaclient.cosmetics;

import static rekaclient.cosmetics.Joints.BLADE;
import static rekaclient.cosmetics.Joints.GRIP;
import static rekaclient.cosmetics.Joints.HANDLE;
import static rekaclient.cosmetics.Joints.KNIFE;
import static rekaclient.cosmetics.Joints.MOVE_X;
import static rekaclient.cosmetics.Joints.MOVE_Y;
import static rekaclient.cosmetics.Joints.MOVE_Z;
import static rekaclient.cosmetics.Joints.TURN_X;
import static rekaclient.cosmetics.Joints.TURN_Z;

/**
 * The arms of the player, when they hold a knife like in CS2. The places are on the screen: x goes to the right, y up and z towards
 * the eyes, which are at 0. One unit is a sixteenth of a block.
 */
final class ArmMoves {
    private static final Vec3 FIST = new Vec3(6, 13.5f, 0); // The middle of the right one in the drawing of the arm
    private static final float ARM_END = 24;

    /** Where an arm is at some moment. */
    private static final class Key {
        final float time;
        final Vec3 fist, elbow, tip; // The place of the fist, the direction of the elbow, and where the thing in the hand points

        Key(float time, Vec3 fist, Vec3 elbow, Vec3 tip) {
            this.time = time;
            this.fist = fist;
            this.elbow = elbow;
            this.tip = tip;
        }

        Key at(float moment) { return new Key(moment, fist, elbow, tip); }
    }

    /** A movement of both arms, and of the knife in the hand. */
    static final class Clip {
        final Key[] right, left; // With the pose at rest, at the start or at the end or at both
        final Act knife;

        private Clip(Key rest, Key leftRest, Key[] right, Key[] left, Act knife) {
            this.right = withRest(rest, right, knife);
            this.left = withRest(leftRest, left, knife);
            this.knife = knife;
        }

        private static Key[] withRest(Key rest, Key[] keys, Act knife) {
            int before = knife.isArrival ? 0 : 1;
            Key[] all = new Key[keys.length + before + 1];
            if (before == 1) all[0] = rest.at(0);
            System.arraycopy(keys, 0, all, before, keys.length);
            all[all.length - 1] = rest.at(knife.length);
            return all;
        }
    }

    final Hold grip; // In the fist: y goes to the elbow, the front of the arm is at -z
    final Clip takeOut, inspect;
    final Clip[] slashes;
    private final Key rest, leftRest;

    private ArmMoves(Hold grip, Key rest, Key[] takeOut, Key[] leftTakeOut, Act takeOutAct, Key[] inspect, Key[] leftInspect, Act inspectAct, Vec3 high, Vec3 low, Vec3 back, Vec3 away) {
        this.grip = grip;
        this.rest = rest;
        leftRest = k(0, -10.2f, -9.6f, -17, v(-0.42f, -0.5f, 0.76f), LEFT_TIP);
        this.takeOut = new Clip(rest, leftRest, takeOut, leftTakeOut, takeOutAct);
        this.inspect = new Clip(rest, leftRest, inspect, leftInspect, inspectAct);
        // The first strike cuts from the right to the left, the second one comes back
        Vec3 leftElbow = v(-0.4f, -0.5f, 0.76f);
        Key[] left = {k(0.22f, -12, -13.5f, -16, leftElbow, LEFT_TIP), k(0.6f, -12, -13, -16, leftElbow, LEFT_TIP)};
        Key[] first = {k(0.14f, 11.2f, -6, -19, v(0.35f, -0.72f, 0.6f), high), k(0.4f, 0, -8.6f, -19.5f, v(0.66f, -0.5f, 0.56f), low), k(0.62f, 3, -12.5f, -17.5f, v(0.58f, -0.5f, 0.64f), low)};
        Key[] second = {k(0.16f, 0.5f, -9, -18.5f, v(0.68f, -0.52f, 0.52f), back), k(0.46f, 11.6f, -6.6f, -19.5f, v(0.28f, -0.76f, 0.58f), away), k(0.7f, 11.6f, -9.4f, -18, v(0.34f, -0.68f, 0.64f), away)};
        slashes = new Clip[]{new Clip(rest, leftRest, first, left, new Act(1, false)), new Clip(rest, leftRest, second, left, new Act(1, false))};
    }

    static ArmMoves of(String knife) { return knife.equals("karambit") ? KARAMBIT : knife.equals("butterfly") ? BUTTERFLY : M9; }

    // ---- From a moment to a pose

    void rest(int fov, HandPose out) {
        out.right = arm(rest, fov, FIST.x, grip.tip);
        out.left = arm(leftRest, fov, -FIST.x, LEFT_FRONT);
    }

    void pose(Clip clip, float time, int fov, HandPose out) {
        out.right = arm(between(clip.right, time), fov, FIST.x, grip.tip);
        out.left = arm(between(clip.left, time), fov, -FIST.x, LEFT_FRONT);
        clip.knife.addTo(out.joints, time);
    }

    private static HandPose.Arm arm(Key key, int fov, float fistX, Vec3 tipInFist) {
        Key shown = hideEnd(key, fov);
        // The screen looks at the front of the player's model from behind: x and z are the other way round
        Turn turn = Turn.between(axes(new Vec3(0, 1, 0), tipInFist), axes(turnBack(shown.elbow), turnBack(shown.tip)));
        return new HandPose.Arm(shown.fist, turn);
    }

    /** From the drawing of an arm to the screen. */
    static Matrix onScreen(HandPose.Arm arm, boolean isRight) {
        Matrix screen = new Matrix(-1, 0, 0, 0, 0, 1, 0, 0, 0, 0, -1, 0);
        return Matrix.move(arm.fist).times(screen).times(arm.turn.matrix()).times(Matrix.move(isRight ? -FIST.x : FIST.x, -FIST.y, -FIST.z));
    }

    /** From the drawing of a knife to the one of the right arm. The size is in percent. */
    Matrix inFist(int size) {
        Hold grip = this.grip.resized(size);
        return Matrix.move(FIST).times(grip.place(Matrix.IDENTITY, grip.position));
    }

    private static Vec3 turnBack(Vec3 v) { return new Vec3(-v.x, v.y, -v.z); }

    /** The axes of a frame: one of them is given, and the second one as near as possible to a direction. */
    private static Vec3[] axes(Vec3 first, Vec3 second) {
        Vec3 a = first.unit(), b = second.minus(a.times(second.dot(a))).unit();
        return new Vec3[]{a, b, a.cross(b)};
    }

    /** Goes through all the keys without stopping at each of them. */
    private static Key between(Key[] keys, float time) {
        int next = 0;
        while (next < keys.length && keys[next].time <= time) next++;
        if (next == 0) return keys[0];
        if (next == keys.length) return keys[keys.length - 1];
        Key b = keys[next - 1], c = keys[next], a = next == 1 ? null : keys[next - 2], d = next + 1 == keys.length ? null : keys[next + 1];
        return new Key(time, smooth(time, a, b, c, d, a == null ? null : a.fist, b.fist, c.fist, d == null ? null : d.fist),
                smooth(time, a, b, c, d, a == null ? null : a.elbow.unit(), b.elbow.unit(), c.elbow.unit(), d == null ? null : d.elbow.unit()),
                smooth(time, a, b, c, d, a == null ? null : a.tip.unit(), b.tip.unit(), c.tip.unit(), d == null ? null : d.tip.unit()));
    }

    private static Vec3 smooth(float time, Key a, Key b, Key c, Key d, Vec3 p, Vec3 q, Vec3 r, Vec3 s) {
        float length = c.time - b.time, t = (time - b.time) / length, t2 = t * t, t3 = t2 * t;
        Vec3 leaving = a == null ? Vec3.ZERO : r.minus(p).times(length / (c.time - a.time));
        Vec3 arriving = d == null ? Vec3.ZERO : s.minus(q).times(length / (d.time - b.time));
        return q.times(2 * t3 - 3 * t2 + 1).plus(leaving.times(t3 - 2 * t2 + t)).plus(r.times(3 * t2 - 2 * t3)).plus(arriving.times(t3 - t2));
    }

    /** The arm of the player is short: seen with a large field of view, its other end could show up. It then comes nearer, just enough. */
    private static Key hideEnd(Key key, int fov) {
        float limit = (float) Math.tan(Math.toRadians(Math.min(fov + 5, 110) / 2f));
        if (isEndHidden(key, limit)) return key;
        float low = 0, high = 1;
        for (int i = 0; i < 16; i++) {
            float middle = (low + high) / 2;
            if (isEndHidden(nearer(key, middle), limit)) high = middle;
            else low = middle;
        }
        return nearer(key, high);
    }

    private static Key nearer(Key key, float by) {
        Vec3 elbow = key.elbow.unit();
        return new Key(key.time, key.fist.plus(v(0.8f, -2.4f, 5).times(by)), elbow.plus(v(0.36f, -0.5f, 0.79f).minus(elbow).times(by)).unit(), key.tip);
    }

    /** The middle of the end, with some room for its width. A screen of 16 by 9 is the usual one. */
    private static boolean isEndHidden(Key key, float limit) {
        Vec3 end = key.fist.plus(key.elbow.unit().times(ARM_END - FIST.y));
        return end.z > -1 || Math.max(Math.abs(end.y) - 2.2f, (Math.abs(end.x) - 2.2f) * 9 / 16) > -end.z * limit;
    }

    // ---- What each knife does

    private static final Vec3 LEFT_FRONT = new Vec3(0, 0, -1); // The front of the other hand
    private static final Vec3 LEFT_TIP = new Vec3(0.45f, 0.75f, -0.2f);

    private static Vec3 v(float x, float y, float z) { return new Vec3(x, y, z); }
    private static Key k(float time, float x, float y, float z, Vec3 elbow, Vec3 tip) { return new Key(time, new Vec3(x, y, z), elbow, tip); }
    private static Key[] keys(Key... keys) { return keys; }
    private static Key leftAway(float time) { return k(time, -11.5f, -18, -13, v(-0.35f, -0.6f, 0.7f), LEFT_TIP); }

    /** An act of its own: it can be used only once, because the tracks are added to it. */
    private static Act act(float length, boolean isArrival) { return new Act(length, isArrival); }

    private static final ArmMoves KARAMBIT = karambit(), BUTTERFLY = butterfly(), M9 = m9();

    /**
     * The finger is in the ring, on the left of the fist, and the blade comes out on the right. The palm looks down.
     * To look at the knife, the hand turns over: the palm looks at the eyes, the ring is above and the blade goes to the left.
     */
    private static ArmMoves karambit() {
        Vec3 elbow = v(0.48f, -0.58f, 0.66f), tip = v(0.95f, 0.2f, 0.25f), lifted = v(0.42f, -0.8f, 0.42f), turning = v(0.1f, -0.75f, -0.65f), shown = v(-0.85f, -0.45f, 0), half = v(0.45f, -0.7f, 0.55f);
        final float above = 3.2f, beside = -3.2f, along = -2.4f, across = 2.2f; // It turns next to the arm, and not through it. The ring comes on the finger
        return new ArmMoves(new Hold(v(0, 0.5f, 1), v(0, -1, 0.5f), v(0, -1.2f, 1.6f), 0.72f), k(0, 6.6f, -7.4f, -17.5f, elbow, tip),
                keys(k(0, 10, -19, -14, elbow, tip), k(0.4f, 5.6f, -6, -18.5f, elbow, tip), k(0.8f, 6, -6.8f, -18, elbow, tip)), keys(leftAway(0), leftAway(0.45f)),
                act(1.15f, true).track(KNIFE, TURN_Z, 0, 0.55f, 380, 0.3f, 0.95f, 340).track(KNIFE, MOVE_Z, 0.75f, 1.1f, -above).track(KNIFE, MOVE_X, 0.75f, 1.1f, -along).track(KNIFE, MOVE_Y, 0.75f, 1.1f, -across),
                keys(k(0.35f, 6.2f, -6.2f, -18, half, turning), k(0.8f, 5.6f, -4.4f, -18.5f, lifted, shown), k(1.3f, 5.4f, -4, -18.5f, lifted, shown),
                        k(2, 6, -3, -20, lifted, shown), k(3, 6, -3, -20, lifted, shown), k(3.7f, 5, -4.2f, -18, v(0.52f, -0.76f, 0.38f), v(-0.8f, -0.4f, 0.3f)),
                        k(4.5f, 5.4f, -4.4f, -18, lifted, shown), k(5.05f, 6.2f, -6.2f, -18, half, turning)), keys(leftAway(0.6f), leftAway(4.8f)),
                act(5.5f, false).track(KNIFE, MOVE_Z, 0.45f, 0.95f, beside, 4.4f, 5, -beside).track(KNIFE, MOVE_X, 0.45f, 0.95f, along, 4.4f, 5, -along)
                        .track(KNIFE, MOVE_Y, 0.45f, 0.95f, across, 4.4f, 5, -across).track(KNIFE, TURN_Z, 1.45f, 2.2f, 360, 1.95f, 2.6f, 360, 2.3f, 3.2f, 360),
                v(0.95f, 0.25f, 0.1f), v(0.7f, 0.5f, 0.5f), v(0.75f, 0.45f, 0.5f), v(0.95f, 0, 0.1f));
    }

    private static ArmMoves m9() {
        Vec3 elbow = v(0.2f, -0.77f, 0.6f), tip = v(-0.88f, 0.42f, -0.22f);
        return new ArmMoves(new Hold(v(0, -0.7f, -1), v(0, -1, 0.7f), v(0, 0.2f, 0.2f), 0.76f), k(0, 9.4f, -8.2f, -17.5f, elbow, tip),
                keys(k(0, 11, -20, -14, elbow, v(0.2f, 0.7f, -0.7f)), k(0.34f, 7, -6.4f, -18, v(0.55f, -0.6f, 0.6f), v(0.1f, 0.95f, -0.4f)), k(0.62f, 8.2f, -7.4f, -18, elbow, v(-0.95f, 0.36f, -0.25f))),
                keys(leftAway(0), leftAway(0.35f)), act(1, true).track(GRIP, TURN_X, 0.05f, 0.55f, 360),
                keys(k(0.7f, 4.8f, -6.6f, -17.5f, v(0.62f, -0.62f, 0.42f), v(0, 0.95f, -0.1f)), k(1.5f, 4.6f, -6.2f, -17, v(0.7f, -0.56f, 0.4f), v(0.5f, 0.85f, -0.1f)),
                        k(2.6f, 4.8f, -6.4f, -17, v(0.6f, -0.62f, 0.45f), v(0.2f, 0.95f, 0.1f)), k(3.6f, 5, -6.4f, -17, v(0.66f, -0.58f, 0.42f), v(-0.1f, 0.95f, 0))),
                keys(leftAway(0.6f), leftAway(4)), act(4.8f, false).track(GRIP, TURN_X, 1.6f, 2.3f, 180, 3.4f, 4.1f, 180),
                v(-0.72f, 0.42f, -0.55f), v(-0.95f, -0.25f, -0.2f), v(-0.9f, 0.1f, -0.4f), v(-0.35f, 0.4f, -0.85f));
    }

    /** Closed at the start. The hand turns it flat, so that nothing goes through the arm. */
    private static ArmMoves butterfly() {
        Vec3 elbow = v(0.2f, -0.77f, 0.6f), tip = v(-0.88f, 0.42f, -0.22f), raised = v(0.5f, -0.7f, 0.5f), up = v(-0.35f, 0.9f, -0.1f), straight = v(-0.2f, 0.95f, 0);
        return new ArmMoves(new Hold(v(0, -0.7f, -1), v(0, -1, 0.7f), v(0, 0.6f, 0.2f), 0.78f), k(0, 9.4f, -8.2f, -17.5f, elbow, tip),
                keys(k(0, 11, -20, -14, elbow, tip), k(0.35f, 6.4f, -6.2f, -18.5f, raised, up), k(0.75f, 6.8f, -6.4f, -18.5f, raised, up)), keys(leftAway(0), leftAway(0.5f)),
                act(1.25f, true).track(GRIP, TURN_X, 0.75f, 1.2f, -90).track(BLADE, TURN_Z, 0.05f, 0.38f, 180, 0.42f, 0.65f, -165, 0.7f, 1, 165)
                        .track(HANDLE, TURN_Z, 0.12f, 0.5f, 180, 0.48f, 0.75f, -170, 0.78f, 1.15f, 170),
                keys(k(0.6f, 5.4f, -6.2f, -18, raised, up), k(1.1f, 5.4f, -5.6f, -18.5f, raised, straight), k(2.9f, 5.4f, -5.6f, -18.5f, raised, straight),
                        k(3.8f, 4.8f, -6, -17.5f, v(0.66f, -0.6f, 0.4f), v(0.15f, 0.95f, 0)), k(4.6f, 5, -6, -17.5f, v(0.6f, -0.62f, 0.4f), v(-0.1f, 0.95f, 0))),
                keys(leftAway(0.6f), leftAway(5)),
                act(5.6f, false).track(GRIP, TURN_X, 0.6f, 1.05f, 90, 2.95f, 3.5f, 90, 4.6f, 5.3f, 180).track(BLADE, TURN_Z, 1, 1.35f, -170, 1.45f, 1.85f, 170, 1.95f, 2.25f, -175, 2.4f, 2.8f, 175)
                        .track(HANDLE, TURN_Z, 1.08f, 1.45f, -175, 1.55f, 2, 175, 2.02f, 2.35f, -180, 2.5f, 2.95f, 180),
                v(-0.72f, 0.42f, -0.55f), v(-0.95f, -0.25f, -0.2f), v(-0.9f, 0.1f, -0.4f), v(-0.35f, 0.4f, -0.85f));
    }

    /** The knife is raised in front of the player, to block in the old versions of the game. */
    void guard(int fov, HandPose out) {
        rest(fov, out);
        out.right = arm(k(0, 4.6f, -6.4f, -16.5f, v(0.62f, -0.6f, 0.45f), this == KARAMBIT ? v(-0.5f, 0.75f, -0.35f) : v(-0.72f, 0.66f, -0.2f)), fov, FIST.x, grip.tip);
    }
}
