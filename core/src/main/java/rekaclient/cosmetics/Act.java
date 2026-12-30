package rekaclient.cosmetics;

import java.util.ArrayList;
import java.util.List;

/** A movement of the knife. Its steps add up: they can overlap. */
final class Act {
    /** Goes further by the given amount between two moments, slowly at both ends. */
    private static final class Track {
        final int joint, channel;
        final float[] steps; // Start, end, amount

        Track(int joint, int channel, float[] steps) {
            this.joint = joint;
            this.channel = channel;
            this.steps = steps;
        }
    }

    final float length; // In seconds. The strikes go from 0 to 1, whatever the speed of the player
    final boolean isArrival; // The steps lead to the usual place of the knife, instead of leaving from there
    private final List<Track> tracks = new ArrayList<>();

    Act(float length, boolean isArrival) {
        this.length = length;
        this.isArrival = isArrival;
    }

    Act track(int joint, int channel, float... steps) {
        tracks.add(new Track(joint, channel, steps));
        return this;
    }

    void addTo(Joints joints, float time) {
        for (Track track : tracks) {
            float value = 0;
            for (int i = 0; i < track.steps.length; i += 3) {
                float part = Math.max(0, Math.min(1, (time - track.steps[i]) / (track.steps[i + 1] - track.steps[i])));
                value += track.steps[i + 2] * (0.5f - 0.5f * (float) Math.cos(part * Math.PI) - (isArrival ? 1 : 0));
            }
            joints.values[track.joint * Joints.CHANNELS + track.channel] += value;
        }
    }
}
