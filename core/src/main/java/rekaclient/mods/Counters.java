package rekaclient.mods;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;
import rekaclient.Reka;
import rekaclient.game.Game;
import rekaclient.game.Key;
import rekaclient.module.HudModule;
import rekaclient.module.Option;

/** The mods that show a number or a few words. */
public final class Counters {
    private Counters() {}

    static Game game() { return Reka.game; }

    static String decimals(double value, int count) { return String.format(Locale.ROOT, "%." + count + "f", value); }

    /** How many clicks in the last second. */
    public static final class Clicks {
        private final Deque<Long> times = new ArrayDeque<>();

        public void add() { times.add(System.nanoTime()); }

        public int perSecond() {
            long now = System.nanoTime();
            while (!times.isEmpty() && now - times.peek() > 1_000_000_000L) times.poll();
            return times.size();
        }
    }

    public static final Clicks LEFT = new Clicks(), RIGHT = new Clicks();

    /** A text that only depends on the game. */
    public interface Value {
        String get(boolean isEditing);
    }

    public static final class Simple extends HudModule.Text {
        private final Value value;

        Simple(String name, String description, String icon, float x, float y, String format, float textScale, Value value) {
            super(name, description, icon, x, y);
            this.value = value;
            textOptions(format, textScale);
        }

        @Override protected String value(boolean isEditing) { return value.get(isEditing); }
    }

    public static final class Fps extends HudModule.Text {
        private final Option.Toggle spoofs;
        private final Option.Slider times;

        Fps() {
            super("FPS", "Shows how much Frames Per Second (FPS) your device is rendering.", "fps", 0.01f, 0.02f);
            title("Spoof");
            spoofs = toggle("Spoof FPS", "", false);
            times = slider("Spoofer", "Adjusts the displayed FPS.", 1, 0.1f, 10);
            times.when(() -> spoofs.isOn);
            textOptions("FPS: {value}", 1);
        }

        @Override protected String value(boolean isEditing) { return String.valueOf(Math.round(game().fps * (spoofs.isOn ? times.value : 1))); }
    }

    public static final class Cps extends HudModule.Text {
        Cps() {
            super("CPS", "Counts your Clicks per second.", "cursor", 0.01f, 0.1f);
            textOptions("CPS: {lmb} | {rmb}", 1);
        }

        @Override protected String value(boolean isEditing) { return ""; }
        @Override protected String fullText(boolean isEditing) {
            return format.value.replace("{lmb}", String.valueOf(LEFT.perSecond())).replace("{rmb}", String.valueOf(RIGHT.perSecond())).replace("{value}", String.valueOf(LEFT.perSecond()));
        }
    }

    public static final class Reach extends HudModule.Text {
        private double last;
        private long when;

        Reach() {
            super("Reach Counter", "Displays your last hit range in blocks.", "reach", 0.01f, 0.18f);
            textOptions("Reach: {value}", 0.7f);
        }

        @Override public void attack(Game.Hit hit) {
            last = hit.distance;
            when = System.nanoTime();
        }

        @Override protected String value(boolean isEditing) { return System.nanoTime() - when > 15_000_000_000L ? "0.00" : decimals(last, 2); }
    }

    /** Hits in a row without being hit. */
    public static final class Combo extends HudModule.Text {
        private final Option.Toggle hasNegatives;
        private int combo, hurtTime, target = -1;
        private long when;

        Combo() {
            super("Combo", "Keeps track of consecutive hits.", "combo", 0.01f, 0.26f);
            title("Counter");
            hasNegatives = toggle("Count to Negatives", "Allows the count to keep going down", false);
            textOptions("Combo: {value}", 1);
        }

        @Override public void attack(Game.Hit hit) {
            if (!hit.isAlive) return;
            target = hit.entity;
            when = System.nanoTime();
        }

        /** Something near is hurt. */
        public void hurt(int entity) {
            if (entity != target || System.nanoTime() - when > 1_000_000_000L) return;
            combo = Math.max(combo, 0) + 1;
            target = -1;
        }

        @Override public void tick() {
            if (game().hurtTime > hurtTime) combo = hasNegatives.isOn ? Math.min(combo, 0) - 1 : 0;
            hurtTime = game().hurtTime;
            if (System.nanoTime() - when > 15_000_000_000L) combo = 0;
        }

