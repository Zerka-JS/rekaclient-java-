package rekaclient.cosmetics;

/** How things move: from 0 to 1. */
public final class Motion {
    private Motion() {}

    public static float clamp(float t) { return Math.max(0, Math.min(1, t)); }
    public static float mix(float a, float b, float t) { return a + (b - a) * t; }

    /** Slow, fast, then slow. */
    public static float ease(float t) {
        t = clamp(t);
        return t * t * (3 - 2 * t);
    }

    /** Fast at first, then slower and slower. */
    public static float out(float t) {
        float left = 1 - clamp(t);
        return 1 - left * left * left;
    }

    /** Goes a little too far, then comes back. The time is in seconds. */
    public static float spring(float time) { return time <= 0 ? 0 : 1 - (float) (Math.exp(-7 * time) * Math.cos(11 * time)); }

    /** Goes up, then down. */
    public static float arch(float t) { return (float) Math.sin(clamp(t) * Math.PI); }

    /** Light across something: the most in the middle (0), none at the edges (-1 and 1). */
    public static float soft(float across) {
        float left = Math.max(0, 1 - across * across);
        return left * left;
    }
}
