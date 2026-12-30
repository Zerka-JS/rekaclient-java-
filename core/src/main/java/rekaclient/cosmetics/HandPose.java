package rekaclient.cosmetics;

/** Everything in front of the camera at some moment. */
final class HandPose {
    /** The place of a fist on the screen, and how the arm is turned around it. */
    static final class Arm {
        final Vec3 fist;
        final Turn turn;

        Arm(Vec3 fist, Turn turn) {
            this.fist = fist;
            this.turn = turn;
        }
    }

    Arm right, left; // Null when the knife is held like a sword: the hand is then a joint
    final Joints joints = new Joints();
}
