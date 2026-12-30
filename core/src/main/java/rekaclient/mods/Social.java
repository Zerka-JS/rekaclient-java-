package rekaclient.mods;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import rekaclient.Reka;
import rekaclient.game.Game;
import rekaclient.game.Key;
import rekaclient.module.Colored;
import rekaclient.module.Module;
import rekaclient.module.Option;

/** The mods about the chat and the other players. */
public final class Social {
    private static final String[] COLORS = {"Black", "Dark Blue", "Dark Green", "Dark Aqua", "Dark Red", "Dark Purple", "Gold", "Gray", "Dark Gray", "Blue", "Green", "Aqua", "Red", "Light Purple", "Yellow", "White"};

    private Social() {}

    private static Game game() { return Reka.game; }
    private static String code(Option.Choice color) { return "\u00a7" + "0123456789abcdef".charAt(color.index); }

    public static final class AutoGg extends Module {
        /** What the servers write when a game is over. */
        private static final String[] ENDS = {"1st killer -", "1st place -", "1st place:", "winner:", "winners:", "winner -", "winners -", "winning team:", "winning team -", "- damage dealt -", "top survivors", "top seeker:",
            "won the game!", "has won the game", "won the match", "wins the game", "game over!", "last team standing!", "winner #1", "victory!", "is the winner", "are the winners"};
        private final Option.Text text;
        private double next;

        AutoGg() {
            super("Auto GG", "Automatically sends a message when you win a game.", "like");
            title("Main");
            text = text("Text", "The text to send.", "GG");
        }

        public void hear(String message) {
            String line = message.trim().toLowerCase(Locale.ROOT);
            if (!isOn() || Reka.time() < next || game().server.isEmpty() || line.contains(": ") && !line.startsWith("win") && !line.startsWith("1st") && !line.startsWith("top")) return;
            for (String end : ENDS) if (line.contains(end)) {
                next = Reka.time() + 20;
                game().say(text.value);
                return;
            }
        }
    }

    public static final class CompactChat extends Module {
        private final Option.Text format;
        private final Option.Choice color, brackets, bracketColor;
        private final Option.Toggle hasBrackets;
        private String last = "";
        private int count = 1;

        CompactChat() {
            super("Compact Chat", "Stacks duplicate messages in chat.", "compactchat");
            title("Main");
            format = text("Format", "{count} for count.", " {count}");
            color = choice("Count Text Color", "", "Gray", COLORS);
            hasBrackets = toggle("Show Brackets", "", true);
            brackets = choice("Bracket Style", "", "( )", "( )", "[ ]", "{ }", "< >");
            bracketColor = choice("Bracket Color", "", "Dark Gray", COLORS);
            when(here() - 2, () -> hasBrackets.isOn);
        }

        /** How many times this message came in a row. */
        public int count(String message) {
            if (!isOn() || message.trim().isEmpty()) {
                last = "";
                return 1;
            }
            count = message.equals(last) ? count + 1 : 1;
            last = message;
            return count;
        }

        /** What comes after a message that came several times. */
        public String suffix(int count) {
            String number = code(color) + "x" + count, open = brackets.value().substring(0, 1), close = brackets.value().substring(2);
            return format.value.replace("{msg}", "").replace("{count}", hasBrackets.isOn ? code(bracketColor) + open + number + code(bracketColor) + close : number);
        }
    }

    public static final class Logger extends Module {
        private final Option.Toggle hasTime, isClean;

        Logger() {
            super("Message Logger", "Saves chat messages into a file.", "compactchat");
            title("Main");
            hasTime = toggle("Prepend Timestamp", "[timestamp] {msg} format", true);
            isClean = toggle("Save Clean Version", "Removes color codes from texts", true);
        }

