package rekaclient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import rekaclient.cosmetics.Catalog;
import rekaclient.cosmetics.Slot;
import rekaclient.draw.Canvas;
import rekaclient.draw.WorldCanvas;
import rekaclient.game.Game;
import rekaclient.game.Key;
import rekaclient.mods.Camera;
import rekaclient.module.HudModule;
import rekaclient.module.Module;
import rekaclient.module.Option;

/** The mods and the menu, with a game that does nothing. The client is one for the whole program: one test at a time. */
@Execution(ExecutionMode.SAME_THREAD)
class RekaTest {
    private static final WorldCanvas NOWHERE = new WorldCanvas() {
        @Override public void line(double x0, double y0, double z0, double x1, double y1, double z1, float thickness, int color, boolean isSeenThrough) { check(x0, y0, z0, x1, y1, z1, thickness); }
        @Override public void quad(double x0, double y0, double z0, double x1, double y1, double z1, double x2, double y2, double z2, double x3, double y3, double z3, int color, boolean isSeenThrough) {
            check(x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3);
        }

        private void check(double... values) { for (double value : values) assertFalse(Double.isNaN(value) || Double.isInfinite(value)); }
    };
    /** For the tests that do not look at the picture. */
    private static final Canvas.Surface NOTHING = new Canvas.Surface() {
        @Override public void draw(rekaclient.cosmetics.Texture texture, float[] corners, int[] colors, int count) {
            assertEquals(0, count % 4);
            for (int i = 0; i < count * 4; i++) assertFalse(Float.isNaN(corners[i]) || Float.isInfinite(corners[i]));
        }
        @Override public void item(Object item, float x, float y, float size, boolean hasCount) {}
        @Override public void player(float x, float y, float width, float height) {}
    };

    @TempDir Path folder;
    private FakeGame game;

    @BeforeEach
    void start() {
        Reka.cosmetics = new rekaclient.cosmetics.Selection();
        Reka.start(game = new FakeGame(folder));
    }

    private static Module mod(String name) {
        Module module = Reka.mods.find(name);
        assertNotNull(module, name);
        module.turn(true);
        return module;
    }

    @SuppressWarnings("unchecked")
    private static <T extends Option> T option(Module module, String name) {
        for (Option option : module.options) if (option.name.equals(name)) return (T) option;
        throw new AssertionError(module.name + " has no option called " + name);
    }

    private void press(Key key, boolean isDown) {
        if (isDown) game.down.add(key);
        else game.down.remove(key);
        Reka.key(key, isDown);
    }

    private static void sleep(int milliseconds) {
        try {
            Thread.sleep(milliseconds);
        } catch (InterruptedException e) {
            throw new AssertionError(e);
        }
    }

    // ---------- What it looks like

    private void picture(String name, int width, int height) throws IOException {
        game.width = width;
        game.height = height;
        Reka.mods.menu.isStill.isOn = true;
        for (int i = 0; i < 2; i++) Reka.drawMenu(NOTHING, width, height, -1, -1);
        if (System.getProperty("pictures") != null) sleep(3500); // The small pictures come from another thread
        Paper paper = new Paper(width, height, 0xff4f7a4a);
        if (Reka.menu.isEditing()) Reka.drawHud(paper, width, height);
        Reka.drawMenu(paper, width, height, -1, -1);
        assertTrue(paper.quads > 20, name + " is empty");
        paper.save(name);
    }

    private static void click(float x, float y, int width, int height) {
        Reka.menu.mouse(0, true, x, y);
        Reka.drawMenu(NOTHING, width, height, x, y);
        Reka.menu.mouse(0, false, x, y);
        Reka.drawMenu(NOTHING, width, height, x, y);
    }

