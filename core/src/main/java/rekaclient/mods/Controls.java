package rekaclient.mods;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import rekaclient.Reka;
import rekaclient.game.Game;
import rekaclient.game.Game.Control;
import rekaclient.game.Key;
import rekaclient.module.HudModule;
import rekaclient.module.Module;
import rekaclient.module.Option;
import rekaclient.module.Settings;

/** The mods that work with the keys and the mouse. */
public final class Controls {
    private Controls() {}

    private static Game game() { return Reka.game; }

    /** Keeps a key of the game down: to run or to sneak. */
    public static final class Hold extends HudModule.Text {
        private final Control control;
        private final Option.Bind key;
        private final Option.Toggle always, hasStatus;
        private final String word;
        private boolean isActive, wasHeld;

        Hold(String name, String description, String icon, Control control, String word, float y) {
            super(name, description, icon, 0.01f, y);
            this.control = control;
            this.word = word;
            title("Keys");
            key = bind("Keybind", "Without one, the key of the game is used.", Key.NONE);
            always = toggle(control == Control.SPRINT ? "Always Sprint" : "Always Sneak", "It never stops.", control == Control.SPRINT);
            hasStatus = toggle("Show Status", "", true);
            textOptions("{value}", 0.8f);
        }

        @Override public void key(Key pressed, boolean isDown) {
            if (isDown && pressed == (key.key == Key.NONE ? game().keyOf(control) : key.key)) isActive = !isActive;
        }

        @Override protected void stop() {
            isActive = false;
            release();
        }

        private void release() {
            if (wasHeld) game().hold(control, game().isDown(control));
            wasHeld = false;
        }

        @Override public void tick() {
            if (game().hasScreen) return;
            if (isActive || always.isOn) {
                game().hold(control, true);
                wasHeld = true;
            } else {
                release();
            }
        }

        @Override protected String value(boolean isEditing) {
            if (!hasStatus.isOn && !isEditing) return null;
            boolean isDoing = control == Control.SPRINT ? game().isSprinting : game().isSneaking;
            if (isActive || always.isOn) return word + (always.isOn ? " (Always)" : " (Toggled)");
            return isDoing ? word + " (Vanilla)" : isEditing ? word : null;
        }
    }

    /** When two opposite keys are down, only the last one counts. */
    public static final class NullMovement extends Module {
        private final Option.Toggle isHorizontal, isVertical;

        NullMovement() {
            super("Null Movement", "Only registers the latest movement key. Some servers do not allow it: it is off on Hypixel.", "null");
            title("Main");
            isHorizontal = toggle("Horizontal Nulling", "Left & right keys", true);
            isVertical = toggle("Vertical Nulling", "Forward & back keys", false);
        }

        @Override public void key(Key key, boolean isDown) {
            if (game().server.toLowerCase(Locale.ROOT).contains("hypixel")) return;
            if (isHorizontal.isOn) keepLast(key, isDown, Control.LEFT, Control.RIGHT);
            if (isVertical.isOn) keepLast(key, isDown, Control.FORWARD, Control.BACK);
        }

        private void keepLast(Key key, boolean isDown, Control one, Control two) {
            Control changed = key == game().keyOf(one) ? one : key == game().keyOf(two) ? two : null;
            if (changed == null) return;
            Control opposite = changed == one ? two : one;
            game().hold(opposite, !isDown && game().isDown(opposite));
        }
    }

    /** The keys that are still down work again when a menu closes. */
    public static final class Handling extends Module {
        private boolean hadScreen;

        Handling() { super("Modern Handling", "Fixes the keybind issue where movement doesn't resume after exiting GUI screens while holding keys.", "keyboard"); }

        @Override public void frame(double time, float step) {
            if (hadScreen && !game().hasScreen)
                for (Control control : new Control[]{Control.FORWARD, Control.BACK, Control.LEFT, Control.RIGHT, Control.JUMP, Control.SNEAK, Control.SPRINT}) if (game().isDown(control)) game().hold(control, true);
            hadScreen = game().hasScreen;
        }
    }

    public static final class ClickLimit extends Module {
        private final Option.Slider left, right;
        private final long[] last = new long[2];

        ClickLimit() {
            super("CPS Limiter", "Limit how many clicks you can register per second.", "stop");
            title("Main");
            left = whole("Left Click", "Limit for your LMB.", 16, 1, 40);
            right = whole("Right Click", "Limit for your RMB.", 24, 1, 40);
        }

        /** False when this click comes too early. */
        public boolean allows(boolean isLeft) {
            if (!isOn()) return true;
            int index = isLeft ? 0 : 1;
            long now = System.nanoTime();
            if (now - last[index] < 1_000_000_000L / (isLeft ? left : right).whole()) return false;
            last[index] = now;
            return true;
        }
    }

    public static final class Wheel extends Module {
        Wheel() { super("Disable Mouse Wheel", "Prevents you from accidentally scrolling through your hotbar", "cursor"); }
    }

