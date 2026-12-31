package rekaclient.cosmetics;

import java.util.ArrayList;
import java.util.List;

/** A movement of the knife. Its steps add up: they can overlap. */
final class Act {
    /** How a step goes from its start to its end. */
    private enum Curve {
        SMOOTH { @Override float at(float t) { return 0.5f - 0.5f * (float) Math.cos(t * Math.PI); } },
        STEADY { // The same speed all along, but for a short start and a short end
            @Override float at(float t) {
                final float edge = 0.16f, speed = 1 / (1 - edge);
                if (t < edge) return speed * t * t / (2 * edge);
                if (t > 1 - edge) return 1 - speed * (1 - t) * (1 - t) / (2 * edge);
                return speed * (t - edge / 2);
            }
        },
        THROWN { @Override float at(float t) { return (float) Math.pow(Math.max(0, 4 * t * (1 - t)), 1.3); } }; // Up, then back

        abstract float at(float t);
    }

    /** Goes further by the given amount between two moments. */
    private static final class Track {
        final Curve curve;
        final int joint, channel;
        final float[] steps; // Start, end, amount

        Track(Curve curve, int joint, int channel, float[] steps) {
            this.curve = curve;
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

    /** Slow at both ends. */
    Act track(int joint, int channel, float... steps) { return add(Curve.SMOOTH, joint, channel, steps); }

    /** Turns at the same speed all along, but for the start and the end. */
    Act spin(int joint, int channel, float... steps) { return add(Curve.STEADY, joint, channel, steps); }

    /** In the air: goes up by the given amount, then falls to where it was. Not for an arrival. */
    Act toss(int joint, int channel, float... steps) { return add(Curve.THROWN, joint, channel, steps); }

    private Act add(Curve curve, int joint, int channel, float[] steps) {
        tracks.add(new Track(curve, joint, channel, steps));
        return this;
    }

    void addTo(Joints joints, float time) {
        for (Track track : tracks) {
            float value = 0;
            for (int i = 0; i < track.steps.length; i += 3) {
                float part = Math.max(0, Math.min(1, (time - track.steps[i]) / (track.steps[i + 1] - track.steps[i])));
                value += track.steps[i + 2] * (track.curve.at(part) - (isArrival ? 1 : 0));
            }
            joints.values[track.joint * Joints.CHANNELS + track.channel] += value;
        }
    }
}