        @Override protected String value(boolean isEditing) { return String.valueOf(combo); }
    }

    public static final class HitPing extends HudModule.Text {
        private int target = -1;
        private long when, last;

        HitPing() {
            super("Hit Ping", "Measures your hit delay!", "ping", 0.01f, 0.34f);
            textOptions("{value} ms", 0.8f);
        }

        @Override public void attack(Game.Hit hit) {
            if (!hit.isAlive || hit.entity == target && System.nanoTime() - when < 500_000_000L) return;
            target = hit.entity;
            when = System.nanoTime();
        }

        public void hurt(int entity) {
            if (entity != target) return;
            last = (System.nanoTime() - when) / 1_000_000;
            target = -1;
        }

        @Override protected String value(boolean isEditing) { return String.valueOf(last); }
    }

    public static final class OpponentReach extends HudModule.Text {
        private int hurtTime;
        private double last;

        OpponentReach() {
            super("Opponent Reach", "Shows your opponent's last hit range!", "reach", 0.01f, 0.42f);
            textOptions("Opponent: {value}", 0.8f);
        }

        @Override public void tick() {
            Game game = game();
            if (game.hurtTime > hurtTime) {
                double nearest = 7;
                for (Game.Entity entity : game.entities) {
                    if (entity.isSelf || !entity.isPlayer) continue;
                    double dx = clamp(entity.x, game.x - 0.3, game.x + 0.3) - entity.x, dz = clamp(entity.z, game.z - 0.3, game.z + 0.3) - entity.z;
                    double eyes = entity.y + entity.eyes, dy = clamp(eyes, game.y, game.y + 1.8) - eyes;
                    nearest = Math.min(nearest, Math.sqrt(dx * dx + dy * dy + dz * dz));
                }
                if (nearest < 7) last = nearest;
            }
            hurtTime = game.hurtTime;
        }

        private static double clamp(double value, double least, double most) { return Math.max(least, Math.min(most, value)); }

        @Override protected String value(boolean isEditing) { return decimals(last, 2); }
    }

    public static final class Ping extends HudModule.Text {
        private final Option.Toggle spoofs;
        private final Option.Slider times;

        Ping() {
            super("Ping Counter", "Displays your current latency to the server.", "ping", 0.01f, 0.5f);
            title("Spoof");
            spoofs = toggle("Spoof Ping", "", false);
            times = slider("Spoofer", "Adjusts the displayed ping.", 1, 0.1f, 10);
            times.when(() -> spoofs.isOn);
            textOptions("{value}ms", 0.8f);
        }

        @Override protected String value(boolean isEditing) { return String.valueOf(Math.round(game().ping * (spoofs.isOn ? times.value : 1))); }
    }

    public static final class Address extends HudModule.Text {
        private final Option.Toggle hasPort;

        Address() {
            super("IP Display", "Displays the current server IP you're playing on.", "server-ip", 0.5f, 0.02f);
            title("Address");
            hasPort = toggle("Show Port", "", false);
            textOptions("{value}", 0.8f);
        }

        @Override protected String value(boolean isEditing) {
            String server = game().server;
            if (server.isEmpty()) return "singleplayer";
            int port = server.lastIndexOf(':');
            return port > 0 && !hasPort.isOn ? server.substring(0, port) : server;
        }
    }

    public static final class Arrows extends HudModule.Text {
        private final Option.Toggle onlyWithBow;

        Arrows() {
            super("Arrow Counter", "Counts how many arrows you have in your inventory.", "arrow", 0.62f, 0.98f);
            title("Counter");
            onlyWithBow = toggle("Only render when holding bow or crossbow", "", false);
            textOptions("{value} Arrows", 0.7f);
        }

        @Override protected String value(boolean isEditing) {
            Game game = game();
            if (onlyWithBow.isOn && !isEditing && !game.hand.id.endsWith("bow") && !game.otherHand.id.endsWith("bow")) return null;
            int count = 0;
            for (String id : new String[]{"arrow", "spectral_arrow", "tipped_arrow"}) count += game.items.getOrDefault(id, 0);
            return String.valueOf(count);
        }
    }

    public static final class Totems extends HudModule.Text {
        private final Option.Toggle onlyWithTotem;