    @Test
    void pagesAreThere() throws IOException {
        int[][] sizes = {{1920, 1080}, {854, 480}};
        for (int[] size : sizes) {
            int width = size[0], height = size[1];
            game.isFrench = width < 1000; // Both languages
            String end = "-" + width;
            float u = Math.min(height / 1000f, width / 1420f);
            for (String name : new String[]{"FPS", "Keystrokes", "Coordinates", "PotionHUD", "DirectionHUD", "Item Counter", "Waila", "Tab List", "FPS Graph", "Mouse Strokes", "Movable Chat"}) mod(name);
            Reka.menu.open(false);
            picture("home" + end, width, height);
            click(width / 2f, height * (0.5f - 0.17f + 0.225f + 0.027f), width, height); // MODS
            picture("mods" + end, width, height);
            float left = width / 2f - 670 * u, top = height / 2f - 440 * u;
            click(left + 100 * u, top + 190 * u, width, height); // Cosmetics
            Reka.cosmetics.set(Slot.KNIFE, Catalog.items(Slot.KNIFE).get(0));
            Reka.cosmetics.set(Slot.WINGS, Catalog.items(Slot.WINGS).get(3));
            picture("cosmetics" + end, width, height);
            click(left + 100 * u, top + 244 * u, width, height); // Settings
            picture("settings" + end, width, height);
            click(left + 100 * u, top + 298 * u, width, height); // Configs
            picture("configs" + end, width, height);
            click(left + 100 * u, top + 352 * u, width, height); // Move the HUD
            assertTrue(Reka.menu.isEditing());
            picture("edit" + end, width, height);
            Reka.menu.key(Key.ESCAPE, false);
            assertFalse(Reka.menu.isEditing());
            Reka.menu.key(Key.ESCAPE, false);
            assertFalse(Reka.menu.isOpen());
        }
        Paper hud = new Paper(1920, 1080, 0xff4f7a4a);
        Reka.frame();
        Reka.notify("Hello");
        sleep(400);
        Reka.drawHud(hud, 1920, 1080);
        hud.save("hud");
    }

    /** A child in front of the keyboard: nothing may break, whatever is clicked. */
    @Test
    void surviveRandomClicks() {
        for (int seed = 0; seed < 6; seed++) {
            Random random = new Random(seed);
            for (Module module : Reka.mods.all()) module.turn(random.nextInt(3) == 0);
            game.isFrench = seed % 2 == 1;
            int width = 400 + random.nextInt(2200), height = 300 + random.nextInt(1200);
            game.width = width;
            game.height = height;
            float x = 0, y = 0;
            Reka.menu.open(false);
            for (int i = 0; i < 2500; i++) {
                if (!Reka.menu.isOpen()) Reka.menu.open(random.nextInt(4) == 0);
                if (random.nextInt(3) > 0) {
                    x = random.nextInt(width);
                    y = random.nextInt(height);
                }
                int what = random.nextInt(20);
                if (what < 12) Reka.menu.mouse(random.nextInt(8) == 0 ? 1 : 0, true, x, y);
                if (what < 9) Reka.menu.mouse(0, false, x, y);
                if (what == 12) Reka.menu.scroll(random.nextInt(9) - 4);
                if (what == 13) Reka.menu.type((char) (32 + random.nextInt(95)));
                if (what == 14) Reka.menu.key(Key.values()[random.nextInt(Key.values().length)], random.nextInt(4) == 0);
                Reka.drawMenu(NOTHING, width, height, x, y);
                if (i % 5 == 0) {
                    Reka.frame();
                    Reka.tick();
                    Reka.drawHud(NOTHING, width, height);
                    Reka.drawWorld(NOWHERE);
                }
            }
            Reka.menu.closed();
        }
    }

