package rekaclient.cosmetics;

/**
 * The light that the blade leaves behind it while it strikes. It keeps where the blade was at fixed moments, and not at each picture:
 * it is as smooth with 30 pictures per second as with 500, and costs the same.
 */
final class Trail {
    private static final double STEP = 1 / 240.0;
    private static final float LIFE = 0.13f, LIGHTS = 0.4f; // Seconds: how long the light stays, and how long the blade makes some
    private static final int MOST = 34, NUMBERS = 6;
    private static final int PALE = 0xffdbbdff;
    /** Across the light: from near the hand to the tip. */
    private static final float[] ACROSS = {-0.95f, -0.6f, -0.25f, 0.12f};

    /** The pose at some moment: writes the tip of the blade, then its base. */
    interface Blade {
        void at(double time, float[] ends);
    }

    private final float[] places = new float[MOST * NUMBERS], strengths = new float[MOST], ends = new float[NUMBERS];
    private final double[] times = new double[MOST];
    private int first, count;
    private double next, began = -1;

    void clear() {
        count = 0;
        began = -1;
    }

    /** The blade starts to strike. */
    void begin(double time) {
        if (began < 0) next = time + STEP;
        began = time;
    }

    private float strength(double time) { return Math.min(1, 1.35f * Motion.arch((float) (time - began) / LIGHTS)); }

    void update(double time, Blade blade) {
        if (began < 0) return;
        if (time - began > LIGHTS) {
            if (time - began > LIGHTS + LIFE) clear();
            return;
        }
        next = Math.max(next, time - LIFE);
        for (; next <= time; next += STEP) {
            if (next < began) continue; // The movement of that time is forgotten
            if (count == MOST) first = (first + 1) % MOST;
            else count++;
            int at = (first + count - 1) % MOST;
            blade.at(next, ends);
            System.arraycopy(ends, 0, places, at * NUMBERS, NUMBERS);
            strengths[at] = strength(next);
            times[at] = next;
        }
        blade.at(time, ends);
    }

    boolean isShown(double time) { return began >= 0 && count > 1 && time - times[(first + count - 1) % MOST] < LIFE; }

    /** From the blade, as it is now, to what is about to go away. */
    void draw(double time, Matrix lens, int color, Painter.Paint.Corners out) {
        boolean isLit = time - began <= LIGHTS;
        float[] now = isLit ? ends : null;
        int nowAt = 0;
        float light = isLit ? 0.95f * strength(time) : 0;
        for (int i = count - 1; i >= 0; i--) {
            int at = (first + i) % MOST;
            float left = 1 - (float) (time - times[at]) / LIFE;
            float nextLight = left <= 0 ? 0 : 0.95f * strengths[at] * (float) Math.pow(left, 1.6);
            if (now != null) band(lens, now, nowAt, light, places, at * NUMBERS, nextLight, color, out);
            if (left <= 0) return;
            now = places;
            nowAt = at * NUMBERS;
            light = nextLight;
        }
    }

    private static void band(Matrix lens, float[] a, int aAt, float aLight, float[] b, int bAt, float bLight, int color, Painter.Paint.Corners out) {
        for (int i = 0; i + 1 < ACROSS.length; i++) {
            corner(lens, a, aAt, i, aLight, color, out);
            corner(lens, a, aAt, i + 1, aLight, color, out);
            corner(lens, b, bAt, i + 1, bLight, color, out);
            corner(lens, b, bAt, i, bLight, color, out);
        }
    }

    private static void corner(Matrix lens, float[] ends, int at, int i, float light, int color, Painter.Paint.Corners out) {
        float t = (ACROSS[i] - ACROSS[0]) / (ACROSS[ACROSS.length - 1] - ACROSS[0]), up = 0.15f + 0.85f * t;
        float x = Motion.mix(ends[at + 3], ends[at], up), y = Motion.mix(ends[at + 4], ends[at + 1], up), z = Motion.mix(ends[at + 5], ends[at + 2], up);
        out.add(lens.x(x, y, z), lens.y(x, y, z), lens.z(x, y, z), 0, 0, Colors.fade(Colors.mix(color, PALE, t * t), light * Motion.soft(ACROSS[i])));
    }
}
