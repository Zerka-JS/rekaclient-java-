package rekaclient.cosmetics;

import static rekaclient.cosmetics.Joints.BLADE;
import static rekaclient.cosmetics.Joints.GRIP;
import static rekaclient.cosmetics.Joints.HANDLE;
import static rekaclient.cosmetics.Joints.KNIFE;
import static rekaclient.cosmetics.Joints.MOVE_X;
import static rekaclient.cosmetics.Joints.MOVE_Y;
import static rekaclient.cosmetics.Joints.MOVE_Z;
import static rekaclient.cosmetics.Joints.SCREEN;
import static rekaclient.cosmetics.Joints.TURN_X;
import static rekaclient.cosmetics.Joints.TURN_Y;
import static rekaclient.cosmetics.Joints.TURN_Z;

/** How each knife moves when it is held like a sword. The screen joint is the hand: x goes to the right, y up and z towards the eyes. */
final class KnifeMoves {
    final Hold onScreen, inHand;
    final Act takeOut;
    final Act[] inspects; // The same ones as with the arms: see ArmMoves
    final Act[] slashes; // One after the other

    private KnifeMoves(Hold onScreen, Act takeOut, Act... inspects) {
        this.onScreen = onScreen;
        this.takeOut = takeOut;
        this.inspects = inspects;
        // As a player with the arm down sees it: x to the right, y up, z backwards
        inHand = new Hold(v(0, 0.25f, -1), v(0, -1, -0.25f), v(0, 0.4f, 0.4f), 0.8f);
        slashes = new Act[]{firstSlash(), secondSlash()};
    }

    static KnifeMoves of(String knife) { return knife.equals("karambit") ? KARAMBIT : knife.equals("butterfly") ? BUTTERFLY : M9; }

    private static Vec3 v(float x, float y, float z) { return new Vec3(x, y, z); }

    /** Cuts downwards. The movement of the arm is added to it, see ARM. */
    private static Act firstSlash() {
        return new Act(1, false)
                .track(SCREEN, MOVE_X, 0, 0.25f, 5, 0.5f, 1, -5).track(SCREEN, MOVE_Y, 0, 0.22f, 2.5f, 0.25f, 0.6f, -1.5f, 0.6f, 1, -1).track(SCREEN, MOVE_Z, 0, 0.25f, -6, 0.5f, 1, 6)
                .track(SCREEN, TURN_Z, 0, 0.16f, -22, 0.14f, 0.45f, 66, 0.55f, 1, -44).track(GRIP, TURN_X, 0, 0.25f, -24, 0.5f, 1, 24);
    }

    /** Comes back with the other side of the hand. */
    private static Act secondSlash() {
        return new Act(1, false)
                .track(SCREEN, MOVE_X, 0, 0.2f, -1, 0.2f, 0.55f, 11, 0.6f, 1, -10).track(SCREEN, MOVE_Y, 0, 0.2f, -1, 0.2f, 0.5f, 3.5f, 0.6f, 1, -2.5f).track(SCREEN, MOVE_Z, 0, 0.2f, -7, 0.6f, 1, 7)
                .track(SCREEN, TURN_Z, 0, 0.2f, 38, 0.2f, 0.52f, -84, 0.6f, 1, 46).track(GRIP, TURN_X, 0, 0.2f, 150, 0.55f, 1, -150);
    }

    /** What the arm of the player does when they strike. */
    static final Act ARM = new Act(1, false)
            .track(SCREEN, MOVE_X, 0, 0.24f, -14, 0.35f, 1, 14).track(SCREEN, MOVE_Y, 0, 0.16f, 6, 0.2f, 0.65f, -11, 0.65f, 1, 5);

    /** The sword is raised in front of the player, to block: the channels of the screen. */
    static final float[] GUARD = {-20, 10, 50, -9, 4, 2};

    /** The knife comes to the middle of the screen, shows its side, and goes back at the end. */
    private static Act lookedAt(float length) {
        return new Act(length, false).track(SCREEN, MOVE_X, 0, 0.7f, -5, length - 0.8f, length, 5).track(SCREEN, MOVE_Y, 0, 0.7f, 2, length - 0.8f, length, -2)
                .track(SCREEN, TURN_Y, 0, 0.8f, 22, length - 0.9f, length, -22).track(SCREEN, TURN_Z, 0, 0.8f, -16, length - 0.9f, length, 16);
    }

