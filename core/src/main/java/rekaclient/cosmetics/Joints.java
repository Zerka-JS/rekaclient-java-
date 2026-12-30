package rekaclient.cosmetics;

/** The angles and the shifts of the parts of a knife, in degrees and in units of the model. */
public final class Joints {
    public static final int SCREEN = 0, GRIP = 1, KNIFE = 2, BLADE = 3, HANDLE = 4, COUNT = 5;
    public static final int TURN_X = 0, TURN_Y = 1, TURN_Z = 2, MOVE_X = 3, MOVE_Y = 4, MOVE_Z = 5, CHANNELS = 6;

    /** One joint after the other, with the channels of each one together. */
    public final float[] values = new float[COUNT * CHANNELS];
    private final float[] found = new float[CHANNELS];

    float get(int joint, int channel) { return values[joint * CHANNELS + channel]; }

    /** What the hand of the player does when the knife is held like a sword. */
    Matrix screen() {
        return Matrix.move(values[MOVE_X], values[MOVE_Y], values[MOVE_Z]).times(Matrix.turnZ(values[TURN_Z])).times(Matrix.turnY(values[TURN_Y])).times(Matrix.turnX(values[TURN_X]));
    }

    /** Null when this bone is not a joint. */
    float[] of(Bone.Role role) {
        int joint;
        switch (role) {
            case GRIP: joint = GRIP; break;
            case KNIFE: joint = KNIFE; break;
            case BLADE: joint = BLADE; break;
            case HANDLE: joint = HANDLE; break;
            default: return null;
        }
        System.arraycopy(values, joint * CHANNELS, found, 0, CHANNELS);
        return found;
    }
}