    @Test
    void everyModWorksAlone() {
        for (Module module : Reka.mods.all()) {
            for (Module other : Reka.mods.all()) other.turn(other == module);
            for (int i = 0; i < 3; i++) {
                game.perspective = i;
                Reka.frame();
                Reka.tick();
                for (Key key : new Key[]{Key.C, Key.V, Key.LEFT_ALT, Key.N, Key.M, Key.U, Key.J, Key.B}) {
                    press(key, true);
                    press(key, false);
                }
                Reka.attack(new Game.Hit(1, 2.9, true));
                Reka.hurt(1);
                Reka.hear("Alex: hello");
                Reka.drawHud(NOTHING, 1920, 1080);
                Reka.drawWorld(NOWHERE);
                Reka.mouse(3, 4, 70);
                Camera.fov(70, 77);
            }
            game.perspective = 0;
            if (module instanceof HudModule) {
                assertTrue(((HudModule) module).drawHud(canvas(), true, 1), module.name + " cannot be moved");
            }
            for (int i = 0; i < 4; i++) {
                for (Option option : module.options) option.isShown();
            }
            assertTrue(Canvas.hasIcon(module.icon), module.name + " has no icon: " + module.icon);
            module.turn(false);
        }
    }

    private static Canvas canvas() {
        Canvas canvas = new Canvas();
        canvas.begin(NOTHING, 1920, 1080);
        return canvas;
    }

    @Test
    void everySizeOfTextHasItsLetters() {
        for (int size = 1; size < 400; size++) {
            for (boolean isBold : new boolean[]{false, true}) assertTrue(Canvas.textWidth("Reka \u4e2d \u00e9 ?", size, isBold) > size, size + " " + isBold);
        }
    }

    @Test
    void namesAreDifferent() {
        Set<String> names = new HashSet<>();
        for (Module module : Reka.mods.all()) assertTrue(names.add(module.name), module.name);
    }

    // ---------- Settings

    @Test
    void settingsComeBack() {
        Random random = new Random(5);
        for (Module module : Reka.mods.all()) {
            module.turn(random.nextBoolean());
            module.isFavorite = random.nextInt(5) == 0;
            for (Option option : module.options) {
                if (option instanceof Option.Toggle) ((Option.Toggle) option).isOn = random.nextBoolean();
                if (option instanceof Option.Slider) ((Option.Slider) option).set(((Option.Slider) option).least + random.nextFloat() * (((Option.Slider) option).most - ((Option.Slider) option).least));
                if (option instanceof Option.Color) ((Option.Color) option).argb = random.nextInt();
                if (option instanceof Option.Text) ((Option.Text) option).value = "a = b\\n \\ [x] \n\u00e9 " + random.nextInt();
                if (option instanceof Option.Choice) ((Option.Choice) option).index = random.nextInt(((Option.Choice) option).values.length);
                if (option instanceof Option.Bind) ((Option.Bind) option).key = Key.values()[random.nextInt(Key.values().length)];
            }
            if (module instanceof HudModule) ((HudModule) module).placeX = random.nextFloat();
        }
        String before = Reka.mods.write().toString();
        Reka.save();
        Reka.start(new FakeGame(folder));
        assertEquals(before, Reka.mods.write().toString());
    }

    @Test
    void brokenSettingsAreNotAProblem() throws IOException {
        Files.createDirectories(folder.resolve("configs"));
        Files.write(folder.resolve("configs/default.txt"), "nonsense\n[FPS]\non = 1\nUI Scale = big\nText Color = zz\n[Nothing]\nx = 1\n[Waypoints]\ncount = 2\npoint 0 = a b\n[Text Hotkey]\ncount = -5".getBytes(StandardCharsets.UTF_8));
        Reka.start(game);
        assertTrue(Reka.mods.find("FPS").isOn());
        assertFalse(Reka.mods.find("CPS").isOn());
        Reka.drawHud(NOTHING, 1920, 1080);
    }

    @Test
    void configsAreSeparate() {
        mod("Fullbright");
        Reka.addConfig();
        assertEquals("config 2", Reka.mods.menu.config.value());
        Reka.mods.find("Fullbright").turn(false);
        Reka.mods.menu.config.index = 1;
        assertEquals("default", Reka.mods.menu.config.value());
        Reka.apply();
        assertTrue(Reka.mods.find("Fullbright").isOn());
        assertEquals("default", Reka.mods.menu.config.value());
    }

