package rekaclient.module;

import java.util.Locale;
import java.util.function.BooleanSupplier;
import rekaclient.cosmetics.Colors;
import rekaclient.game.Key;

/** Something that the player can change in a mod. */
public abstract class Option {
    public final String name, description;
    BooleanSupplier condition;

    Option(String name, String description) {
        this.name = name;
        this.description = description;
    }

    /** Only shown when it has an effect. */
    public Option when(BooleanSupplier condition) {
        this.condition = condition;
        return this;
    }

    public boolean isShown() { return condition == null || condition.getAsBoolean(); }

    /** For the settings file. Null when there is nothing to keep. */
    public abstract String write();
    abstract void read(String text);
    public abstract void reset();

    /** The name of a group of options. */
    public static final class Title extends Option {
        Title(String name) { super(name, ""); }
        @Override public String write() { return null; }
        @Override void read(String text) {}
        @Override public void reset() {}
    }

    public static final class Toggle extends Option {
        private final boolean usual;
        public boolean isOn;

        Toggle(String name, String description, boolean usual) {
            super(name, description);
            this.usual = isOn = usual;
        }

        @Override public String write() { return isOn ? "1" : "0"; }
        @Override void read(String text) { isOn = text.equals("1"); }
        @Override public void reset() { isOn = usual; }
    }

    public static final class Slider extends Option {
        private final float usual;
        public final float least, most;
        public final boolean isWhole;
        public float value;

        Slider(String name, String description, float usual, float least, float most, boolean isWhole) {
            super(name, description);
            this.usual = value = usual;
            this.least = least;
            this.most = most;
            this.isWhole = isWhole;
        }

        public int whole() { return Math.round(value); }

        public void set(float value) {
            if (Float.isNaN(value)) return;
            float kept = Math.max(least, Math.min(most, value));
            this.value = isWhole ? Math.round(kept) : kept;
        }

        public String text() { return isWhole ? String.valueOf(whole()) : String.format(Locale.ROOT, most - least <= 0.1f ? "%.3f" : most >= 100 ? "%.1f" : "%.2f", value); }

        @Override public String write() { return isWhole ? String.valueOf(whole()) : String.valueOf(value); }

        @Override void read(String text) {
            try {
                set(Float.parseFloat(text));
            } catch (NumberFormatException e) {
                reset();
            }
        }

        @Override public void reset() { value = usual; }
    }

    public static final class Choice extends Option {
        private final int usual;
        public final String[] values;
        public int index;

        Choice(String name, String description, int usual, String... values) {
            super(name, description);
            this.usual = index = usual;
            this.values = values;
        }

        public boolean is(String value) { return values[index].equals(value); }
        public String value() { return values[index]; }
        @Override public String write() { return values[index]; }
        @Override void read(String text) { for (int i = 0; i < values.length; i++) if (values[i].equals(text)) index = i; }
        @Override public void reset() { index = usual; }
    }

    public static final class Color extends Option {
        /** How the colors that change behave: set in the settings of the menu. */
        public static float rainbowSpeed = 1, rainbowSaturation = 1, rainbowValue = 1;

        private final int usual;
        public int argb;
        public boolean isRainbow;

        Color(String name, String description, int rgb, float opacity) {
            super(name, description);
            usual = argb = Colors.fade(Colors.hex(rgb), opacity);
        }

        public int get() {
            if (!isRainbow) return argb;
            return Colors.hue(System.nanoTime() / 1e9f % 1000 * 0.2f * rainbowSpeed, rainbowSaturation, rainbowValue) & 0xffffff | argb & 0xff000000;
        }

        /** Without the opacity. */
        public int rgb() { return get() & 0xffffff; }
        public float opacity() { return Colors.alpha(argb) / 255f; }

        @Override public String write() { return String.format(Locale.ROOT, "%08x%s", argb, isRainbow ? " rainbow" : ""); }

        @Override void read(String text) {
            try {
                argb = (int) Long.parseLong(text.substring(0, 8), 16);
                isRainbow = text.endsWith("rainbow");
            } catch (RuntimeException e) {
                reset();
            }
        }

        @Override public void reset() {
            argb = usual;
            isRainbow = false;
        }
    }

    public static final class Text extends Option {
        private final String usual;
        public String value;

        Text(String name, String description, String usual) {
            super(name, description);
            this.usual = value = usual;
        }

        @Override public String write() { return value; }
        @Override void read(String text) { value = text; }
        @Override public void reset() { value = usual; }
    }

    public static final class Bind extends Option {
        private final Key usual;
        public Key key;

        Bind(String name, String description, Key usual) {
            super(name, description);
            this.usual = key = usual;
        }

        /** False when no key is chosen. */
        public boolean is(Key other) { return key != Key.NONE && key == other; }

        @Override public String write() { return key.name(); }
        @Override void read(String text) { key = Key.find(text); }
        @Override public void reset() { key = usual; }
    }

    public static final class Action extends Option {
        public final String label;
        public final Runnable action;

        Action(String name, String description, String label, Runnable action) {
            super(name, description);
            this.label = label;
            this.action = action;
        }

        @Override public String write() { return null; }
        @Override void read(String text) {}
        @Override public void reset() {}
    }
}