    public static final class Lock extends Module {
        private final Option.Toggle onlyTools, throwsTwice;
        private long last;

        Lock() {
            super("Inventory Lock", "Locks Items from being dropped", "inventorylock");
            title("Main");
            onlyTools = toggle("Tools Only", "Only lock tools from being dropped", true);
            throwsTwice = toggle("Double Click Throw", "Throw a locked item by double clicking your drop key", true);
        }

        /** False when the item stays in the hand. */
        public boolean allowsDrop() {
            if (!isOn() || onlyTools.isOn && !game().hand.isWorn()) return true;
            long now = System.nanoTime();
            boolean isSecond = throwsTwice.isOn && now - last < 400_000_000L;
            last = now;
            return isSecond;
        }
    }

    public static final class Twerk extends Module {
        private final Option.Slider interval, speed;
        private boolean isDown;
        private double next;

        Twerk() {
            super("Twerk", "yeah baby throw it back", "twerk");
            title("Main");
            interval = slider("Shift Interval", "Time in between consecutive twerks", 0.3f, 0.1f, 5);
            speed = slider("Shift Speed", "Time between going up and down", 0.2f, 0.1f, 5);
        }

        @Override protected void stop() { if (isDown) game().hold(Control.SNEAK, isDown = false); }

        @Override public void tick() {
            if (game().hasScreen || Reka.time() < next) return;
            isDown = !isDown;
            next = Reka.time() + (isDown ? speed : interval).value;
            game().hold(Control.SNEAK, isDown);
        }
    }

    /** Sends a text with a key. The player can add as many as they want. */
    public static final class Hotkeys extends Module {
        private final String usual;
        private final boolean isCommand;
        private final List<Option.Bind> keys = new ArrayList<>();
        private final List<Option.Text> texts = new ArrayList<>();

        Hotkeys(String name, String description, String usual, boolean isCommand) {
            super(name, description, "text-box");
            this.usual = usual;
            this.isCommand = isCommand;
            build(1);
        }

        private void build(int count) {
            List<String> before = new ArrayList<>();
            for (int i = 0; i < keys.size(); i++) {
                before.add(keys.get(i).key.name());
                before.add(texts.get(i).value);
            }
            options.clear();
            keys.clear();
            texts.clear();
            title("Main");
            action("Add another Keybind", "Multi-Keybind command support!", "Add", () -> build(keys.size() + 1));
            for (int i = 0; i < count; i++) {
                final int index = i;
                title("Hotkey " + (i + 1));
                keys.add(bind("Keybind", "", Key.NONE));
                texts.add(text("Text", isCommand ? "The command to send." : "The text to send.", usual));
                action("Delete Hotkey", "", "Delete", () -> remove(index));
                if (i * 2 < before.size()) {
                    keys.get(i).key = Key.find(before.get(i * 2));
                    texts.get(i).value = before.get(i * 2 + 1);
                }
            }
        }

        private void remove(int index) {
            keys.remove(index);
            texts.remove(index);
            build(keys.size());
        }

        @Override public void key(Key key, boolean isDown) {
            if (!isDown) return;
            for (int i = 0; i < keys.size(); i++) {
                String text = texts.get(i).value.trim();
                if (keys.get(i).is(key) && !text.isEmpty()) game().say(isCommand && !text.startsWith("/") ? "/" + text : text);
            }
        }

        @Override protected void write(Settings.Section section) {
            section.put("count", String.valueOf(keys.size()));
            super.write(section);
        }

        @Override protected void read(Settings.Section section) {
            try {
                build(Math.max(0, Math.min(50, Integer.parseInt(section.get("count", "1")))));
            } catch (NumberFormatException e) {
                build(1);
            }
            super.read(section);
        }

        @Override public void reset() { build(1); }
    }

    /** The hit is seen at once, and not after the answer of the server. */
    public static final class InstantHurt extends Module {
        private final Option.Toggle notTeam, onlyArmor;

        InstantHurt() {
            super("Insta Hurt Animation", "Hurt animation becomes ping independent, helps time hits.", "combo");
            title("Main");
            notTeam = toggle("Try to exclude team", "", true);
            onlyArmor = toggle("Only with armor", "", false);
        }

        @Override public void attack(Game.Hit hit) { if (hit.isAlive && !(notTeam.isOn && hit.isTeammate) && !(onlyArmor.isOn && !hit.hasArmor)) game().showHurt(hit.entity); }
    }

    /** The square around the chosen item slides from one place to the other. */
    public static final class Hotbar extends Module {
        private final Option.Slider speed;
        private float shown;

        Hotbar() {
            super("Animations", "Animate your selected slot square while you switch slots.", "animations");
            title("Main");
            speed = slider("Hotbar Selected Slot Speed", "", 7, 0.5f, 20);
        }

        @Override public void frame(double time, float step) { shown += (game().slot - shown) * (1 - (float) Math.exp(-step * 3 * speed.value)); }
        public float slot(int usual) { return isOn() && Math.abs(shown - usual) > 0.01f ? shown : usual; }
    }
}
