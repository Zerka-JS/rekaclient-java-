package rekaclient.cosmetics;

import static rekaclient.cosmetics.Colors.gradient;
import static rekaclient.cosmetics.Colors.hex;
import static rekaclient.cosmetics.Colors.hue;
import static rekaclient.cosmetics.Colors.mix;
import static rekaclient.cosmetics.Colors.smoothNoise;

import java.util.HashMap;
import java.util.Map;

/** The colors of a knife skin. The formulas are the ones of Knives.cpp in the Bedrock version: the skins must look the same. */
final class Finish {
    /** A place on the knife. */
    static final class Spot {
        float x, y;     // On the grid of the knife
        float along;    // From the handle (0) to the tip (1)
        float across;   // From the back (0) to the edge (1)

        /** A random number for each square of the given size. */
        float cell(float size, int seed) { return Colors.noise(floor(x / size), floor(y / size), seed); }
    }

    interface Blade {
        int at(Spot spot);
    }

    final int handle, grip, metal;
    final Blade blade;
    final boolean paintsHandle; // The pattern covers the handle as well
    final boolean glows;

    private Finish(int handle, int grip, int metal, Blade blade, boolean paintsHandle, boolean glows) {
        this.handle = hex(handle);
        this.grip = hex(grip);
        this.metal = hex(metal);
        this.blade = blade;
        this.paintsHandle = paintsHandle;
        this.glows = glows;
    }

    private static final Map<String, Finish> ALL = new HashMap<>();

    /** Null when there is no skin. */
    static Finish of(Item item) { return item == null ? null : ALL.get(item.id); }

    private static void add(String id, int handle, int grip, int metal, Blade blade) { add(id, handle, grip, metal, blade, false, false); }
    private static void add(String id, int handle, int grip, int metal, Blade blade, boolean paintsHandle, boolean glows) {
        ALL.put(id, new Finish(handle, grip, metal, blade, paintsHandle, glows));
    }

    private static Blade gem(int dark, int middle, int bright) {
        return s -> gradient((smoothNoise(s.x * 0.16f, s.y * 0.24f, dark) + 0.35f * smoothNoise(s.x * 0.5f, s.y * 0.5f, 3)) / 1.35f, hex(dark), hex(middle), hex(bright), hex(middle));
    }

    private static int floor(float value) { return (int) Math.floor(value); }
    private static float sin(float value) { return (float) Math.sin(value); }