        Totems() {
            super("Totem Counter", "Counts how many totems you have in your inventory.", "totem", 0.7f, 0.98f);
            title("Counter");
            onlyWithTotem = toggle("Only render when holding totem.", "", false);
            textOptions("{value} Totems", 0.7f);
        }

        @Override protected String value(boolean isEditing) {
            Game game = game();
            if (onlyWithTotem.isOn && !isEditing && !game.hand.id.startsWith("totem") && !game.otherHand.id.startsWith("totem")) return null;
            return String.valueOf(game.items.getOrDefault("totem_of_undying", 0));
        }
    }

    public static final class Clock extends HudModule.Text {
        private final Option.Toggle is24, isGameTime, hasDate, hasLongYear, isTimeFirst, isMonthFirst;

        Clock() {
            super("Clock", "Displays your current local or ingame time.", "time", 0.99f, 0.02f);
            title("Time");
            is24 = toggle("24 Hour Format", "", true);
            isGameTime = toggle("In Game Time Mode", "", false);
            hasDate = toggle("Show Date", "", false);
            hasDate.when(() -> !isGameTime.isOn);
            hasLongYear = toggle("4 Letter Year", "2026 instead of 26", false);
            isTimeFirst = toggle("Show Time Before Date", "", false);
            isMonthFirst = toggle("mm/dd/yyyy mode", "", false);
            when(here() - 3, () -> !isGameTime.isOn && hasDate.isOn);
            textOptions("{value}", 0.8f);
        }

        private String hour(int hour, int minute) {
            if (is24.isOn) return String.format(Locale.ROOT, "%02d:%02d", hour, minute);
            return String.format(Locale.ROOT, "%d:%02d %s", (hour + 11) % 12 + 1, minute, hour < 12 ? "AM" : "PM");
        }

        @Override protected String value(boolean isEditing) {
            if (isGameTime.isOn) {
                long time = Math.floorMod(game().worldTime + 6000, 24000L); // The first tick is at six in the morning
                return hour((int) (time / 1000), (int) (time % 1000 * 60 / 1000));
            }
            LocalDateTime now = LocalDateTime.now();
            String time = hour(now.getHour(), now.getMinute());
            if (!hasDate.isOn) return time;
            String date = now.format(DateTimeFormatter.ofPattern((isMonthFirst.isOn ? "MM/dd/" : "dd/MM/") + (hasLongYear.isOn ? "yyyy" : "yy")));
            return isTimeFirst.isOn ? time + " " + date : date + " " + time;
        }
    }

    public static final class Date extends HudModule.Text {
        private final Option.Choice style;

        Date() {
            super("Date", "Shows the day.", "time", 0.99f, 0.1f);
            title("Date");
            style = choice("Style", "", "Thu 31 Dec", "Thu 31 Dec", "31/12/2026", "12/31/2026", "2026-12-31");
            textOptions("{value}", 1);
        }

        @Override protected String value(boolean isEditing) {
            String[] patterns = {"EEE d MMM", "dd/MM/yyyy", "MM/dd/yyyy", "yyyy-MM-dd"};
            return LocalDateTime.now().format(DateTimeFormatter.ofPattern(patterns[style.index], Reka.mods.menu.isFrench() ? Locale.FRENCH : Locale.ENGLISH));
        }
    }

    public static final class Coordinates extends HudModule.Text {
        private final Option.Toggle hasDecimals, isVertical, hasVelocity, hasDimension, hasOther, hasBiome;
        private final Option.Slider decimals;
        private final Option.Bind copy;

        Coordinates() {
            super("Coordinates", "Shows your XYZ position in game.", "coordinates", 0.16f, 0.985f);
            title("Position");
            hasDecimals = toggle("Show Decimals", "", false);
            decimals = whole("Number of Decimals", "", 2, 1, 6);
            decimals.when(() -> hasDecimals.isOn);
            isVertical = toggle("Vertical Mode", "", false);
            hasVelocity = toggle("Show Velocity", "+ or -", true);
            hasVelocity.when(() -> isVertical.isOn);
            hasDimension = toggle("Show Dimension Name", "Shows the dimension name.", false);
            hasBiome = toggle("Show Biome", "", false);
            hasOther = toggle("Show Other Dimension Coords", "Where you would be in the Nether, or in the Overworld.", false);
            copy = bind("Copy to clipboard", "Lets you copy your coordinates to your clipboard with a key", Key.NONE);
            textOptions("X: {X} Y: {Y} Z: {Z}", 0.8f);
        }

