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
        add("lightning", 0x1a1a2e, 0x0d0d18, 0xd8e0ff, s -> {
            float n = Math.abs(smoothNoise(s.x * 0.24f, s.y * 0.6f, 101) - 0.5f);
            return n < 0.025f ? hex(0xffffff) : n < 0.07f ? hex(0x7fb8ff) : gradient(s.along, hex(0x16163a), hex(0x3a2a7a));
        }, true, true);
        add("aurora", 0x12202e, 0x0a121a, 0xbfe8e0,
                s -> gradient(smoothNoise(s.x * 0.14f, s.y * 0.1f, 103) * 0.7f + s.across * 0.35f, hex(0x0a1430), hex(0x1f8f7a), hex(0x5affb0), hex(0x7a4bff), hex(0x0a1430)), false, true);
        add("honey", 0x4a2c0c, 0x2c1a06, 0xffd36a, s -> {
            int row = (int) ((s.y + 60) / 1.8f);
            float x = (s.x + 60 + (row % 2 != 0 ? 1.1f : 0)) % 2.2f, y = (s.y + 60) % 1.8f;
            return x < 0.35f || y < 0.32f ? hex(0xb86a0c) : gradient(s.across, hex(0xffe08a), hex(0xffb41f), hex(0xe88a0c));
        });
        add("watermelon", 0x1f6a34, 0x0f3a1c, 0xd8f0c0, s -> {
            if (s.across > 0.86f) return hex(0x2a8f45);
            if (s.across > 0.76f) return hex(0xe8f8d0);
            return s.cell(1.3f, 105) > 0.9f ? hex(0x2a1214) : mix(hex(0xff5a6a), hex(0xe8283f), s.across);
        });
        add("obsidian", 0x1a1424, 0x0d0a14, 0x4a3a6a, s -> {
            float n = smoothNoise(s.x * 0.55f, s.y * 0.6f, 107);
            return n > 0.78f ? hex(0x9a5cff) : n > 0.66f ? hex(0x3a2460) : mix(hex(0x0e0a18), hex(0x1f1630), n);
        }, true, false);
        add("matrix", 0x07140b, 0x030a05, 0x2bff6a, s -> {
            float glyph = s.cell(0.6f, 109), column = Colors.noise((int) (s.x / 1.2f) + 60, 0, 110);
            return glyph > 0.45f + 0.4f * column ? mix(hex(0x0a7a30), hex(0xb8ffc8), glyph) : hex(0x041008);
        }, true, true);
        add("frost_fire", 0x1c1c24, 0x101016, 0xd8dce8,
                s -> gradient(s.along + 0.25f * (smoothNoise(s.x * 0.3f, s.y * 0.4f, 111) - 0.5f), hex(0xfff08a), hex(0xff7a1a), hex(0xc42a1a), hex(0x3a2a8f), hex(0x3f9bff), hex(0xd8f6ff)), false, true);
        add("starry", 0x101a3a, 0x0a1026, 0xffe88a, s -> {
            float star = s.cell(0.8f, 113);
            return star > 0.95f ? hex(0xfff3a0) : star > 0.92f ? hex(0xffffff) : gradient(s.along, hex(0x0c1440), hex(0x1f3a9a), hex(0x3a6ad8));
        }, true, true);
        add("rust", 0x3a2a20, 0x221812, 0x8a6a50, s -> {
            float n = smoothNoise(s.x * 0.4f, s.y * 0.45f, 115);
            return n > 0.62f ? hex(0x9a4a1f) : n > 0.48f ? hex(0x6a3218) : mix(hex(0x7a7e88), hex(0xa8acb6), s.across);
        });
        add("bubblegum", 0xff9ad0, 0xd85fa0, 0xffffff, s -> smoothNoise(s.x * 0.3f, s.y * 0.35f, 117) > 0.55f ? hex(0x8fe0ff) : mix(hex(0xff8ac8), hex(0xffc8e8), s.across), true, false);
        add("tropical", 0x0f3a34, 0x08231f, 0xffd23c, s -> {
            float leaf = sin(s.x * 0.9f + 3 * smoothNoise(s.x * 0.2f, s.y * 0.3f, 119)) * (float) Math.cos(s.y * 1.1f);
            return hex(leaf > 0.55f ? 0xff5a8a : leaf > 0.3f ? 0xffb03c : leaf > -0.2f ? 0x1f9a5a : 0x0f5a44);
        }, true, false);
        add("checkers", 0x1c1b22, 0x101014, 0xe8e8ee, s -> hex(((int) ((s.x + 60) / 1.6f) + (int) ((s.y + 60) / 1.6f)) % 2 != 0 ? 0xf2f2f6 : 0x18171d), true, false);
        add("cherry", 0x5a2a3a, 0x361822, 0xffd0dc, s -> s.cell(1.1f, 141) > 0.88f ? hex(0xffffff) : gradient(s.along, hex(0xff9ab8), hex(0xf06a92), hex(0xc43a68)), true, false);
        add("snakeskin", 0x2a3a1a, 0x18220f, 0xc8d890, s -> {
            float a = sin((s.x + s.y) * 1.9f), b = sin((s.x - s.y) * 1.9f);
            return hex(a * b > 0.55f ? 0x24340f : a * b < -0.55f ? 0xd8e08a : 0x7a9a3a);
        }, true, false);
        add("vaporwave", 0x2a1a4a, 0x180f2c, 0xffa0e0, s -> {
            if ((s.y + 60) % 2.4f < 0.3f || (s.x + 60) % 4 < 0.3f) return hex(0x5affff);
            return gradient(s.along, hex(0xff6ad5), hex(0xc774e8), hex(0x8795e8), hex(0x94d0ff));
        }, false, true);
        add("white_marble", 0xe8e6ea, 0xb8b4be, 0xffd75a, s -> {
            float vein = Math.abs(smoothNoise(s.x * 0.22f, s.y * 0.4f, 143) - 0.5f);
            return hex(vein < 0.02f ? 0xd8a63a : vein < 0.06f ? 0xb8b4be : 0xf8f6fa);
        }, true, false);
        add("deep_space", 0x0c0c14, 0x06060a, 0x7a7a9a, s -> {
            if (s.cell(0.35f, 145) > 0.975f) return hex(0xffffff);
            float n = smoothNoise(s.x * 0.15f, s.y * 0.25f, 146);
            return hex(n > 0.62f ? 0x3a2a7a : n > 0.5f ? 0x1c1840 : 0x08080f);
        }, true, false);
        add("coral", 0x1a4a5a, 0x0f2e38, 0xffe0d0, s -> {
            float n = Math.abs(smoothNoise(s.x * 0.5f, s.y * 0.5f, 147) - 0.5f);
            return n < 0.06f ? hex(0xff7a6a) : n < 0.1f ? hex(0xffb8a0) : gradient(s.along, hex(0x3fd0d8), hex(0x1f7ab8));
        });
    }
}
