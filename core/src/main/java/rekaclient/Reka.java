package rekaclient;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import rekaclient.cosmetics.Colors;
import rekaclient.cosmetics.Selection;
import rekaclient.draw.Canvas;
import rekaclient.draw.WorldCanvas;
import rekaclient.game.Game;
import rekaclient.game.Key;
import rekaclient.menu.Menu;
import rekaclient.menu.Words;
import rekaclient.mods.Camera;
import rekaclient.mods.Counters;
import rekaclient.mods.Mods;
import rekaclient.mods.Scenery;
import rekaclient.module.Colored;
import rekaclient.module.HudModule;
import rekaclient.module.Module;
import rekaclient.module.Settings;

/** The client. The part that knows the version of the game calls these methods, always from the thread of the game. */
public final class Reka {
    public static final String NAME = "RekaClient";

    public static Game game;
    public static Mods mods;
    public static Selection cosmetics = new Selection();
    public static Menu menu;

    private static final Canvas CANVAS = new Canvas();
    private static final long START = System.nanoTime();
    private static final List<String> NOTES = new ArrayList<>();
    private static final List<Double> NOTE_TIMES = new ArrayList<>();
    private static String config = "default";
    private static double lastFrame;

    private Reka() {}

    /** In seconds. */
    public static double time() { return (System.nanoTime() - START) / 1e9; }

    // ---------- Settings

    public static void start(Game game) {
        Reka.game = game;
        mods = new Mods();
        String chosen = Settings.read(game.folder().resolve("cosmetics.txt"));
        if (chosen != null) cosmetics = Selection.parse(chosen);
        String active = Settings.read(game.folder().resolve("active.txt"));
        config = active != null && configs().contains(active.trim()) ? active.trim() : "default";
        load();
        menu = new Menu();
    }

    private static Path file(String name) { return game.folder().resolve("configs").resolve(name + ".txt"); }

    private static List<String> configs() {
        List<String> names = new ArrayList<>();
        if (Files.isDirectory(game.folder().resolve("configs"))) try (Stream<Path> files = Files.list(game.folder().resolve("configs"))) {
            names = files.map(file -> file.getFileName().toString()).filter(name -> name.endsWith(".txt")).map(name -> name.substring(0, name.length() - 4)).sorted().collect(Collectors.toList());
        } catch (IOException e) {
            System.err.println("[RekaClient] Cannot list the configs: " + e);
        }
        if (!names.contains("default")) names.add(0, "default");
        return names;
    }

    private static void load() {
        String text = Settings.read(file(config));
        if (text == null) mods.startWithUsual();
        else mods.read(Settings.parse(text));
        mods.menu.setConfigs(configs(), config);
        mods.menu.apply();
    }

    public static void save() {
        Settings.write(file(config), mods.write().toString());
        Settings.write(game.folder().resolve("active.txt"), config);
        Settings.write(game.folder().resolve("cosmetics.txt"), cosmetics.toText());
    }

    /** After a change in the menu. */
    public static void apply() {
        mods.menu.apply();
        if (mods.menu.config.is(config)) return;
        String next = mods.menu.config.value();
        save();
        config = next;
        load();
        save();
    }

    public static void addConfig() {
        List<String> names = configs();
        int number = 2;
        while (names.contains("config " + number)) number++;
        save();
        config = "config " + number;
        save();
        mods.menu.setConfigs(configs(), config);
    }

    public static void removeConfig() {
        try {
            Files.deleteIfExists(file(config));
        } catch (IOException e) {
            System.err.println("[RekaClient] Cannot remove a config: " + e);
        }
        config = "default";
        load();
        save();
    }

    // ---------- What happens in the game

    /** Twenty times per second, in a world, once the state of the game is known. */
    public static void tick() {
        for (Module module : mods.all()) if (module.isOn()) module.tick();
        mods.guiScale.check(menu.isOpen());
    }

    /** A key or a button. True when the game must not see it. */
    public static boolean key(Key key, boolean isDown) {
        if (game.hasScreen) return false;
        if (isDown && key == Key.MOUSE_LEFT) Counters.LEFT.add();
        if (isDown && key == Key.MOUSE_RIGHT) Counters.RIGHT.add();
        if (isDown && (mods.menu.open.is(key) || mods.menu.edit.is(key))) {
            menu.open(mods.menu.edit.is(key));
            game.openMenu();
            return true;
        }
        for (Module module : mods.all()) if (module.isOn()) module.key(key, isDown);
        return false;
    }