        private String number(double value) { return hasDecimals.isOn ? decimals(value, decimals.whole()) : String.valueOf((int) Math.floor(value)); }

        private static String way(double speed) { return speed > 0.1 ? " +" : speed < -0.1 ? " -" : ""; }

        static String dimensionName(String id) {
            if (id.isEmpty()) return "";
            StringBuilder name = new StringBuilder();
            for (String word : id.replace("the_", "").split("_")) name.append(name.length() == 0 ? "" : " ").append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
            return name.toString();
        }

        @Override public void key(Key key, boolean isDown) {
            if (isDown && copy.is(key)) game().setClipboard(number(game().x) + " " + number(game().y) + " " + number(game().z));
        }

        @Override protected String value(boolean isEditing) { return ""; }

        @Override protected String fullText(boolean isEditing) {
            Game game = game();
            String text = format.value;
            if (isVertical.isOn) {
                boolean has = hasVelocity.isOn;
                text = "X: " + number(game.x) + (has ? way(game.speedX) : "") + "\nY: " + number(game.y) + (has ? way(game.speedY) : "") + "\nZ: " + number(game.z) + (has ? way(game.speedZ) : "");
            }
            text = text.replace("{X}", number(game.x)).replace("{Y}", number(game.y)).replace("{Z}", number(game.z)).replace("{D}", dimensionName(game.dimension));
            if (hasDimension.isOn) text = dimensionName(game.dimension) + (isVertical.isOn ? "\n" : " ") + text;
            if (hasOther.isOn && !game.dimension.contains("end")) {
                boolean isNether = game.dimension.contains("nether");
                double by = isNether ? 8 : 1 / 8.0;
                text += "\n" + (isNether ? "Overworld" : "Nether") + ": " + number(game.x * by) + " " + number(game.z * by);
            }
            return hasBiome.isOn && !game.biome.isEmpty() ? text + "\n" + game.biome : text;
        }
    }

    public static final class Pitch extends HudModule.Text {
        private final Option.Toggle onlyWithElytra;

        Pitch() {
            super("Pitch Display", "Shows your pitch.", "skull", 0.01f, 0.66f);
            title("Pitch");
            onlyWithElytra = toggle("Only render when elytra is equipped", "", false);
            textOptions("Pitch: {value}", 0.8f);
        }

        @Override protected String value(boolean isEditing) { return onlyWithElytra.isOn && !isEditing && !game().worn[1].id.equals("elytra") ? null : decimals(game().pitch, 1); }
    }

    public static final class Experience extends HudModule.Text {
        private final Option.Choice mode;
        private final Option.Toggle hasRemaining;

        Experience() {
            super("Experience Info", "Displays detailed XP information including level, progress, and XP counts.", "like", 0.35f, 0.9f);
            title("Experience");
            mode = choice("Display Mode", "Choose what XP info to show.", "Level & Percent", "Level Only", "Percent Only", "Level & Percent", "XP Counts", "Comprehensive");
            hasRemaining = toggle("Show Remaining XP", "", false);
            hasRemaining.when(() -> mode.index >= 3);
            textOptions("XP: {value}", 0.8f);
        }

        @Override protected String value(boolean isEditing) {
            Game game = game();
            int has = Math.round(game.levelProgress * game.levelCost);
            String percent = Math.round(game.levelProgress * 100) + "%", counts = has + "/" + game.levelCost + (hasRemaining.isOn ? " (" + (game.levelCost - has) + ")" : "");
            switch (mode.index) {
                case 0: return String.valueOf(game.level);
                case 1: return percent;
                case 2: return game.level + " (" + percent + ")";
                case 3: return counts;
                default: return game.level + " (" + percent + ") " + counts;
            }
        }
    }

    /** Starts, stops and starts again with a key. */
    public static final class Stopwatch extends HudModule.Text {
        private final Option.Bind start, again;
        private final Option.Color running, paused;
        private long before, since;
        private boolean isRunning;