    // ---------- What the mods do

    @Test
    void zoomComesAndGoes() {
        mod("Zoom");
        assertEquals(77, Camera.fov(70, 77), 0.01);
        press(Key.C, true);
        for (int i = 0; i < 60; i++) {
            sleep(4);
            Reka.frame();
        }
        assertEquals(30, Camera.fov(70, 70), 1);
        assertTrue(Reka.scroll(1));
        for (int i = 0; i < 60; i++) {
            sleep(4);
            Reka.frame();
        }
        assertEquals(20, Camera.fov(70, 70), 1);
        assertTrue(Reka.mods.zoom.hidesHand());
        press(Key.C, false);
        assertFalse(Reka.scroll(1));
        for (int i = 0; i < 100; i++) {
            sleep(4);
            Reka.frame();
        }
        assertEquals(70, Camera.fov(70, 70), 0.5);
    }

    @Test
    void freeLookLeavesThePlayerAlone() {
        mod("FreeLook");
        press(Key.LEFT_ALT, true);
        assertTrue(Reka.mods.freeLook.isLooking());
        assertEquals(1, game.perspective);
        double[] turn = Reka.mouse(100, 10, 70);
        assertEquals(0, turn[0]);
        assertEquals(40 + 15, Reka.mods.freeLook.yaw(), 0.01);
        press(Key.LEFT_ALT, false);
        assertEquals(0, game.perspective);
        assertEquals(100, Reka.mouse(100, 10, 70)[0], 0.01);

        game.server = "mc.hypixel.net";
        press(Key.LEFT_ALT, true);
        assertFalse(Reka.mods.freeLook.isLooking());
    }

    @Test
    void onlyTheLastDirectionCounts() {
        mod("Null Movement");
        press(Key.A, true);
        game.held.add(Game.Control.LEFT);
        press(Key.D, true);
        assertFalse(game.held.contains(Game.Control.LEFT));
        press(Key.D, false);
        assertTrue(game.held.contains(Game.Control.LEFT));
        press(Key.A, false);
        assertFalse(game.held.contains(Game.Control.RIGHT));
    }

    @Test
    void sprintsAlone() {
        mod("Toggle Sprint");
        Reka.tick();
        assertTrue(game.held.contains(Game.Control.SPRINT));
        Reka.mods.find("Toggle Sprint").turn(false);
        assertFalse(game.held.contains(Game.Control.SPRINT));
    }

    @Test
    void chatMods() throws IOException {
        mod("Auto GG");
        mod("Compact Chat");
        mod("Nick");
        mod("Message Logger");
        game.server = "play.example.com";
        Reka.hear("Alex: who is the winner - lol");
        assertTrue(game.said.isEmpty());
        Reka.hear("            1st Killer - Alex - 12");
        assertEquals("GG", game.said.get(0));
        Reka.hear("Winner: Alex");
        assertEquals(1, game.said.size(), "Only once per game");
        assertEquals(1, Reka.mods.compactChat.count("hello"));
        assertEquals(2, Reka.mods.compactChat.count("hello"));
        assertEquals(1, Reka.mods.compactChat.count("bye"));
        assertEquals("<Player> hi", Reka.mods.nick.hide("<Steve> hi"));
        try (java.util.stream.Stream<Path> files = Files.list(folder.resolve("chat"))) { assertEquals(1, files.count()); }
    }

    @Test
    void deathsAreKept() {
        mod("Death Logger");
        mod("Waypoints");
        game.isDead = true;
        Reka.tick();
        Reka.tick();
        assertEquals(1, game.told.size());
        assertTrue(game.told.get(0).contains("120 64 -34"), game.told.get(0));
        assertEquals(1, Reka.mods.waypoints.visible().size());
        Reka.save();
        Reka.start(game);
        assertEquals(1, Reka.mods.waypoints.visible().size());
        game.dimension = "the_nether";
        assertEquals(0, Reka.mods.waypoints.visible().size());
    }

