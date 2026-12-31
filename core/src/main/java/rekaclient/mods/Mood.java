package rekaclient.mods;

import rekaclient.Reka;
import rekaclient.cosmetics.Colors;
import rekaclient.module.Module;
import rekaclient.module.Option;

/** A darker game under a purple sky, where the knives shine. Everything comes and goes little by little. */
public final class Mood extends Module {
    private static final double CHANGE = 0.8; // Seconds

    private final Option.Slider darkness, strength;
    private final Option.Toggle hasSky, hasStars, hasGlow, isSolid, pulses;
    private final Option.Color sky, glow;
    private double changed = -CHANGE;
    private float before; // How much of it there was at that time

    Mood() {
        super("Purple Night", "A darker game, a dark purple sky, and knives that glow.", "star");
        title("World");
        darkness = slider("Darkness", "How much darker the world is.", 45, 0, 90);
        hasSky = toggle("Purple Sky", "Also changes the clouds and what is far away.", true);
        sky = color("Sky Color", "", 0x1c0a3c, 1);
        hasStars = toggle("Stars", "Even during the day.", true);
        when(here() - 2, () -> hasSky.isOn);
        title("Knives");
        hasGlow = toggle("Glowing Knives", "The knives of the cosmetics light up the dark.", true);
        glow = color("Glow Color", "", 0xffffff, 1);
        isSolid = toggle("Only the Glow Color", "The whole knife has this color, instead of the ones of its skin.", true);
        strength = slider("Glow Strength", "", 100, 10, 200);
        pulses = toggle("Pulse", "The light comes and goes slowly.", false);
        when(here() - 4, () -> hasGlow.isOn);
    }

    @Override public String words() { return "dark mode night glow sword knife sky violet nuit ciel lueur"; }

    @Override protected void start() { change(0); }
    @Override protected void stop() { change(1); }

    private void change(float target) {
        before = shareFrom(target);
        changed = Reka.time();
    }

    /** From 0, as usual, to 1. */
    private float share() { return shareFrom(isOn() ? 1 : 0); }

    private float shareFrom(float target) {
        float t = (float) Math.max(0, Math.min(1, (Reka.time() - changed) / CHANGE));
        return before + (target - before) * t * t * (3 - 2 * t);
    }

    public boolean isDark() { return share() > 0; }

    /** What stays of a light of the world, from 0 to 1. The dark places lose less: the player must still see something at night. */
    public float light(float usual) { return 1 - share() * darkness.value / 100 * (0.3f + 0.7f * Math.max(0, Math.min(1, usual))); }

    /** The light of the sky and of the torches, a little purple. */
    public int light(int usual) {
        float share = share(), light = light(Math.max(Colors.red(usual), Math.max(Colors.green(usual), Colors.blue(usual))) / 255f);
        return Colors.of(Colors.alpha(usual), Math.round(Colors.red(usual) * light * (1 - 0.14f * share)), Math.round(Colors.green(usual) * light * (1 - 0.24f * share)), Math.round(Colors.blue(usual) * light));
    }

    /** 0 when the sky stays as it is. */
    public float skyShare() { return hasSky.isOn ? share() * sky.opacity() : 0; }

    public int sky() { return sky.rgb() | 0xff000000; }
    /** Where the sky meets the ground, there is a little more light. */
    public int horizon() { return Colors.mix(sky(), 0xff7a3cd0, 0.3f); }
    public int clouds() { return Colors.mix(sky(), 0xffa078e0, 0.35f); }
    public int sunset() { return 0xffa03cff; }

    public float stars(float usual) { return hasSky.isOn && hasStars.isOn ? Math.max(usual, 0.75f * share()) : usual; }

    // ---------- The knives

    public int glowColor() { return glow.get() | 0xff000000; }

    /** How much the knives shine, 0 when they do not. */
    public float glow() {
        if (!hasGlow.isOn) return 0;
        float wave = pulses.isOn ? 0.86f + 0.14f * (float) Math.sin(Reka.time() * 2.4) : 1;
        return share() * glow.opacity() * strength.value / 100 * wave;
    }

    /** How much the glow covers the knife itself. A little of what is under stays, to see its shape. */
    public float solid() { return isSolid.isOn ? share() * glow.opacity() * 0.88f : 0; }
}