        Stopwatch() {
            super("Stopwatch", "Measures the time.", "time", 0.5f, 0.12f);
            title("Keys");
            start = bind("Start/Pause/Resume Keybind", "", Key.N);
            again = bind("Reset Keybind", "", Key.M);
            running = color("Running Color", "", 0x00ff00, 1);
            paused = color("Paused Color", "", 0xffa500, 1);
            textOptions("{value}", 1);
        }

        @Override public void key(Key key, boolean isDown) {
            if (!isDown) return;
            if (start.is(key)) {
                long now = System.nanoTime();
                if (isRunning) before += now - since;
                since = now;
                isRunning = !isRunning;
            } else if (again.is(key)) {
                before = 0;
                since = System.nanoTime();
                isRunning = false;
            }
        }

        @Override protected int textColor() { return isRunning ? running.get() : before > 0 ? paused.get() : super.textColor(); }

        @Override protected String value(boolean isEditing) {
            long time = (before + (isRunning ? System.nanoTime() - since : 0)) / 10_000_000;
            return String.format(Locale.ROOT, "%02d:%02d.%02d", time / 6000, time / 100 % 60, time % 100);
        }
    }

    public static final class Countdown extends HudModule.Text {
        private final Option.Bind start;
        private final Option.Slider minutes, seconds;
        private long end, finished;

        Countdown() {
            super("Countdown", "Counts the time that is left: for a game, a pause or a meal in the oven.", "time", 0.5f, 0.2f);
            title("Time");
            start = bind("Start or Stop", "", Key.U);
            minutes = whole("Minutes", "", 10, 0, 180);
            seconds = whole("Seconds", "", 0, 0, 59);
            textOptions("{value}", 1);
        }

        @Override public String words() { return "timer alarm"; }

        @Override public void key(Key key, boolean isDown) {
            if (!isDown || !start.is(key)) return;
            finished = 0;
            end = end != 0 ? 0 : System.nanoTime() + Math.max(1, minutes.whole() * 60 + seconds.whole()) * 1_000_000_000L;
        }

        private static String clock(long seconds) {
            return seconds >= 3600 ? String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60) : String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
        }