        public void hear(String message) {
            if (!isOn()) return;
            LocalDateTime now = LocalDateTime.now();
            String line = (hasTime.isOn ? "[" + now.format(DateTimeFormatter.ofPattern("HH:mm:ss")) + "] " : "") + (isClean.isOn ? Colored.plain(message) : message) + "\n";
            Path file = game().folder().resolve("chat").resolve(now.format(DateTimeFormatter.ISO_LOCAL_DATE) + ".txt");
            try {
                Files.createDirectories(file.getParent());
                Files.write(file, line.getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (IOException e) {
                System.err.println("[RekaClient] Cannot write the chat: " + e);
            }
        }
    }

    public static final class Deaths extends Module {
        private final Option.Toggle hasWaypoints;
        private final Option.Slider most;
        private boolean wasDead;

        Deaths() {
            super("Death Logger", "Logs your coordinates in chat on death.", "deathlogger");
            title("Main");
            hasWaypoints = toggle("Death Waypoints", "Waypoint settings are managed in the Waypoints module.", true);
            most = whole("Max Death Waypoints", "", 5, 1, 50);
            most.when(() -> hasWaypoints.isOn);
        }

        @Override public void tick() {
            Game game = game();
            if (game.isDead && !wasDead) {
                int x = (int) Math.floor(game.x), y = (int) Math.floor(game.y), z = (int) Math.floor(game.z);
                game.tell("\u00a75[RekaClient] \u00a7fYou died at \u00a7e" + x + " " + y + " " + z + "\u00a7f (" + Counters.Coordinates.dimensionName(game.dimension) + ")");
                if (hasWaypoints.isOn) Reka.mods.waypoints.addDeath(most.whole());
            }
            wasDead = game.isDead;
        }
    }

    public static final class Notifier extends Module {
        private final Option.Text names;
        private final Option.Slider again;
        private final Option.Bind key;
        private final Set<String> here = new HashSet<>();
        private double next;

        Notifier() {
            super("Player Notifier", "Notifies you when a player is in the server.", "notification");
            title("Main");
            names = text("Player Names", "Separated by commas.", "");
            again = whole("Re-check", "(Seconds) After how long should it re-check for players", 5, 1, 500);
            key = bind("Re-check Keybind", "", Key.NONE);
        }

        @Override public void key(Key pressed, boolean isDown) {
            if (!isDown || !key.is(pressed)) return;
            here.clear();
            next = 0;
        }

        @Override public void tick() {
            if (Reka.time() < next) return;
            next = Reka.time() + again.value;
            Set<String> now = new HashSet<>();
            for (Game.Person person : game().people) now.add(person.name.toLowerCase(Locale.ROOT));
            for (String part : names.value.split(",")) {
                String name = part.trim(), id = name.toLowerCase(Locale.ROOT);
                if (name.isEmpty()) continue;
                if (!now.contains(id)) {
                    here.remove(id);
                } else if (here.add(id)) {
                    Reka.notify(name + " is on this server!");
                    game().playWarning();
                }
            }
        }
    }

    public static final class Nick extends Module {
        private final Option.Text name;
        private final Option.Choice color;
        private final Option.Toggle isBold, isHidden;

        Nick() {
            super("Nick", "Hides your username and replace it with something else. Works everywhere (chat, pause, third person, etc). Other people will not be able to see your nick.", "icognito");
            title("Main");
            name = text("Nickname", "", "Player");
            color = choice("Text Color", "", "White", COLORS);
            isBold = toggle("Bold", "", false);
            isHidden = toggle("Obfuscated", "", false);
        }

        /** The same text, without the name of the account. */
        public String hide(String text) {
            String own = game().playerName;
            if (!isOn() || own.length() < 3 || text.length() < own.length() || !text.contains(own)) return text;
            boolean isPlain = color.is("White") && !isBold.isOn && !isHidden.isOn;
            return text.replace(own, isPlain ? name.value : code(color) + (isBold.isOn ? "\u00a7l" : "") + (isHidden.isOn ? "\u00a7k" : "") + name.value + "\u00a7r");
        }
    }

    public static final class Skin extends Module {
        private final Option.Text name;
        private final Option.Toggle saves;

        Skin() {
            super("Skin Stealer", "Equip someone else's skin, on your screen only. They must be on the same server.", "skinstealer");
            title("Main");
            name = text("Player Name", "", "");
            saves = toggle("Save Skin Locally", "In the skins folder of RekaClient.", false);
            action("Wear This Skin", "", "Wear", this::wear);
            action("Your Own Skin", "", "Reset", () -> game().wearSkinOf("", false));
        }

        private void wear() {
            if (!isOn()) turn(true);
            else if (!game().wearSkinOf(name.value.trim(), saves.isOn)) Reka.notify(name.value + " is not on this server");
        }

        @Override protected void start() { if (!name.value.trim().isEmpty() && game().isInWorld && !game().wearSkinOf(name.value.trim(), saves.isOn)) Reka.notify(name.value + " is not on this server"); }
        @Override protected void stop() { game().wearSkinOf("", false); }
    }

    public static final class GuiScale extends Module {
        private final Option.Slider scale;
        private int last;

        GuiScale() {
            super("MC GUI Scale", "Change your GUI Scale beyond Minecraft's restrictions.", "scale");
            title("Main");
            scale = whole("UI Scale", "", 2, 1, 10);
        }

        public int scale() { return scale.whole(); }
        @Override protected void start() { game().setGuiScale(last = scale.whole()); }
        @Override protected void stop() { game().setGuiScale(0); }
        /** Not while the slider moves: the menu would change under the mouse. */
        public void check(boolean isMenuOpen) { if (isOn() && !isMenuOpen && last != scale.whole()) start(); }
    }

    public static final class Background extends Module {
        private final Option.Slider limit;

        Background() {
            super("Background Saver", "The game draws fewer pictures while you are in another window: your PC stays cool and the other programs run better.", "slowly");
            title("Main");
            limit = whole("FPS in the Background", "", 30, 5, 60);
        }

        /** Zero when there is no limit. */
        public int limit() { return isOn() ? limit.whole() : 0; }
    }
}