    /** True when the wheel does nothing else. */
    public static boolean scroll(double by) { return !game.hasScreen && by != 0 && (mods.zoom.scroll(by) || mods.wheel.isOn()); }

    public static void attack(Game.Hit hit) { for (Module module : mods.all()) if (module.isOn()) module.attack(hit); }

    /** Something near is hurt: the server says so. */
    public static void hurt(int entity) {
        mods.combo.hurt(entity);
        mods.hitPing.hurt(entity);
    }

    /** A message of the chat, without its colors. */
    public static void hear(String message) {
        mods.autoGg.hear(message);
        mods.logger.hear(message);
    }

    /** The list of the entities takes some time: only when it is useful. */
    public static boolean needsEntities() { return mods.hitbox.isOn() || mods.tntTimer.isOn() || mods.opponentReach.isOn(); }

    /** A few words on the screen, for some seconds. */
    public static void notify(String text) {
        NOTES.add(text);
        NOTE_TIMES.add(time());
        if (NOTES.size() > 5) {
            NOTES.remove(0);
            NOTE_TIMES.remove(0);
        }
    }

    // ---------- Each picture

    /** Before anything is drawn, in a world. */
    public static void frame() {
        double now = time();
        float step = (float) Math.max(0, Math.min(10, now - lastFrame));
        lastFrame = now;
        for (Module module : mods.all()) if (module.isOn()) module.frame(now, step);
    }

    private static double lastMouse;

    /** Each time the game turns the head with the mouse: how far it moved, and how far the head must turn. The field of view is the one of the options. */
    public static double[] mouse(double dx, double dy, float fov) {
        double now = time();
        float step = (float) Math.min(0.1, now - lastMouse);
        lastMouse = now;
        return Camera.mouse(dx, dy, step, fov);
    }

    /** On the screen of the game, under its menus. */
    public static void drawHud(Canvas.Surface surface, int width, int height) {
        double now = time();
        CANVAS.begin(surface, width, height);
        if (!game.isHudHidden && !(menu.isOpen() && menu.isEditing())) {
            boolean hidesModules = mods.zoom.hidesModules() || menu.isOpen();
            for (Module module : mods.all()) {
                if (!module.isOn()) continue;
                if (!hidesModules || module == mods.zoom) module.draw(CANVAS, now);
                if (module instanceof HudModule && !hidesModules && !game.isDebugShown) ((HudModule) module).drawHud(CANVAS, false, now);
            }
        }
        drawNotes(now);
        CANVAS.end();
    }

    private static void drawNotes(double now) {
        float size = CANVAS.height() * 0.022f, y = CANVAS.height() * 0.06f;
        for (int i = 0; i < NOTES.size(); i++) {
            float age = (float) (now - NOTE_TIMES.get(i)), shown = Math.min(1, Math.min(age * 5, (4 - age) * 3));
            if (age >= 4) {
                NOTES.remove(i);
                NOTE_TIMES.remove(i--);
                continue;
            }
            String text = Words.of(NOTES.get(i));
            float width = Canvas.textWidth(Colored.read(text), size, true) + size * 2.6f, x = CANVAS.width() - (width + size) * shown;
            CANVAS.round(x, y, width, size * 2.2f, size * 0.5f, Colors.fade(0xe618161c, shown));
            CANVAS.round(x, y, size * 0.35f, size * 2.2f, size * 0.17f, Colors.fade(0xff7c4dff, shown));
            CANVAS.text(Colored.read(text), x + size * 1.3f, y + size * 1.1f, size, true, Colors.fade(0xffffffff, shown), Canvas.LEFT);
            y += size * 2.7f * shown;
        }
    }

    public static void drawMenu(Canvas.Surface surface, int width, int height, float mouseX, float mouseY) {
        CANVAS.begin(surface, width, height);
        menu.draw(CANVAS, mouseX, mouseY, time());
        CANVAS.end();
    }

    public static void drawWorld(WorldCanvas canvas) {
        double now = time();
        for (Module module : mods.all()) if (module.isOn() && module instanceof Scenery.InWorld) ((Scenery.InWorld) module).draw(canvas, now);
    }
}
