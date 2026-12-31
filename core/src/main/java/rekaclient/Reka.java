package rekaclient;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.LongSupplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import rekaclient.cosmetics.Catalog;
import rekaclient.cosmetics.Colors;
import rekaclient.cosmetics.Image;
import rekaclient.cosmetics.Motion;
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
    private static LongSupplier clock = System::nanoTime; // The tests stop it, to look at one moment
    private static final long START = System.nanoTime();
    private static final List<String> NOTES = new ArrayList<>();
    private static final List<Double> NOTE_TIMES = new ArrayList<>();
    private static String config = "default";
    private static double lastFrame;

    private Reka() {}

    /** In seconds. */
    public static double time() { return (clock.getAsLong() - START) / 1e9; }

    // ---------- Settings

    public static void start(Game game) {
        Reka.game = game;
        mods = new Mods();
        readCosmetics();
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
        String chosen = cosmetics.toText();
        if (chosen.equals(knownCosmetics)) return; // The launcher may have written something newer
        Settings.write(cosmeticsFile(), knownCosmetics = chosen);
        cosmeticsTime = timeOf(cosmeticsFile());
    }

    // ---------- The cosmetics, that the launcher can change while the game is open

    private static String knownCosmetics = "";
    private static long cosmeticsTime, capeTime;
    private static double nextLook;

    private static Path cosmeticsFile() { return game.folder().resolve("cosmetics.txt"); }

    /** Zero when there is no such file. */
    private static long timeOf(Path file) { return file.toFile().lastModified(); }

    private static void readCosmetics() {
        Path cape = game.folder().resolve("cape.png");
        long time = timeOf(cape);
        if (time != capeTime) {
            capeTime = time;
            try {
                BufferedImage picture = time == 0 ? null : ImageIO.read(cape.toFile());
                Catalog.setOwnCape(picture == null ? null : new Image(picture.getWidth(), picture.getHeight(), picture.getRGB(0, 0, picture.getWidth(), picture.getHeight(), null, 0, picture.getWidth())));
            } catch (IOException e) {
                System.err.println("[RekaClient] Cannot read the picture of the cape: " + e);
            }
        }
        time = timeOf(cosmeticsFile());
        if (time == cosmeticsTime) return;
        cosmeticsTime = time;
        String chosen = Settings.read(cosmeticsFile());
        if (chosen == null) return;
        cosmetics = Selection.parse(chosen);
        knownCosmetics = cosmetics.toText();
    }

    /** Once per second: takes what was chosen in the launcher. */
    public static void lookForCosmetics() {
        if (time() < nextLook) return;
        nextLook = time() + 1;
        readCosmetics();
    }

    /** Does the player ask to look at the knife? By sneaking, or with the key that they chose in the launcher. */
    public static boolean wantsInspect(boolean sneaks) {
        if (!cosmetics.inspects) return false;
        if (cosmetics.inspectKey == 0) return sneaks;
        Key key = Key.windows(cosmetics.inspectKey, game);
        return key != Key.NONE && !game.hasScreen && game.isDown(key);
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
        lookForCosmetics();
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
            boolean hidesModules = mods.zoom.hidesModules() || menu.hudOpacity() < 0.02f;
            CANVAS.setOpacity(menu.hudOpacity());
            for (Module module : mods.all()) {
                if (!module.isOn()) continue;
                if (!hidesModules || module == mods.zoom) module.draw(CANVAS, now);
                if (module instanceof HudModule && !hidesModules && !game.isDebugShown) ((HudModule) module).drawHud(CANVAS, false, now);
            }
        }
        CANVAS.setOpacity(1);
        if (menu.isLeaving()) menu.draw(CANVAS, -1, -1, now);
        drawNotes(now);
        CANVAS.end();
    }

    private static void drawNotes(double now) {
        if (NOTES.isEmpty()) return;
        if (mods.animations.hasKeys()) {
            drawLivelyNotes(now);
            return;
        }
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

    /** They bounce in with the logo, and a line shows how long they stay. */
    private static void drawLivelyNotes(double now) {
        final float stays = 4, leaves = 0.35f;
        float size = CANVAS.height() * 0.022f, y = CANVAS.height() * 0.05f, height = size * 2.9f;
        for (int i = 0; i < NOTES.size(); i++) {
            float age = (float) (now - NOTE_TIMES.get(i)), leave = Motion.ease((age - stays + leaves) / leaves);
            if (age >= stays) {
                NOTES.remove(i);
                NOTE_TIMES.remove(i--);
                continue;
            }
            String text = Colored.read(Words.of(NOTES.get(i)));
            float width = Canvas.textWidth(text, size, true) + size * 4.4f, x = CANVAS.width() - (width + size) * (Motion.spring(age * 1.15f) - leave), shown = Math.min(1, age * 8) * (1 - leave);
            CANVAS.glow(x, y, width, height, size * 0.6f, size * 0.7f, Colors.fade(0x70000000, shown));
            CANVAS.round(x, y, width, height, size * 0.6f, Colors.fade(0xe615101f, shown));
            float left = 1 - Motion.clamp(age / (stays - leaves)), line = Math.max(2, size * 0.17f);
            CANVAS.clip(x + size * 0.5f, y + height - line, (width - size) * left, line);
            CANVAS.round(x + size * 0.5f, y + height - line, width - size, line, line / 2, Colors.fade(0xff7c4dff, shown));
            CANVAS.unclip();
            float logo = size * 1.75f * Motion.spring((age - 0.16f) * 1.4f);
            if (logo > 0) CANVAS.icon("white-logo", x + size * 1.65f - logo / 2, y + height / 2 - logo / 2, logo, Colors.fade(mods.menu.logo.get(), shown));
            CANVAS.text(text, x + size * 3.1f, y + height / 2, size, true, Colors.fade(0xffffffff, shown), Canvas.LEFT);
            y += (height + size * 0.5f) * Motion.out(age / 0.2f) * (1 - leave);
        }
    }

    public static void drawMenu(Canvas.Surface surface, int width, int height, float mouseX, float mouseY) {
        lookForCosmetics();
        CANVAS.begin(surface, width, height);
        menu.draw(CANVAS, mouseX, mouseY, time());
        CANVAS.end();
    }

    public static void drawWorld(WorldCanvas canvas) {
        double now = time();
        for (Module module : mods.all()) if (module.isOn() && module instanceof Scenery.InWorld) ((Scenery.InWorld) module).draw(canvas, now);
    }
}