    @Test
    void itemsAreNotThrown() {
        mod("Inventory Lock");
        assertFalse(Reka.mods.lock.allowsDrop());
        assertTrue(Reka.mods.lock.allowsDrop(), "The second time in a row");
        game.hand.most = 0;
        assertTrue(Reka.mods.lock.allowsDrop());
    }

    @Test
    void movedPartsStayWhereTheyAre() {
        assertNull(Reka.mods.chat.place(0, 500, 300, 200, 1920, 1080));
        Reka.mods.chat.turn(true);
        assertNull(Reka.mods.chat.place(0, 500, 300, 200, 1920, 1080), "Not moved yet");
        Canvas canvas = canvas();
        Reka.mods.chat.drawHud(canvas, true, 0);
        assertEquals(500, Reka.mods.chat.y, 1);
        Reka.mods.chat.moveTo(100, 200, canvas);
        float[] place = Reka.mods.chat.place(0, 500, 300, 200, 1920, 1080);
        assertEquals(100, place[0], 0.5);
        assertEquals(200, place[1], 0.5);
        assertEquals(1, place[2]);
    }

    @Test
    void menuOpensWithItsKey() {
        assertTrue(Reka.key(Key.K, true));
        assertTrue(Reka.menu.isOpen());
        assertEquals(1, game.menuOpened);
        assertFalse(Reka.key(Key.C, true), "The game has a screen now");
        Reka.menu.key(Key.K, false);
        assertFalse(Reka.menu.isOpen());
        assertEquals(1, game.menuClosed);
    }

    /** The menu goes away softly, while the player already plays. */
    @Test
    void menuLeavesSoftly() {
        assertEquals(1, Reka.menu.hudOpacity());
        Reka.key(Key.K, true);
        for (int i = 0; i < 30; i++) {
            Reka.drawMenu(NOTHING, 1280, 720, 5, 5);
            sleep(30);
        }
        assertEquals(0, Reka.menu.hudOpacity(), 0.01);
        Reka.menu.key(Key.K, false);
        assertFalse(Reka.menu.isOpen());
        assertFalse(game.hasScreen);
        assertTrue(Reka.menu.isLeaving());
        Reka.drawHud(NOTHING, 1280, 720);
        sleep(60);
        Reka.drawHud(NOTHING, 1280, 720);
        float between = Reka.menu.hudOpacity();
        assertTrue(between > 0.05 && between < 0.95, "It jumps: " + between);
        for (int i = 0; i < 20; i++) {
            Reka.drawHud(NOTHING, 1280, 720);
            sleep(30);
        }
        assertFalse(Reka.menu.isLeaving());
        assertEquals(1, Reka.menu.hudOpacity());
    }

    /** Counts the corners, and checks them. */
    private static int fallen() {
        int[] corners = {0};
        Reka.mods.animations.drawFallen(body -> new rekaclient.cosmetics.Painter() {
            @Override public void draw(rekaclient.cosmetics.Texture texture, boolean glows, boolean canGlint, Shape shape) {}
            @Override public void paint(Object picture, boolean isSolid, Paint shape) {
                int[] here = {0};
                shape.emit((x, y, z, u, v, color) -> {
                    assertFalse(Float.isNaN(x + y + z + u + v) || Math.abs(x) > 300 || Math.abs(y) > 300 || Math.abs(z) > 300, x + " " + y + " " + z);
                    assertTrue(picture == null || u >= -0.001f && u <= 0.751f && v >= -0.001f && v <= 0.501f, u + " " + v);
                    here[0]++;
                });
                assertEquals(0, here[0] % 4);
                corners[0] += here[0];
            }
        });
        return corners[0];
    }