    static {
        add("fade", 0x2a2a30, 0x17171b, 0xc9ccd6, s -> gradient(s.along * 0.9f + s.across * 0.15f, hex(0xffc53d), hex(0xff7a3c), hex(0xe8439a), hex(0x8a4bff), hex(0x3a63ff)));
        add("ruby", 0x24161a, 0x140b0e, 0x8d929e, gem(0x4a0010, 0xc4082c, 0xff5470));
        add("sapphire", 0x151b2b, 0x0b0f1a, 0x8d929e, gem(0x030d4a, 0x0a42d8, 0x4fb4ff));
        add("emerald", 0x13241b, 0x0a150f, 0x8d929e, gem(0x003a1c, 0x06a553, 0x7dffb0));
        add("amethyst", 0x21172e, 0x130c1c, 0x9d95b5, gem(0x25064f, 0x7a2be0, 0xd79bff));
        add("black_pearl", 0x17171d, 0x0c0c10, 0x6a6f7c, gem(0x08060f, 0x2b1a4a, 0x7a5cb8));
        add("tiger", 0x2c2a26, 0x191714, 0xd8c9a0, s -> {
            float stripe = sin((s.x + s.y * 0.55f + 2.6f * smoothNoise(s.x * 0.2f, s.y * 0.35f, 0)) * 1.25f);
            return stripe > 0.62f ? hex(0x8a5406) : mix(hex(0xffc02e), hex(0xffe58a), s.across);
        });
        add("web", 0x3a0c10, 0x1c0507, 0x5b5f6a, s -> {
            float dx = s.x - 30, dy = s.y - 4;
            float angle = (float) Math.atan2(dy, dx) * 5;
            float ring = (float) Math.hypot(dx, dy) / 3.6f + 0.35f * Math.abs(sin(angle));
            boolean isThread = Math.abs(sin(angle)) < 0.24f || ring - floor(ring) < 0.26f;
            return isThread ? hex(0x120406) : mix(hex(0xb3131f), hex(0xe03038), s.across);
        }, true, false);
        add("marble", 0x23242a, 0x141519, 0xb9bdc8, s -> {
            float n = smoothNoise(s.x * 0.2f, s.y * 0.3f, 11);
            return hex(n < 0.36f ? 0x1f4bff : n < 0.44f ? 0x7d2be0 : n < 0.6f ? 0xf02b3c : n < 0.68f ? 0xff8a1f : 0xffd23c);
        });
        add("galaxy", 0x181230, 0x0d0a1d, 0x8f86c4, s -> {
            if (s.cell(0.22f, 5) > 0.988f) return hex(0xffffff);
            return gradient(smoothNoise(s.x * 0.17f, s.y * 0.22f, 21), hex(0x120a33), hex(0x3b1a8f), hex(0xb03bd0), hex(0x2aa9e0));
        }, true, false);
        add("damascus", 0x4a3423, 0x2c1e13, 0xa9adb6, s -> {
            float wave = sin(s.y * 1.7f + 5 * smoothNoise(s.x * 0.16f, s.y * 0.18f, 8));
            return mix(hex(0x565b66), hex(0xc6cad4), wave * 0.5f + 0.5f);
        });
        add("gold", 0x5c3d12, 0x38240a, 0xffd75a, s -> {
            boolean isEngraved = Math.abs(sin(s.x * 0.75f) * 2.2f - (s.across - 0.5f) * 5) < 0.6f;
            return isEngraved ? hex(0xa8710f) : gradient(s.across, hex(0xffe98a), hex(0xf4b625), hex(0xd98c12));
        });
        add("ice", 0x2c4a63, 0x1b3044, 0xd8f3ff, s -> {
            float n = smoothNoise(s.x * 0.45f, s.y * 0.45f, 31);
            return n > 0.72f ? hex(0xffffff) : gradient(s.along * 0.6f + n * 0.5f, hex(0x5fbdf0), hex(0xa9e4ff), hex(0xe8faff));
        });
        add("lava", 0x201512, 0x100a08, 0x3a2a25, s -> {
            float n = Math.abs(smoothNoise(s.x * 0.3f, s.y * 0.34f, 41) - 0.5f);
            return hex(n < 0.07f ? 0xffd34a : n < 0.13f ? 0xff7a1a : n < 0.18f ? 0xc4310b : 0x35211d);
        }, true, true);
        add("neon", 0x14141c, 0x0a0a10, 0x22222e, s -> {
            final float width = 0.35f;
            boolean isTrace = s.across > 0.9f || s.across < 0.07f || (s.x % 7 < width && s.y % 4 >= 1) || s.y % 6 < width;
            return isTrace ? mix(hex(0x1cf5ff), hex(0xff2bd6), s.along) : hex(0x101020);
        }, true, true);
        add("rainbow", 0x26262c, 0x141418, 0xe4e6ee, s -> hue(s.along * 0.95f + s.across * 0.1f, 0.78f, 1), true, false);
        add("camo", 0x3d4229, 0x24281a, 0x4c5036, s -> {
            float n = smoothNoise(s.x * 0.24f, s.y * 0.32f, 51);
            return hex(n < 0.32f ? 0x2b3020 : n < 0.52f ? 0x55603a : n < 0.7f ? 0x7f8152 : 0xa39a6c);
        }, true, false);
        add("blossom", 0x6b2c46, 0x431a2c, 0xffe3ee, s -> smoothNoise(s.x * 0.9f, s.y * 0.9f, 61) > 0.74f ? hex(0xff6ea6) : mix(hex(0xfff2f7), hex(0xffc4da), s.along));
        add("carbon", 0x1b1c20, 0x101114, 0x7b1fe0, s -> {
            int x = floor(s.x * 3), y = floor(s.y * 3); // The threads go over and under each other
            return hex(((x / 2 + y / 2) % 2 == 0) == ((x + y) % 2 == 0) ? 0x2c2e35 : 0x1a1b20);
        }, true, false);
        add("sunset", 0x2c1a2e, 0x180d1a, 0xffd9a0, s -> gradient(1 - s.across * 0.75f - s.along * 0.25f, hex(0xffe88a), hex(0xff9a4a), hex(0xe8446e), hex(0x6a2a9f), hex(0x1d1450)));
        add("ocean", 0x0d2a3f, 0x071824, 0xbfe4f0, s -> {
            float wave = sin(s.x * 0.55f + 2.4f * sin(s.y * 0.7f) + 3 * smoothNoise(s.x * 0.2f, s.y * 0.2f, 71));
            return wave > 0.86f ? hex(0xf0fdff) : gradient(0.5f + 0.5f * wave, hex(0x0a2f7a), hex(0x0f7fc8), hex(0x3fd8e0));
        });
        add("toxic", 0x1a2416, 0x0e150b, 0x9aff4a, s -> {
            float n = smoothNoise(s.x * 0.36f, s.y * 0.36f, 73);
            return hex(n > 0.7f ? 0xf0ff9a : n > 0.48f ? 0x8dff2a : n > 0.42f ? 0x2f8a10 : 0x17261a);
        }, true, true);
        add("plasma", 0x1a1030, 0x0e081c, 0xff8af0, s -> {
            float n = Math.abs(smoothNoise(s.x * 0.34f + 4, s.y * 0.4f, 75) - 0.5f);
            return hex(n < 0.03f ? 0xffffff : n < 0.08f ? 0xff7af0 : n < 0.16f ? 0xa02aff : 0x240a5a);
        }, true, true);
        add("chrome", 0x3a3d46, 0x1d1f25, 0xf4f7ff,
                s -> gradient(s.across * 0.8f + 0.2f * smoothNoise(s.x * 0.12f, 1, 77), hex(0xffffff), hex(0x9aa6ba), hex(0xe8eef8), hex(0x5a6478), hex(0xc4cede), hex(0xffffff)));
        add("patina", 0x4a3020, 0x2c1c12, 0xd08a5a, s -> {
            float n = smoothNoise(s.x * 0.3f, s.y * 0.3f, 79);
            return n > 0.62f ? hex(0x5fc4a4) : n > 0.5f ? hex(0x3f9a86) : gradient(s.across, hex(0xe08a52), hex(0xa85a30));
        });
        add("candy", 0xf4f0f2, 0xc8202f, 0xffffff, s -> hex((s.x + s.y * 0.8f + 40) % 5 < 2.5f ? 0xe8283c : 0xfff6f8), true, false);
        add("leopard", 0x3a2a18, 0x21170c, 0xd8b070, s -> {
            float n = smoothNoise(s.x * 0.7f, s.y * 0.8f, 81);
            return n > 0.76f ? hex(0x9a6424) : n > 0.6f ? hex(0x24160a) : mix(hex(0xe8b04a), hex(0xf6dca0), s.across);
        }, true, false);
        add("zebra", 0x24222a, 0x131217, 0xd8d8e0, s -> hex(sin((s.x * 0.8f + 4 * smoothNoise(s.x * 0.18f, s.y * 0.3f, 83)) * 1.5f + s.y * 0.35f) > 0.1f ? 0xf6f4f2 : 0x17151b), true, false);
        add("hologram", 0x2a2c38, 0x16171f, 0xe8f4ff, s -> hue(s.along * 1.6f + s.across * 0.7f + 0.25f * smoothNoise(s.x * 0.2f, s.y * 0.2f, 85), 0.32f, 1));
        add("circuit", 0x0d2417, 0x07150d, 0xffd23c, s -> {
            float cell = s.cell(3, 87), px = (s.x + 60) % 3, py = (s.y + 60) % 3;
            if (px < 0.55f && py < 0.55f) return hex(0xffe88a);
            return hex((cell < 0.5f && px < 0.4f) || (cell > 0.35f && py < 0.4f) ? 0x3dff8a : 0x0a3a22);
        }, true, true);
        add("autumn", 0x4a2a16, 0x2c180c, 0xe0b060, s -> {
            if (Math.abs(smoothNoise(s.x * 0.5f, s.y * 0.5f, 89) - 0.5f) < 0.03f) return hex(0x7a2a10);
            return gradient(smoothNoise(s.x * 0.22f, s.y * 0.26f, 90) * 1.2f - 0.1f, hex(0xb8281a), hex(0xe8641a), hex(0xffb52e), hex(0xd8c04a));
        });
    }
}