        @Override protected String value(boolean isEditing) {
            long now = System.nanoTime();
            if (end != 0 && now >= end) {
                end = 0;
                finished = now;
                Reka.notify("Your countdown is over!");
                game().playWarning();
            }
            if (finished != 0 && now - finished < 15_000_000_000L) return (now - finished) / 400_000_000 % 2 == 1 ? "{red}0:00" : "0:00"; // Blinks
            return clock(end != 0 ? (end - now + 999_999_999) / 1_000_000_000 : minutes.whole() * 60 + seconds.whole());
        }
    }

    public static final class Session extends HudModule.Text {
        private final Option.Toggle hasClicks;
        private final long start = System.nanoTime();
        private int clicks;

        Session() {
            super("Session Info", "How long you have been playing, and how many times you have clicked.", "time", 0.99f, 0.26f);
            title("Session");
            hasClicks = toggle("Count the Clicks", "", true);
            textOptions("Playing for {value}", 0.8f);
        }

        @Override public void key(Key key, boolean isDown) { if (isDown && (key == Key.MOUSE_LEFT || key == Key.MOUSE_RIGHT)) clicks++; }

        @Override protected String value(boolean isEditing) {
            long minutes = (System.nanoTime() - start) / 60_000_000_000L;
            String time = minutes >= 60 ? minutes / 60 + " h " + String.format(Locale.ROOT, "%02d", minutes % 60) : minutes + " min";
            return hasClicks.isOn ? time + ", " + clicks + " clicks" : time;
        }
    }

    public static final class Record extends HudModule.Text {
        private final Option.Slider left, right;

        Record() {
            super("CPS Record", "Your best clicks per second, left and right.", "cursor", 0.99f, 0.34f);
            title("Record");
            left = whole("Left", "", 0, 0, 100);
            right = whole("Right", "", 0, 0, 100);
            when(0, () -> false);
            title("Record");
            action("Start Again", "Forgets your record.", "Reset", () -> left.value = right.value = 0);
            textOptions("Best CPS: {value}", 0.8f);
        }

        @Override protected String value(boolean isEditing) {
            left.set(Math.max(left.value, LEFT.perSecond()));
            right.set(Math.max(right.value, RIGHT.perSecond()));
            return left.whole() + " | " + right.whole();
        }
    }

    public static final class Notes extends HudModule.Text {
        private final Option.Text note;

        Notes() {
            super("Notes", "Keeps a few words on the screen: coordinates, a list, a reminder...", "text-box", 0.99f, 0.6f);
            title("Note");
            note = text("Text", "Write | to go to the next line.", "My note|Write it in the settings");
            textOptions("{value}", 0.8f);
        }

        @Override public String words() { return "memo reminder todo"; }
        @Override protected String value(boolean isEditing) { return note.value.replace('|', '\n'); }
    }

    /** Measures the pictures for some time, and compares them with the last test. */
    public static final class FpsTest extends HudModule.Text {
        private final Option.Bind start;
        private final Option.Slider duration, lastAverage, lastLow;
        private final java.util.List<Float> frames = new java.util.ArrayList<>();
        private double begin = -1;
        private String result = "";
        private boolean isAsked;

        FpsTest() {
            super("FPS Test", "Measures your FPS for a while, then compares them with the last test. Stay at the same place and look at the same thing both times.", "fps", 0.5f, 0.28f);
            lastAverage = slider("Last average", "", 0, 0, 100000);
            lastLow = slider("Last low", "", 0, 0, 100000);
            when(0, () -> false);
            title("Test");
            start = bind("Start the Test", "", Key.J);
            duration = whole("Duration", "In seconds. A longer test is more reliable.", 20, 5, 60);
            textOptions("{value}", 0.8f);
        }

        @Override public String words() { return "benchmark performance"; }
        @Override public void key(Key key, boolean isDown) { if (isDown && start.is(key)) isAsked = true; }

        @Override public void frame(double time, float step) {
            if (isAsked) {
                isAsked = false;
                frames.clear();
                begin = time + 1; // The hand leaves the keyboard
            }
            if (begin < 0) return;
            if (game().hasScreen || step > 1) {
                begin = -1;
                result = "FPS Test stopped: stay in the world until the end";
            } else if (time - begin >= duration.value) {
                begin = -1;
                finish();
            } else if (time >= begin) {
                frames.add(step);
            }
        }

        private void finish() {
            if (frames.isEmpty()) return;
            frames.sort(java.util.Collections.reverseOrder());
            float total = 0, slow = 0;
            int slowest = Math.max(1, frames.size() / 100);
            for (int i = 0; i < frames.size(); i++) {
                total += frames.get(i);
                if (i < slowest) slow += frames.get(i);
            }
            float average = frames.size() / total, low = slowest / slow;
            result = String.format(Locale.ROOT, "Average %.0f FPS, slowest 1%%: %.0f", average, low);
            if (lastAverage.value > 0) result += String.format(Locale.ROOT, "\nLast test %.0f and %.0f: %+.0f%% on average", lastAverage.value, lastLow.value, 100 * (average / lastAverage.value - 1));
            lastAverage.set(average);
            lastLow.set(low);
            Reka.save();
        }

        @Override protected String value(boolean isEditing) {
            double now = Reka.time();
            if (begin < 0) return result.isEmpty() ? "FPS Test: press " + game().label(start.key) + " to start" : result;
            return now < begin ? "FPS Test: get ready" : "FPS Test: " + (int) Math.ceil(duration.value - (now - begin)) + " s";
        }
    }

    // ---------- The computer

    private static com.sun.management.OperatingSystemMXBean system() { return (com.sun.management.OperatingSystemMXBean) java.lang.management.ManagementFactory.getOperatingSystemMXBean(); }

    private static double usage;
    private static long nextUsage;

    static String processor() {
        long now = System.nanoTime();
        if (now > nextUsage) {
            nextUsage = now + 1_000_000_000L;
            try {
                double load = system().getSystemCpuLoad();
                if (load >= 0) usage = load;
            } catch (Throwable e) { // Not every Java has it
                usage = 0;
            }
        }
        return Math.round(usage * 100) + "%";
    }

    static String memory() {
        Runtime runtime = Runtime.getRuntime();
        long used = (runtime.totalMemory() - runtime.freeMemory()) >> 20, most = runtime.maxMemory() >> 20;
        return used + "/" + most + " MB (" + used * 100 / most + "%)";
    }
}