    @Test
    void whoIsEliminatedBreaks() {
        assertTrue(Reka.mods.animations.isOn()); // As usual
        Reka.tick();
        Reka.attack(new Game.Hit(0, 2, true));
        Reka.tick();
        assertEquals(0, fallen());
        assertFalse(Reka.mods.animations.hides(0));
        game.victimIsDead = true;
        Reka.tick();
        assertTrue(Reka.mods.animations.hides(0));
        int most = 0;
        for (int i = 0; i < 17; i++) {
            most = Math.max(most, fallen());
            sleep(100);
        }
        assertTrue(most > 400 && most < 30000, most + " corners");
        assertEquals(0, fallen());
        assertTrue(Reka.mods.animations.hides(0)); // Until the game removes it
        game.victimIsGone = true;
        Reka.tick();
        assertFalse(Reka.mods.animations.hides(0));

        // Nobody hit them
        Reka.tick();
        assertEquals(0, fallen());
        // A server may take them away at once
        game.victimIsDead = game.victimIsGone = false;
        Reka.attack(new Game.Hit(1, 2, true));
        game.victimIsGone = true;
        Reka.tick();
        assertTrue(fallen() > 0);
        assertFalse(Reka.mods.animations.hides(1));
        game.dimension = "the_nether"; // Another world
        Reka.tick();
        assertEquals(0, fallen());

        RekaTest.<Option.Toggle>option(Reka.mods.animations, "Eliminations").isOn = false;
        game.victimIsGone = false;
        Reka.attack(new Game.Hit(2, 2, true));
        game.victimIsDead = true;
        Reka.tick();
        assertEquals(0, fallen());
    }

    /** The settings of the players who come from an older version do not know it. */
    @Test
    void newAnimationsAreOnForEveryone() throws IOException {
        Reka.save();
        Path file = folder.resolve("configs/default.txt");
        String text = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        int from = text.indexOf("[Reka Animations]"), to = text.indexOf("\n[", from + 1);
        Files.write(file, (text.substring(0, from) + text.substring(to + 1)).getBytes(StandardCharsets.UTF_8));
        Reka.start(game = new FakeGame(folder));
        assertTrue(Reka.mods.animations.isOn());
        Reka.mods.animations.turn(false);
        Reka.save();
        Reka.start(game = new FakeGame(folder));
        assertFalse(Reka.mods.animations.isOn());
    }

    /** Several moments of the opening, the keys and the messages. */
    @Test
    void interfaceComesToLife() throws IOException {
        mod("Keystrokes");
        Reka.drawHud(NOTHING, 1280, 720);
        for (Key key : new Key[]{Key.W, Key.MOUSE_LEFT, Key.SPACE}) press(key, true);
        Reka.notify("Zoom is on");
        for (int i = 0; i < 12; i++) {
            Paper paper = new Paper(1280, 720, 0xff4f7a4a);
            Reka.drawHud(paper, 1280, 720);
            paper.save("life-hud-" + (char) ('a' + i));
            if (i == 7) press(Key.W, false);
            sleep(i < 8 ? 25 : 40);
        }
        press(Key.MOUSE_LEFT, false);
        press(Key.SPACE, false);
        Reka.menu.open(false);
        double start = Reka.time();
        for (int i = 0; i < 24; i++) {
            Paper paper = new Paper(1280, 720, 0xff4f7a4a);
            Reka.drawMenu(paper, 1280, 720, -1, -1);
            paper.save("life-menu-" + (char) ('a' + i));
            if (Reka.time() - start > 2) break;
        }
        // It can be used at once
        Reka.menu.closed();
        game.hasScreen = false;
        sleep(600);
        Reka.menu.open(false);
        Reka.drawMenu(NOTHING, 1920, 1080, -1, -1);
        click(960, 1080 * (0.5f - 0.17f + 0.225f + 0.027f), 1920, 1080);
        Reka.menu.key(Key.ESCAPE, false); // From the mods to the first screen, and not out of the menu
        assertTrue(Reka.menu.isOpen());
    }
}
