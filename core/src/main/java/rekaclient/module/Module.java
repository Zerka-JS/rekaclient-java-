package rekaclient.module;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import rekaclient.draw.Canvas;
import rekaclient.game.Game;
import rekaclient.game.Key;

/** A mod: something that the player can turn on, with its options. */
public abstract class Module {
    public final String name, description, icon;
    public final List<Option> options = new ArrayList<>();
    public boolean isFavorite;
    private boolean isOn;

    protected static final String[] PERSPECTIVES = {"1st Person", "3rd Person back", "3rd Person front"};

    protected Module(String name, String description, String icon) {
        this.name = name;
        this.description = description;
        this.icon = icon;
    }

    public final boolean isOn() { return isOn; }

    public final void turn(boolean isOn) {
        if (this.isOn == isOn) return;
        this.isOn = isOn;
        if (isOn) start();
        else stop();
    }

    // ---------- What a mod can do

    protected void start() {}
    protected void stop() {}

    /** Twenty times per second, in a world. */
    public void tick() {}

    /** Before each picture, in a world. The time is in seconds. */
    public void frame(double time, float step) {}

    /** On the screen of the game, under the menus. */
    public void draw(Canvas canvas, double time) {}

    /** A key or a button, while no menu is open. */
    public void key(Key key, boolean isDown) {}

    /** The player has just hit something. */
    public void attack(Game.Hit hit) {}

    /** It is on for the players who have never seen it. */
    public boolean isUsual() { return false; }

    /** Other names that find it in the search bar. */
    public String words() { return ""; }

    // ---------- Its options

    protected final <T extends Option> T add(T option) {
        options.add(option);
        return option;
    }

    protected final void title(String name) { add(new Option.Title(name)); }
    protected final Option.Toggle toggle(String name, String description, boolean usual) { return add(new Option.Toggle(name, description, usual)); }
    protected final Option.Slider slider(String name, String description, float usual, float least, float most) { return add(new Option.Slider(name, description, usual, least, most, false)); }
    protected final Option.Slider whole(String name, String description, int usual, int least, int most) { return add(new Option.Slider(name, description, usual, least, most, true)); }
    protected final Option.Choice choice(String name, String description, String usual, String... values) {
        return add(new Option.Choice(name, description, java.util.Arrays.asList(values).indexOf(usual), values));
    }
    protected final Option.Color color(String name, String description, int rgb, float opacity) { return add(new Option.Color(name, description, rgb, opacity)); }
    protected final Option.Text text(String name, String description, String usual) { return add(new Option.Text(name, description, usual)); }
    protected final Option.Bind bind(String name, String description, Key usual) { return add(new Option.Bind(name, description, usual)); }
    protected final void action(String name, String description, String label, Runnable action) { add(new Option.Action(name, description, label, action)); }

    /** The options that were added since this place are only shown in this case. */
    protected final void when(int since, BooleanSupplier condition) {
        for (Option option : options.subList(since, options.size())) {
            BooleanSupplier before = option.condition;
            option.condition = before == null ? condition : () -> condition.getAsBoolean() && before.getAsBoolean();
        }
    }

    protected final int here() { return options.size(); }

    // ---------- The settings file

    /** The name of each option in the file: the second option called "Color" becomes "Color 2". */
    private String fileName(Option option) {
        int same = 1;
        for (Option other : options) {
            if (other == option) break;
            if (other.name.equals(option.name) && other.getClass() == option.getClass()) same++;
        }
        return same == 1 ? option.name : option.name + ' ' + same;
    }

    /** The mods that keep a list add its lines here. */
    protected void write(Settings.Section section) {
        for (Option option : options) if (option.write() != null) section.put(fileName(option), option.write());
    }

    protected void read(Settings.Section section) {
        for (Option option : options) {
            String text = section.get(fileName(option));
            if (text != null) option.read(text);
            else option.reset();
        }
    }

    /** For the class that keeps the list. */
    public static final class Storage {
        private Storage() {}
        public static void write(Module module, Settings.Section section) { module.write(section); }
        public static void read(Module module, Settings.Section section) { module.read(section); }
    }

    public void reset() { for (Option option : options) option.reset(); }
}