    private static Act burst() {
        Act act = lookedAt(4.3f).track(GRIP, TURN_X, 0.05f, 0.75f, 32, 3.5f, 4.2f, -32).track(SCREEN, MOVE_Z, 2.7f, 3.2f, 3, 3.5f, 4.2f, -3);
        for (int i = 0; i < 8; i++) {
            float at = 0.8f + i * 0.27f;
            int way = i % 2 == 0 ? -1 : 1;
            act.track(BLADE, TURN_Z, at, at + 0.24f, way * 172).track(HANDLE, TURN_Z, at + 0.06f, at + 0.32f, way * 176).track(SCREEN, MOVE_X, at, at + 0.27f, way * 1.5f).track(SCREEN, TURN_Z, at, at + 0.27f, way * -14);
        }
        return act;
    }

    /** The finger stays in the ring, and the knife turns around it. */
    private static final KnifeMoves KARAMBIT = new KnifeMoves(new Hold(v(-0.6f, 0.52f, -0.6f), v(-0.6f, -0.72f, 0.05f), v(-1.1f, 2.2f, -0.6f), 0.88f),
            new Act(1.15f, true)
                    .track(SCREEN, MOVE_Y, 0, 0.35f, 9, 0.1f, 0.4f, 5, 0.65f, 1.1f, -5).track(SCREEN, MOVE_X, 0.1f, 0.4f, -3, 0.65f, 1.1f, 3)
                    .track(SCREEN, MOVE_Z, 0, 0.3f, -6, 0.65f, 1.1f, 6).track(SCREEN, TURN_X, 0, 0.5f, -20).track(GRIP, TURN_X, 0.55f, 1.15f, 24)
                    .track(KNIFE, TURN_Z, 0, 0.6f, -400, 0.35f, 1.1f, -320),
            new Act(5.4f, false)
                    .track(SCREEN, MOVE_X, 0, 0.7f, -4.5f, 1.3f, 1.8f, -2, 3, 3.5f, 2, 4.6f, 5.4f, 4.5f)
                    .track(SCREEN, MOVE_Y, 0, 0.7f, 1.5f, 1.3f, 1.8f, 5.5f, 3, 3.5f, -5.5f, 4.6f, 5.4f, -1.5f).track(SCREEN, MOVE_Z, 1.3f, 1.8f, -7, 3, 3.5f, 7)
                    .track(SCREEN, TURN_Y, 0, 0.8f, 26, 0.8f, 1.5f, -14, 4.5f, 5.4f, -12).track(SCREEN, TURN_Z, 0, 0.8f, -18, 3.6f, 4.4f, 10, 4.5f, 5.4f, 8)
                    .track(GRIP, TURN_X, 0.05f, 0.8f, 30, 0.9f, 1.5f, -30, 3.3f, 4, 172, 4.5f, 5.3f, 188)
                    .track(KNIFE, TURN_Z, 1.4f, 2.2f, -360, 1.9f, 2.6f, -360, 2.3f, 3.3f, -360),
            // Seven turns, then a stop near the eyes
            lookedAt(4.9f).track(GRIP, TURN_X, 0.05f, 0.8f, 6, 4, 4.8f, -6).track(SCREEN, MOVE_Y, 0.5f, 1.2f, 6, 2.5f, 3.5f, -1.5f, 3.9f, 4.7f, -4.5f).track(SCREEN, MOVE_Z, 0.5f, 1.2f, -5, 2.5f, 3.5f, 6, 3.9f, 4.7f, -1).track(KNIFE, TURN_Z, 1, 3.5f, -2520),
            // In the air
            lookedAt(4.8f).track(GRIP, TURN_X, 0.05f, 0.8f, 6, 4, 4.7f, -6).track(SCREEN, MOVE_Y, 1.3f, 1.6f, -1.5f, 1.6f, 1.8f, 1.5f, 2.5f, 2.65f, -1.5f, 2.65f, 3, 1.5f).toss(SCREEN, MOVE_Y, 1.75f, 2.55f, 6)
                    .track(SCREEN, MOVE_Y, 0.5f, 1.1f, 4.5f, 3.7f, 4.6f, -4.5f).track(SCREEN, MOVE_Z, 0.5f, 1.1f, -7, 2.7f, 3.3f, 7).spin(KNIFE, TURN_Z, 1.05f, 1.75f, -360, 1.7f, 2.6f, -1080, 2.55f, 3.25f, -360),
            // A cut to the left, another one to the right
            lookedAt(4.75f).track(GRIP, TURN_X, 0.05f, 0.8f, 6, 3.9f, 4.6f, -6).track(SCREEN, MOVE_Z, 0.5f, 1.1f, -7, 2.8f, 3.5f, 6, 3.9f, 4.6f, 1).track(SCREEN, MOVE_X, 0.6f, 0.95f, 5, 0.95f, 1.2f, -13, 1.7f, 2, 1, 2, 2.26f, 11, 2.6f, 3.2f, -4)
                    .track(SCREEN, MOVE_Y, 0.6f, 0.95f, 3, 0.95f, 1.2f, -2, 1.6f, 2, 3, 2, 2.26f, -2.5f, 2.6f, 3.2f, 2.5f, 3.8f, 4.6f, -4).track(SCREEN, TURN_Z, 0.95f, 1.2f, 20, 1.6f, 2, -20, 2, 2.26f, -16, 2.6f, 3.2f, 16)
                    .spin(KNIFE, TURN_Z, 1.35f, 2, -360, 2.45f, 3.2f, -720),
            // Near the eyes, slowly
            lookedAt(5.4f).track(GRIP, TURN_X, 0.05f, 0.8f, 6, 1, 1.9f, 18, 1.9f, 2.7f, -36, 2.8f, 3.6f, 18, 4.5f, 5.2f, -6).track(SCREEN, MOVE_Z, 0.3f, 1.1f, 2, 2.4f, 3, -4, 3.4f, 4, 4, 4.4f, 5.2f, -2).track(SCREEN, MOVE_X, 0.3f, 1.1f, -1.5f, 4.4f, 5.2f, 1.5f)
                    .track(SCREEN, MOVE_Y, 0.3f, 1.1f, 4, 2.4f, 3, 1.5f, 3.4f, 4, -1.5f, 4.4f, 5.2f, -4).track(KNIFE, TURN_Z, 2.5f, 3.9f, -360));

