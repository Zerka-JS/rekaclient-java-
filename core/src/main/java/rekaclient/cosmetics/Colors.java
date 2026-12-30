package rekaclient.cosmetics;

/** Colors are written 0xAARRGGBB. */
public final class Colors {
    private Colors() {}

    public static int hex(int rgb) { return 0xff000000 | rgb; }
    public static int alpha(int color) { return color >>> 24; }
    public static int red(int color) { return color >> 16 & 255; }
    public static int green(int color) { return color >> 8 & 255; }
    public static int blue(int color) { return color & 255; }
    public static int of(int alpha, int red, int green, int blue) { return alpha << 24 | red << 16 | green << 8 | blue; }

    /** The same color, more transparent. */
    public static int fade(int color, float opacity) { return toByte(alpha(color) * opacity) << 24 | color & 0xffffff; }

    static int toByte(float value) { return (int) (Math.max(0, Math.min(255, value)) + 0.5f); }

    public static int mix(int from, int to, float amount) {
        float t = Math.max(0, Math.min(1, amount));
        return of(channel(alpha(from), alpha(to), t), channel(red(from), red(to), t), channel(green(from), green(to), t), channel(blue(from), blue(to), t));
    }

    private static int channel(int a, int b, float t) { return toByte(a + (b - a) * t); }

    public static int hue(float turns, float saturation, float value) {
        return of(255, hueChannel(5, turns, saturation, value), hueChannel(3, turns, saturation, value), hueChannel(1, turns, saturation, value));
    }

    private static int hueChannel(float offset, float turns, float saturation, float value) {
        float k = (offset + (turns - (float) Math.floor(turns)) * 6) % 6;
        return toByte(255 * value * (1 - saturation * Math.max(0, Math.min(1, Math.min(k, 4 - k)))));
    }

    /** The position goes from 0 to 1. */
    public static int gradient(float position, int... colors) {
        float place = Math.max(0, Math.min(1, position)) * (colors.length - 1);
        int index = Math.min((int) place, colors.length - 1);
        return mix(colors[index], colors[Math.min(index + 1, colors.length - 1)], place - index);
    }

    /** Always the same value for the same place, from 0 to 1. */
    public static float noise(int x, int y, int seed) {
        int h = x * 374761393 + y * 668265263 + seed * 2147483647;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xffff) / 65535f;
    }

    public static float smoothNoise(float x, float y, int seed) {
        int left = (int) Math.floor(x), top = (int) Math.floor(y);
        float u = ease(x - left), v = ease(y - top);
        return lerp(lerp(noise(left, top, seed), noise(left + 1, top, seed), u), lerp(noise(left, top + 1, seed), noise(left + 1, top + 1, seed), u), v);
    }

    private static float ease(float t) { return t * t * (3 - 2 * t); }
    private static float lerp(float a, float b, float t) { return a + (b - a) * t; }
}