    /** Closed at the start: the blade swings out, then the other handle comes back against the first one. */
    private static final KnifeMoves BUTTERFLY = new KnifeMoves(new Hold(v(-0.55f, 0.5f, -0.62f), v(-0.55f, -0.75f, -0.15f), v(-0.6f, 2.4f, -0.4f), 0.92f),
            new Act(1.25f, true)
                    .track(SCREEN, MOVE_Y, 0, 0.35f, 12, 0.4f, 0.65f, 1.4f, 0.7f, 1.1f, -1.4f).track(SCREEN, TURN_X, 0, 0.45f, -25)
                    .track(GRIP, TURN_X, 0.15f, 0.55f, 180, 0.6f, 1.05f, 180).track(SCREEN, TURN_Z, 0.05f, 0.4f, 40, 0.45f, 0.8f, -60, 0.8f, 1.2f, 20)
                    .track(BLADE, TURN_Z, 0.05f, 0.38f, 180, 0.42f, 0.65f, -165, 0.7f, 1, 165)
                    .track(HANDLE, TURN_Z, 0.12f, 0.5f, 180, 0.48f, 0.75f, -170, 0.78f, 1.15f, 170),
            new Act(5.6f, false)
                    .track(SCREEN, MOVE_X, 0, 0.7f, -5, 4.8f, 5.6f, 5).track(SCREEN, MOVE_Y, 0, 0.7f, 2, 1.9f, 2.3f, 1.6f, 2.5f, 3, -1.6f, 4.8f, 5.6f, -2)
                    .track(SCREEN, TURN_Y, 0, 0.8f, 24, 4.7f, 5.6f, -24).track(SCREEN, TURN_Z, 0, 0.8f, -16, 1, 1.4f, 34, 1.5f, 2, -44, 2.1f, 2.7f, 36, 3, 3.6f, -20, 4.7f, 5.5f, 10)
                    .track(GRIP, TURN_X, 0.05f, 0.8f, 32, 1.1f, 1.6f, 148, 1.9f, 2.5f, 180, 3.3f, 4, 180, 4.7f, 5.5f, 180)
                    .track(BLADE, TURN_Z, 1, 1.35f, -170, 1.45f, 1.85f, 170, 1.95f, 2.25f, -175, 2.4f, 2.8f, 175)
                    .track(HANDLE, TURN_Z, 1.08f, 1.45f, -175, 1.55f, 2, 175, 2.02f, 2.35f, -180, 2.5f, 2.95f, 180)
                    .track(KNIFE, TURN_Z, 2.05f, 2.75f, -360),
            // It opens and closes eight times
            burst(),
            // Closed in the air, open again when it comes back
            lookedAt(4.6f).track(GRIP, TURN_X, 0.05f, 0.8f, 32, 2.8f, 3.4f, 148, 3.7f, 4.5f, 180).track(BLADE, TURN_Z, 0.75f, 1.05f, -172, 1.75f, 2.12f, 172).track(HANDLE, TURN_Z, 0.8f, 1.12f, -176, 1.8f, 2.2f, 176)
                    .track(SCREEN, MOVE_Y, 1, 1.2f, -1.5f, 1.2f, 1.4f, 1.5f, 2.15f, 2.35f, -1.5f, 2.35f, 2.7f, 1.5f).toss(SCREEN, MOVE_Y, 1.35f, 2.21f, 7).track(SCREEN, MOVE_Z, 2.3f, 2.9f, 3, 3.6f, 4.4f, -3).spin(KNIFE, TURN_Z, 1.35f, 2.21f, -720),
            // Near the eyes, slowly
            lookedAt(5.4f).track(GRIP, TURN_X, 0.05f, 0.8f, 32, 2.5f, 3.2f, 148, 4.4f, 5.2f, 180).track(SCREEN, MOVE_Z, 0.6f, 1.6f, 5, 4.2f, 5, -5).track(SCREEN, MOVE_X, 0.6f, 1.6f, -1.5f, 4.2f, 5, 1.5f)
                    .track(BLADE, TURN_Z, 1.15f, 1.75f, -172, 1.8f, 2.4f, 172, 3.3f, 3.7f, -172, 3.72f, 4.15f, 172).track(HANDLE, TURN_Z, 1.28f, 1.88f, -176, 1.92f, 2.55f, 176, 3.38f, 3.78f, -176, 3.8f, 4.25f, 176));

    /** Rises while it turns in the palm. Then, to look at it: one side, a throw in the air, the other side. */
    private static final KnifeMoves M9 = new KnifeMoves(new Hold(v(-0.55f, 0.5f, -0.62f), v(-0.5f, -0.78f, -0.18f), v(-0.4f, 2.2f, -0.4f), 0.92f),
            new Act(1, true)
                    .track(SCREEN, MOVE_Y, 0, 0.45f, 13, 0.35f, 0.6f, 1.2f, 0.6f, 0.95f, -1.2f).track(SCREEN, MOVE_X, 0, 0.5f, -3)
                    .track(SCREEN, TURN_X, 0, 0.55f, -40).track(KNIFE, TURN_Z, 0.08f, 0.72f, -360).track(GRIP, TURN_X, 0.1f, 0.85f, 90),
            new Act(4.4f, false)
                    .track(SCREEN, MOVE_X, 0, 0.7f, -5, 3.6f, 4.4f, 5).track(SCREEN, MOVE_Y, 0, 0.7f, 1.6f, 1.75f, 2.05f, 3.4f, 2.05f, 2.45f, -3.4f, 3.6f, 4.4f, -1.6f)
                    .track(SCREEN, TURN_Z, 0, 0.8f, -14, 0.8f, 1.8f, 8, 2.4f, 3.4f, -10, 3.5f, 4.4f, 16).track(SCREEN, TURN_Y, 0, 0.8f, 22, 0.7f, 1.8f, -10, 3.5f, 4.4f, -12)
                    .track(GRIP, TURN_X, 0.05f, 0.75f, 38, 0.9f, 1.7f, -16, 2.3f, 3, 158, 3.5f, 4.35f, 180)
                    .track(KNIFE, TURN_Z, 1.7f, 2.45f, -360),
            // To the other side of the screen, and back
            lookedAt(4.4f).track(GRIP, TURN_X, 0.05f, 0.75f, 38, 1.85f, 2.4f, 142, 3.6f, 4.3f, 180).spin(SCREEN, MOVE_X, 0.98f, 1.52f, -9, 2.78f, 3.32f, 9).toss(SCREEN, MOVE_Y, 0.98f, 1.52f, 5, 2.78f, 3.32f, 5)
                    .spin(KNIFE, TURN_Z, 0.98f, 1.52f, 360, 2.78f, 3.32f, -360),
            // In the air, then one side and the other one
            lookedAt(4.4f).track(GRIP, TURN_X, 0.05f, 0.75f, 38, 2.5f, 3.3f, 142, 3.5f, 4.25f, 180).track(SCREEN, MOVE_Y, 0.6f, 0.85f, -1.5f, 0.85f, 1.05f, 1.5f, 1.82f, 2, -1.5f, 2, 2.4f, 1.5f).toss(SCREEN, MOVE_Y, 1, 1.86f, 7)
                    .track(SCREEN, MOVE_Z, 2.1f, 2.7f, 3, 3.5f, 4.3f, -3).spin(KNIFE, TURN_Z, 1, 1.86f, -1080),
            // Flat, near the eyes
            lookedAt(5.1f).track(GRIP, TURN_X, 0.05f, 0.8f, 38, 1.4f, 2.6f, 180, 2.95f, 3.75f, 360, 4.2f, 4.9f, 142).track(SCREEN, TURN_Z, 0.4f, 1.1f, 40, 4.1f, 4.8f, -40).track(SCREEN, MOVE_X, 0.4f, 1.1f, 2, 4.1f, 4.8f, -2)
                    .track(SCREEN, MOVE_Z, 0.4f, 1.2f, 5, 4, 4.8f, -5).track(SCREEN, MOVE_Y, 0.4f, 1.2f, 1, 4, 4.8f, -1));
}
