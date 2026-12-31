package rekaclient.test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Callable;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.particle.ParticleType;
import net.minecraft.world.level.LevelGeneratorType;
import net.minecraft.world.level.LevelInfo;
import org.apache.logging.log4j.LogManager;
import org.lwjgl.opengl.Display;
import rekaclient.Reka;
import rekaclient.cosmetics.Catalog;
import rekaclient.cosmetics.Item;
import rekaclient.cosmetics.Slot;
import rekaclient.draw.Canvas;
import rekaclient.legacy.MenuScreen;
import rekaclient.module.Module;

/**
 * Plays the real game by itself and takes pictures, next to the thread of the game. The keys are real ones, from xdotool.
 * The scenes can be chosen with -Prekaclient.scenes=knives,worn.
 */
public final class PlayTest implements ClientModInitializer, Runnable {
    @Override public void onInitializeClient() {
        Thread thread = new Thread(this, "PlayTest");
        thread.setDaemon(true);
        thread.start();
    }

    private static MinecraftClient minecraft() { return MinecraftClient.getInstance(); }

    @Override public void run() {
        try {
            while (minecraft() == null || !(minecraft().currentScreen instanceof TitleScreen)) Thread.sleep(100);
            play();
            LogManager.getLogger("PlayTest").info("PLAYED");
        } catch (Throwable problem) {
            LogManager.getLogger("PlayTest").error("FAILED", problem);
        }
        minecraft().scheduleStop();
    }

    private void play() throws Exception {
        String chosen = System.getProperty("rekaclient.scenes", "");
        List<String> scenes = Arrays.asList((chosen.isEmpty() ? "knives,worn,menu,mods,looks,parts,launcher" : chosen).split(","));
        if (scenes.contains("audit")) on(() -> org.spongepowered.asm.mixin.MixinEnvironment.getCurrentEnvironment().audit()); // Every change to the game finds its place
        pause(1500);
        tool("search", "--sync", "--name", "^RekaClient", "windowfocus"); // There is no desktop to do it
        await(Display::isActive, "The window is not in front");
        picture("title");
        if (scenes.contains("menu")) {
            click(986, 358); // Our button is at the right of the first one
            pause(1200);
            picture("title-menu");
            press("Escape"); // To the large buttons
            pause(600);
            press("Escape");
            await(() -> minecraft().currentScreen instanceof TitleScreen, "The menu does not close");
        }
        if (scenes.contains("night")) {
            on(() -> Reka.cosmetics.titleScreen = true);
            pause(500);
            picture("title-night");
        }
        if (scenes.contains("guest")) {
            guest();
            return;
        }
        on(() -> {
            minecraft().options.pauseOnLostFocus = false;
            LevelInfo info = new LevelInfo(1, LevelInfo.GameMode.field_9220, false, false, LevelGeneratorType.FLAT).enableCommands();
            minecraft().startIntegratedServer("test" + System.nanoTime(), "Test", info);
        });
        while (minecraft().player == null || minecraft().currentScreen != null) Thread.sleep(100);
        command("time set 6000");
        command("weather clear 100000");
        command("gamerule doDaylightCycle false");
        ticks(40);
        if (scenes.contains("knives")) knives();
        if (scenes.contains("inspect")) inspect();
        if (scenes.contains("moves")) moves();
        if (scenes.contains("all")) all();
        if (scenes.contains("pages")) pages();
        if (scenes.contains("host")) host();
        if (scenes.contains("worn")) worn();
        if (scenes.contains("menu")) menu();
        if (scenes.contains("launcher")) launcher();
        if (scenes.contains("mods")) mods();
        if (scenes.contains("looks")) looks();
        if (scenes.contains("parts")) parts();
        if (scenes.contains("play")) keys();
        if (scenes.contains("mood")) mood();
        if (scenes.contains("life")) life();
        if (scenes.contains("speed")) speed();
    }

    // ---------- What a player does

    private static void pause(long milliseconds) throws InterruptedException { Thread.sleep(milliseconds); }
    private static void on(Runnable work) throws Exception { minecraft().submit(work).get(); }
    private static <T> T get(Callable<T> work) throws Exception { return minecraft().submit(work).get(); }
    private static void check(boolean isRight, String problem) { if (!isRight) throw new AssertionError(problem); }

    private static void await(Callable<Boolean> wanted, String problem) throws Exception {
        for (long end = System.currentTimeMillis() + 8000; !get(wanted); Thread.sleep(50)) check(System.currentTimeMillis() < end, problem);
    }

    private static void ticks(int count) throws Exception {
        int end = minecraft().inGameHud.getTicks() + count;
        while (minecraft().inGameHud.getTicks() < end) Thread.sleep(5);
    }

    private static void tool(String... words) throws Exception {
        String[] all = new String[words.length + 1];
        all[0] = "xdotool";
        System.arraycopy(words, 0, all, 1, words.length);
        check(new ProcessBuilder(all).inheritIO().start().waitFor() == 0, "xdotool");
    }
    private static void press(String key) throws Exception { tool("key", key); }
    private static void click(int x, int y) throws Exception { tool("mousemove", "" + x, "" + y, "sleep", "0.3", "click", "1"); }

    private static void picture(String name) throws Exception {
        on(() -> ScreenshotRecorder.method_1662(minecraft().runDirectory, name + ".png", minecraft().field_0_2581, minecraft().field_0_2582, minecraft().getFramebuffer()));
    }
    private static void command(String text) throws Exception { on(() -> minecraft().player.sendChatMessage("/" + text)); }
    private static void look(int perspective) throws Exception { on(() -> minecraft().options.perspective = perspective); }
    private static void give(String item) throws Exception { command("replaceitem entity @p slot.hotbar.0 " + item); }

    private static Item item(Slot slot, String id) {
        for (Item item : Catalog.items(slot)) if (item.id.equals(id)) return item;
        return Catalog.items(slot).get(0);
    }
    private static void wear(Slot slot, String id) throws Exception { on(() -> Reka.cosmetics.set(slot, id == null ? null : item(slot, id))); }

    // ---------- The scenes

    private void knives() throws Exception {
        give("minecraft:diamond_sword");
        ticks(20);
        picture("sword");
        List<Item> knives = Catalog.items(Slot.KNIFE);
        String part = System.getProperty("rekaclient.part", "");
        if (!part.isEmpty()) knives = knives.subList(Integer.parseInt(part) * knives.size() / 3, (Integer.parseInt(part) + 1) * knives.size() / 3);
        List<Item> finishes = Catalog.items(Slot.FINISH);
        for (int i = 0; i < knives.size(); i++) {
            String name = "knife-" + knives.get(i).id;
            wear(Slot.KNIFE, knives.get(i).id);
            wear(Slot.FINISH, finishes.get(i * 7).id);
            for (int j = 0; j < 4; j++) {
                ticks(4);
                picture(name + "-out-" + j);
            }
            ticks(60);
            picture(name + "-rest");
            tool("click", "1");
            ticks(3);
            picture(name + "-slash");
            ticks(20);
            tool("keydown", "shift");
            ticks(20);
            picture(name + "-inspect");
            tool("keyup", "shift");
            ticks(20);
        }
        command("enchant @p 16 1");
        ticks(20);
        picture("knife-enchanted");
        look(2);
        ticks(5);
        picture("knife-third-person");
        look(1);
        ticks(5);
        picture("knife-back");
        look(0);
        tool("mousedown", "3");
        ticks(10);
        picture("knife-guard");
        tool("mouseup", "3");
        command("clear @p");
        for (String item : Arrays.asList("wooden_sword", "stone_sword", "iron_sword", "golden_sword", "diamond_sword", "apple", "stone 5")) command("give @p minecraft:" + item);
        command("give @p minecraft:diamond_sword 1 0 {ench:[{id:16,lvl:1}]}");
        ticks(5);
        press("e");
        ticks(20);
        picture("knife-icons");
        press("Escape");
        ticks(5);
        command("clear @p");
        ticks(20);
        picture("hand");
    }

    /** Every way to look at each knife. */
    private void inspect() throws Exception {
        give("minecraft:diamond_sword");
        wear(Slot.FINISH, "fade");
        for (Item knife : Catalog.items(Slot.KNIFE)) {
            wear(Slot.KNIFE, knife.id);
            ticks(50);
            for (int way = 0; way < (knife.id.equals("karambit") ? 5 : 4); way++) {
                tool("keydown", "shift");
                for (int i = 0; i < 4; i++) {
                    ticks(i == 0 ? 18 : 11);
                    picture("inspect-" + knife.id + "-" + way + "-" + i);
                }
                tool("keyup", "shift");
                ticks(75);
            }
        }
    }

    // Everything the knife does while the player fights, picture by picture
    private static Object hand;
    private static final List<String> clips = new java.util.ArrayList<>();
    private static float fastest;
    private static double[] before;
    private static double beforeAt;

    private static Object field(Object owner, String name) throws Exception {
        java.lang.reflect.Field field = owner.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(owner);
    }

    private static void watch() {
        try {
            String clip = field(hand, "clip").toString();
            if (clips.isEmpty() || !clips.get(clips.size() - 1).equals(clip)) clips.add(clip);
            Object shown = field(hand, "shown"), right = shown == null ? null : field(shown, "right");
            double now = Reka.time();
            double[] place = null;
            if (right != null) {
                Object fist = field(right, "fist");
                place = new double[] {((Number) field(fist, "x")).doubleValue(), ((Number) field(fist, "y")).doubleValue(), ((Number) field(fist, "z")).doubleValue()};
                if (before != null && now > beforeAt && now - beforeAt < 0.05) {
                    double way = Math.sqrt(Math.pow(place[0] - before[0], 2) + Math.pow(place[1] - before[1], 2) + Math.pow(place[2] - before[2], 2));
                    fastest = (float) Math.max(fastest, way / Math.max(now - beforeAt, 0.004));
                }
            }
            before = place;
            beforeAt = now;
        } catch (Exception problem) {
            throw new AssertionError(problem);
        }
    }

    /** Does something, and says how many times each movement began meanwhile. */
    private static void fight(String name, int takeOuts, String last, Step step) throws Exception {
        on(() -> {
            clips.clear();
            fastest = 0;
            before = null;
        });
        step.run();
        ticks(50);
        List<String> seen = get(() -> new java.util.ArrayList<>(clips));
        LogManager.getLogger("PlayTest").info("MOVE " + name + ": " + seen + ", at most " + fastest + " per second, " + MinecraftClient.getCurrentFps() + " FPS");
        check(java.util.Collections.frequency(seen, "TAKE_OUT") == takeOuts, name + ": the knife came out " + java.util.Collections.frequency(seen, "TAKE_OUT") + " times instead of " + takeOuts);
        check(seen.get(seen.size() - 1).equals(last), name + ": ends with " + seen.get(seen.size() - 1));
    }

    private void moves() throws Exception {
        Class<?> owner = Class.forName("rekaclient.legacy.FirstPerson");
        java.lang.reflect.Field field = owner.getDeclaredField("HAND");
        field.setAccessible(true);
        hand = field.get(null);
        Thread watcher = new Thread(() -> {
            try {
                while (true) {
                    on(PlayTest::watch);
                    Thread.sleep(3);
                }
            } catch (Exception end) { // The game is closed
            }
        });
        watcher.setDaemon(true);
        wear(Slot.KNIFE, "karambit");
        command("gamerule doMobSpawning false");
        command("kill @e[type=!Player]");
        command("tp @p ~ ~ ~ 0 20");
        command("summon Cow ~ ~ ~2 {NoAI:1b,Attributes:[{Name:generic.maxHealth,Base:1000}],HealF:1000f}");
        command("gamemode 0");
        ticks(10);
        watcher.start();
        fight("a sword", 1, "REST", () -> give("minecraft:diamond_sword"));
        fight("hits", 0, "REST", () -> { for (int i = 0; i < 12; i++) tool("click", "1", "sleep", "0.12"); });
        check(get(() -> minecraft().player.inventory.getMainHandStack().getDamage()) > 0, "The sword did not wear out");
        fight("one long hit", 0, "REST", () -> tool("mousedown", "1", "sleep", "1", "mouseup", "1"));
        fight("the server sends the sword again", 0, "REST", () -> command("replaceitem entity @p slot.hotbar.0 minecraft:diamond_sword 1 30"));
        command("replaceitem entity @p slot.hotbar.1 minecraft:diamond_sword");
        command("replaceitem entity @p slot.hotbar.2 minecraft:apple");
        ticks(10);
        fight("another sword", 1, "REST", () -> press("2"));
        fight("an apple", 0, "NONE", () -> press("3"));
        fight("the sword again", 1, "REST", () -> press("1"));
        fight("the guard", 0, "GUARD", () -> tool("mousedown", "3"));
        fight("hits in the guard", 0, "GUARD", () -> { for (int i = 0; i < 6; i++) tool("click", "1", "sleep", "0.1"); });
        fight("the end of the guard", 0, "REST", () -> tool("mouseup", "3"));
        fight("hits and guards", 0, "REST", () -> { for (int i = 0; i < 6; i++) tool("click", "1", "sleep", "0.08", "click", "3", "sleep", "0.08"); });
        fight("an inspection", 0, "REST", () -> { tool("keydown", "shift", "sleep", "0.5", "keyup", "shift"); ticks(100); });
        fight("a hit in an inspection", 0, "REST", () -> { tool("keydown", "shift", "sleep", "0.8", "click", "1", "sleep", "0.3", "keyup", "shift"); ticks(80); });
        fight("the views", 0, "REST", () -> { for (int i = 0; i < 3; i++) tool("key", "F5", "sleep", "0.3"); });
        fight("the inventory", 0, "REST", () -> { tool("key", "e", "sleep", "0.7", "key", "Escape"); });
        fight("a walk", 0, "REST", () -> tool("keydown", "s", "sleep", "1", "key", "space", "sleep", "1", "keyup", "s"));
    }

    /** Every cosmetic, one after the other. The game writes what the graphics card does not like. */
    private void all() throws Exception {
        look(1);
        give("minecraft:diamond_sword");
        for (Slot slot : Slot.values()) {
            if (slot == Slot.FINISH) wear(Slot.KNIFE, "karambit");
            List<Item> items = Catalog.items(slot);
            for (int i = 0; i < items.size(); i++) {
                wear(slot, items.get(i).id);
                ticks(2);
                if (i % 12 == 0) picture("all-" + slot.name().toLowerCase() + "-" + items.get(i).id);
            }
            LogManager.getLogger("PlayTest").info("ALL " + slot + ": " + items.size());
            wear(slot, null);
        }
    }

    private void pages() throws Exception {
        press("k");
        await(() -> minecraft().currentScreen instanceof MenuScreen, "The key does not open the menu");
        java.lang.reflect.Method go = null;
        for (java.lang.reflect.Method method : Reka.menu.getClass().getDeclaredMethods()) if (method.getName().equals("go")) go = method;
        go.setAccessible(true);
        final java.lang.reflect.Method method = go;
        for (Object page : go.getParameterTypes()[0].getEnumConstants()) {
            on(() -> {
                try {
                    if (page.toString().equals("OPTIONS")) {
                        java.lang.reflect.Method show = Reka.menu.getClass().getDeclaredMethod("showOptions", Module.class);
                        show.setAccessible(true);
                        show.invoke(Reka.menu, mod("Keystrokes"));
                    } else method.invoke(Reka.menu, page);
                } catch (Exception problem) {
                    throw new AssertionError(problem);
                }
            });
            pause(2500);
            picture("page-" + page.toString().toLowerCase());
        }
        on(() -> Reka.game.closeMenu());
        pause(500);
    }

    // Two games that play together: one opens its world to the other one

    private static java.nio.file.Path meeting() { return minecraft().runDirectory.toPath().toAbsolutePath().normalize().resolveSibling("meeting.txt"); }

    private void host() throws Exception {
        String port = get(() -> {
            minecraft().getServer().setOnlineMode(false); // The players of the test have no account
            return minecraft().getServer().method_3763(LevelInfo.GameMode.field_9215, true);
        });
        command("gamerule doMobSpawning false");
        command("tp @p 0 4 0 0 0");
        command("setworldspawn 0 4 3");
        Files.write(meeting(), port.getBytes(StandardCharsets.UTF_8));
        long end = System.currentTimeMillis() + 90000;
        while (get(() -> minecraft().world.field_9228.size()) < 2) {
            check(System.currentTimeMillis() < end, "Nobody came");
            Thread.sleep(200);
        }
        for (Slot slot : Slot.WORN) wear(slot, Catalog.items(slot).get(1).id);
        wear(Slot.KNIFE, "karambit");
        String other = get(() -> minecraft().world.field_9228.stream().filter(player -> player != minecraft().player).findFirst().get().getGameProfile().getName());
        command("tp " + other + " 0 4 4 180 0");
        command("give " + other + " diamond_sword");
        command("replaceitem entity " + other + " slot.armor.chest diamond_chestplate");
        give("minecraft:diamond_sword");
        ticks(60);
        picture("other-usual");
        on(() -> Reka.cosmetics.onEveryone = true);
        ticks(20);
        picture("other-worn");
        tool("keydown", "Tab");
        ticks(10);
        picture("other-list");
        tool("keyup", "Tab");
        ticks(100);
        picture("other-chat");
        Files.delete(meeting());
        ticks(60);
    }

    private void guest() throws Exception {
        while (!Files.exists(meeting()) || Files.size(meeting()) == 0) Thread.sleep(200);
        int port = Integer.parseInt(new String(Files.readAllBytes(meeting()), StandardCharsets.UTF_8).trim());
        on(() -> {
            minecraft().options.pauseOnLostFocus = false;
            minecraft().setScreen(new net.minecraft.client.gui.screen.ConnectScreen(minecraft().currentScreen, minecraft(), "127.0.0.1", port));
        });
        long end = System.currentTimeMillis() + 60000;
        while (minecraft().player == null || minecraft().currentScreen != null) {
            check(System.currentTimeMillis() < end, "Could not join: " + minecraft().currentScreen);
            Thread.sleep(100);
        }
        wear(Slot.KNIFE, "butterfly");
        ticks(80);
        picture("guest-usual");
        on(() -> minecraft().player.sendChatMessage("gg, well played"));
        for (int i = 0; i < 20 && Files.exists(meeting()); i++) {
            tool("click", "1", "sleep", "0.3");
            if (i == 8) picture("guest-hits");
        }
        picture("guest-end");
        for (long stop = System.currentTimeMillis() + 40000; Files.exists(meeting()) && System.currentTimeMillis() < stop; ) Thread.sleep(200);
        end = System.currentTimeMillis() + 40000;
        while (minecraft().player != null && System.currentTimeMillis() < end) Thread.sleep(200); // The host leaves
        pause(1000);
        picture("guest-left");
    }

    private void worn() throws Exception {
        look(1);
        for (Slot slot : Slot.WORN) wear(slot, Catalog.items(slot).get(Catalog.items(slot).size() / 2).id);
        wear(Slot.KNIFE, "karambit");
        give("minecraft:diamond_sword");
        ticks(20);
        picture("worn-back");
        look(2);
        ticks(5);
        picture("worn-front");
        tool("keydown", "shift");
        ticks(10);
        picture("worn-sneak");
        look(1);
        ticks(5);
        picture("worn-sneak-back");
        tool("keyup", "shift");
        tool("keydown", "ctrl", "keydown", "w");
        ticks(30);
        picture("worn-run");
        tool("keyup", "w", "keyup", "ctrl");
        ticks(20);
        look(0);
        press("e");
        pause(1500);
        picture("worn-inventory");
        press("Escape");
        pause(500);
    }

    private void menu() throws Exception {
        press("k");
        await(() -> minecraft().currentScreen instanceof MenuScreen, "The key does not open the menu");
        pause(1500);
        picture("menu");
        press("Escape");
        await(() -> minecraft().currentScreen == null, "The menu does not close");
        pause(800);
        picture("menu-closed");

        // What moves: a few pictures in a row, on the way in, from one page to the next one, and on the way out
        on(() -> Reka.key(Reka.mods.menu.open.key, true));
        row("in");
        click(640, 420); // MODS
        row("mods");
        click(240, 180); // Cosmetics
        row("cosmetics");
        pause(1000);
        on(() -> Reka.game.closeMenu());
        row("out");
        pause(800);

        // Another screen, while ours is still going away
        on(() -> Reka.key(Reka.mods.menu.open.key, true));
        pause(1000);
        on(() -> {
            Reka.game.closeMenu();
            minecraft().setScreen(new net.minecraft.client.gui.screen.ingame.InventoryScreen(minecraft().player));
        });
        row("inventory");
        press("Escape");
        pause(500);
    }
    private static void row(String name) throws Exception { for (int i = 0; i < 6; i++) picture("row-" + name + "-" + i); }

    /** What is chosen in the launcher while the game is open. */
    private void launcher() throws Exception {
        on(() -> write(Reka.cosmetics.toText().replaceAll("knife_size:.*", "knife_size:175").replaceAll("fewer_particles:.*", "fewer_particles:1") + "knife:karambit\nhat:samurai\n"));
        give("minecraft:diamond_sword");
        ticks(60);
        check(get(() -> Reka.cosmetics.knifeSize == 175 && Reka.cosmetics.fewerParticles && Reka.cosmetics.get(Slot.HAT) != null), "The choice of the launcher did not arrive");
        picture("launcher-size");
        check(get(() -> particle(ParticleType.field_0_5861)) == null, "The smoke stays");
        check(get(() -> particle(ParticleType.field_0_5859)) != null, "The hits do not stay");
        check(Display.getTitle().startsWith("RekaClient 1.8.9"), "The launcher cannot find this window: " + Display.getTitle());
    }

    private static Object particle(ParticleType type) { return minecraft().particleManager.addParticle(type.method_0_4942(), minecraft().player.x, minecraft().player.y, minecraft().player.z, 0, 0, 0); }

    private static void write(String text) {
        try {
            Files.createDirectories(Reka.game.folder());
            Files.write(Reka.game.folder().resolve("cosmetics.txt"), text.getBytes(StandardCharsets.UTF_8));
        } catch (IOException problem) {
            throw new AssertionError(problem);
        }
    }

    private static Module mod(String name) { return Reka.mods.find(name); }

    private interface Step { void run() throws Exception; }

    /** One mod alone, with one of its options changed when there is one. */
    private static void show(String name, String more, Runnable before, Step then) throws Exception {
        on(() -> {
            mod(name).turn(true);
            before.run();
        });
        ticks(15);
        then.run();
        picture("mod-" + name.toLowerCase().replace(' ', '-') + more);
        on(() -> {
            mod(name).turn(false);
            mod(name).reset();
        });
    }
    private static void show(String name) throws Exception { show(name, "", () -> {}, () -> {}); }

    /** The dark game with its purple sky, from everywhere. */
    // The animations, one moment after the other: the clock of the client only moves when we say so

    private static long stopped;

    private static void stopClock(boolean stops) throws Exception {
        java.lang.reflect.Field clock = Reka.class.getDeclaredField("clock");
        clock.setAccessible(true);
        stopped = System.nanoTime();
        on(() -> {
            try {
                clock.set(null, stops ? (java.util.function.LongSupplier) () -> stopped : (java.util.function.LongSupplier) System::nanoTime);
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        });
    }

    private static void later(double seconds) throws Exception {
        for (double left = seconds; left > 1e-6; left -= 0.05) {
            double step = Math.min(left, 0.05);
            on(() -> stopped += (long) (step * 1e9));
            on(() -> {}); // One picture later
        }
    }

    private static void film(String name, int count, double step) throws Exception {
        for (int i = 0; i < count; i++) {
            picture(name + "-" + (char) ('a' + i));
            later(step);
        }
    }

    private static net.minecraft.client.network.OtherClientPlayerEntity someone(int id, double far) throws Exception {
        return get(() -> {
            net.minecraft.client.network.OtherClientPlayerEntity player = new net.minecraft.client.network.OtherClientPlayerEntity(minecraft().world, new com.mojang.authlib.GameProfile(new java.util.UUID(5, id), "Steve"));
            player.setPosition(minecraft().player.x, minecraft().player.y, minecraft().player.z + far);
            player.prevX = player.lastRenderX = player.x;
            player.prevY = player.lastRenderY = player.y;
            player.prevZ = player.lastRenderZ = player.z;
            player.bodyYaw = player.prevBodyYaw = player.headYaw = player.prevHeadYaw = player.yaw = player.prevYaw = 180;
            player.inventory.field_7548[2] = new net.minecraft.item.ItemStack(net.minecraft.item.Items.field_8058);
            minecraft().world.addEntity(id, player);
            return player;
        });
    }

    private void life() throws Exception {
        command("gamerule doMobSpawning false");
        command("gamerule doDaylightCycle false");
        command("time set 6000");
        command("tp @p ~ ~ ~ 0 5");
        command("fill ~-6 ~ ~12 ~6 ~6 ~12 minecraft:planks");
        give("minecraft:diamond_sword");
        ticks(20);
        stopClock(true);
        String[][] all = {{"butterfly", "fade"}, {"karambit", "amethyst"}, {"m9", "galaxy"}};
        for (String[] each : all) {
            wear(Slot.KNIFE, each[0]);
            wear(Slot.FINISH, each[1]);
            ticks(3);
            later(3);
            tool("click", "1");
            ticks(2);
            film("trail-" + each[0], 9, 0.045);
            later(1);
        }
        on(() -> Reka.cosmetics.holdsLikeCs = false);
        ticks(2);
        tool("click", "1");
        ticks(2);
        film("trail-plain", 9, 0.045);
        on(() -> Reka.cosmetics.holdsLikeCs = true);
        later(1);

        for (String kind : Arrays.asList("Spider", "Sheep", "Creeper")) {
            command("summon " + kind + " ~ ~ ~2.6 {NoAI:1b,HealF:1f,Rotation:[180f,0f]}");
            ticks(10);
            on(() -> minecraft().field_0_2593.method_0_2846());
            if (kind.equals("Spider")) command("tp @p ~ ~ ~ 0 25");
            ticks(3);
            picture(kind);
            tool("click", "1");
            ticks(14);
            film(kind, 9, 0.17);
            later(1);
            command("kill @e[type=!Player]");
            command("tp @p ~ ~ ~ 0 5");
        }

        net.minecraft.client.network.OtherClientPlayerEntity steve = someone(-77, 3);
        ticks(3);
        picture("player");
        on(() -> Reka.attack(new rekaclient.game.Game.Hit(-77, 3, true)));
        on(() -> steve.setHealth(0));
        ticks(3);
        check(get(() -> Reka.mods.animations.hides(-77)), "The player who was eliminated is still there");
        film("player", 14, 0.11);
        on(() -> minecraft().world.method_2945(-77));
        ticks(3);
        check(!get(() -> Reka.mods.animations.hides(-77)), "It still hides someone who is gone");

        on(() -> mod("Keystrokes").turn(true));
        on(() -> {
            minecraft().field_0_2593.method_0_2846();
            Reka.notify("Zoom is on");
        });
        tool("keydown", "w", "mousedown", "1");
        ticks(3);
        film("keys", 6, 0.06);
        tool("keyup", "w", "mouseup", "1");
        ticks(2);
        film("keys-up", 4, 0.06);
        press("k");
        ticks(5);
        film("menu", 16, 0.1);
        press("Escape");
        ticks(5);
        cost();
        stopClock(false);
        ticks(20);
        picture("life-end");
    }

    /** What an elimination costs to the thread of the game, without the graphics card. */
    private static void cost() throws Exception {
        someone(-78, 3);
        ticks(3);
        on(() -> {
            long shape = 0, start;
            rekaclient.game.Game.Living living = Reka.game.living(-78);
            for (int i = 0; i < 300; i++) {
                start = System.nanoTime();
                rekaclient.game.Body body = living.body();
                new rekaclient.mods.Shards(body, 0);
                if (i >= 200) shape += System.nanoTime() - start;
            }
            LogManager.getLogger("PlayTest").info(String.format(java.util.Locale.ROOT, "COST of one elimination: %.3f ms once", shape / 100 / 1e6));
        });
        on(() -> Reka.attack(new rekaclient.game.Game.Hit(-78, 3, true)));
        on(() -> ((net.minecraft.entity.LivingEntity) minecraft().world.getEntityById(-78)).setHealth(0));
        ticks(3);
        for (double at : new double[]{0.2, 0.4, 0.4}) {
            later(at);
            on(() -> {
                int[] corners = new int[1];
                rekaclient.cosmetics.Painter sink = new rekaclient.cosmetics.Painter() {
                    @Override public void draw(rekaclient.cosmetics.Texture texture, boolean glows, boolean canGlint, Shape shape) {}
                    @Override public void paint(Object picture, boolean isSolid, Paint shape) { shape.emit((x, y, z, u, v, color) -> corners[0]++); }
                };
                long all = 0;
                for (int i = 0; i < 600; i++) {
                    corners[0] = 0;
                    long start = System.nanoTime();
                    Reka.mods.animations.drawFallen(body -> sink);
                    if (i >= 400) all += System.nanoTime() - start;
                }
                LogManager.getLogger("PlayTest").info(String.format(java.util.Locale.ROOT, "COST of its picture: %.3f ms, %d corners", all / 200 / 1e6, corners[0]));
            });
        }
    }

    /** How many pictures per second, with and without the animations, always in the same conditions. */
    private void speed() throws Exception {
        command("gamerule doMobSpawning false");
        command("tp @p ~ ~ ~ 0 5");
        give("minecraft:diamond_sword");
        wear(Slot.KNIFE, "butterfly");
        wear(Slot.FINISH, "fade");
        on(() -> {
            minecraft().options.maxFps = 260;
            mod("Keystrokes").turn(true);
        });
        ticks(80);
        StringBuilder result = new StringBuilder();
        for (int scene = 0; scene < 3; scene++) {
            double[] time = new double[2];
            int[] pictures = new int[2];
            for (int turn = 0; turn < 10; turn++) {
                boolean isOn = (turn + turn / 2) % 2 == 0; // on, off, off, on: the computer may become slower little by little
                int which = isOn ? 0 : 1, kind = scene;
                on(() -> Reka.mods.animations.turn(isOn));
                double start = Reka.time(), last = 0;
                while (Reka.time() - start < 2.2) {
                    double now = Reka.time() - start;
                    if (kind > 0 && now - last > (kind == 1 ? 0.37 : 0.7)) {
                        last = now;
                        on(() -> {
                            if (kind == 1) minecraft().player.swingHand();
                            else kill(isOn);
                        });
                    } else {
                        on(() -> {});
                    }
                    pictures[which]++;
                }
                time[which] += Reka.time() - start;
            }
            result.append(new String[]{"nothing", "slashes", "eliminations"}[scene]).append(String.format(java.util.Locale.ROOT, ": %.1f with, %.1f without; ", pictures[0] / time[0], pictures[1] / time[1]));
        }
        LogManager.getLogger("PlayTest").info("SPEED " + result);
    }

    private static int next = -1000;
    private static void kill(boolean breaks) {
        net.minecraft.client.network.OtherClientPlayerEntity player = new net.minecraft.client.network.OtherClientPlayerEntity(minecraft().world, new com.mojang.authlib.GameProfile(new java.util.UUID(5, next), "Steve"));
        player.setPosition(minecraft().player.x, minecraft().player.y, minecraft().player.z + 4);
        int id = next--;
        minecraft().world.addEntity(id, player);
        Reka.attack(new rekaclient.game.Game.Hit(id, 3, true));
        player.setHealth(0);
    }

    private void mood() throws Exception {
        command("gamerule doMobSpawning false");
        command("tp @p ~ ~ ~ 0 0");
        command("fill ~-6 ~ ~12 ~-2 ~5 ~12 minecraft:planks");
        command("setblock ~2 ~ ~4 minecraft:torch");
        command("summon Cow ~2 ~ ~6 {NoAI:1b}");
        give("minecraft:diamond_sword");
        wear(Slot.KNIFE, "karambit");
        ticks(80);
        picture("mood-before");
        on(() -> mod("Purple Night").turn(true));
        for (int i = 0; i < 4; i++) {
            ticks(4);
            picture("mood-comes-" + i);
        }
        ticks(20);
        picture("mood");
        tool("click", "1");
        ticks(3);
        picture("mood-slash");
        wear(Slot.KNIFE, "butterfly");
        ticks(5);
        picture("mood-out");
        command("enchant @p 16 1");
        ticks(60);
        picture("mood-enchanted");
        look(1);
        ticks(5);
        picture("mood-back");
        look(2);
        ticks(5);
        picture("mood-front");
        look(0);
        command("tp @p ~ ~ ~ 0 -35");
        ticks(5);
        picture("mood-sky");
        command("time set 13000");
        command("tp @p ~ ~ ~ 90 -5");
        ticks(40);
        picture("mood-sunset");
        command("time set 18000");
        ticks(10);
        picture("mood-night");
        command("time set 6000");
        press("e");
        pause(1500);
        picture("mood-inventory");
        press("Escape");
        on(() -> {
            for (String name : Arrays.asList("Motion Blur", "Depth Of Field", "Saturation")) mod(name).turn(true);
        });
        ticks(20);
        picture("mood-filters");
        on(() -> {
            for (String name : Arrays.asList("Motion Blur", "Depth Of Field", "Saturation", "Purple Night")) mod(name).turn(false);
        });
        ticks(30);
        picture("mood-after");
    }

    /** The mods that change the world. */
    private void looks() throws Exception {
        on(() -> Reka.mods.all().forEach(module -> module.turn(false)));
        command("gamerule doMobSpawning false");
        command("tp @p ~ ~ ~ 0 20");
        ticks(5);
        command("setblock ~1 ~ ~3 minecraft:chest");
        command("setblock ~-1 ~ ~2 minecraft:grass");
        command("fill ~-6 ~ ~12 ~6 ~5 ~12 minecraft:planks");
        command("summon Cow ~2 ~ ~6 {NoAI:1b,CustomName:\"Cow\",CustomNameVisible:1b}");
        command("summon PrimedTnt ~-3 ~ ~6 {Fuse:127b}");
        command("summon Item ~0.5 ~1 ~2 {Item:{id:diamond_sword,Count:1,tag:{ench:[{id:16,lvl:1}]}}}");
        command("summon Item ~0 ~1 ~2.5 {Item:{id:stone,Count:5}}");
        ticks(30);
        picture("mod-none");
        for (String name : Arrays.asList("TNT Timer", "Block Outline", "Hitbox", "Chunk Border", "Item Physics", "Fog Color")) show(name);
        show("Glint Color", "", () -> Reka.mods.glint.color.argb = 0xff00ff40, () -> {});
        show("Hurt Color", "", () -> Reka.mods.hurt.color.argb = 0xd000ff40, () -> {
            command("effect @e[type=Cow] minecraft:instant_damage 1 0");
            ticks(3);
        });
        show("Weather Changer");
        show("Weather Changer", "-snow", () -> Reka.mods.weather.isSnow.isOn = true, () -> {});
        show("Time Changer");
        command("time set 18000");
        ticks(10);
        picture("mod-night");
        show("Fullbright");
        show("Time Changer", "-night", () -> {}, () -> {});
        command("time set 6000");
        show("Saturation", "", () -> Reka.mods.saturation.intensity.value = 0, () -> {});
        show("Deepfry");
        show("Depth Of Field", "", () -> Reka.mods.depth.strength.value = 2, () -> {});
        show("Motion Blur", "", () -> Reka.mods.find("Motion Blur").reset(), () -> {
            on(() -> minecraft().player.method_5872(300, 0));
            pause(60);
        });
        on(() -> minecraft().player.method_5872(-300, 0));
        on(() -> Reka.mods.rendering.turn(false));
        show("Render Option", "-sky", () -> Reka.mods.rendering.sky.isOn = false, () -> {});
        show("Render Option", "-entities", () -> Reka.mods.rendering.entities.isOn = false, () -> {});
        show("Render Option", "-block-entities", () -> Reka.mods.rendering.blockEntities.isOn = false, () -> {});
        show("Render Option", "-terrain", () -> Reka.mods.rendering.terrain.isOn = false, () -> {});
        show("Render Option", "-hud", () -> Reka.mods.rendering.hud.isOn = false, () -> {});
        give("minecraft:diamond_sword");
        ticks(20);
        tool("mousedown", "3");
        ticks(5);
        picture("mod-block-hit-usual");
        show("Block Hit", "", () -> {}, () -> {
            tool("click", "1");
            ticks(3);
        });
        tool("mouseup", "3");
        show("View Model", "", () -> Reka.mods.viewModel.turnZ.value = 45, () -> {});
        show("Upside Down");
        look(2);
        show("Nametag", "", () -> Reka.mods.nametag.text.argb = 0xffff60ff, () -> {});
        look(0);
        command("kill @e[type=!Player]");
    }

    /** The mods that change the interface of the game. */
    private void parts() throws Exception {
        on(() -> Reka.mods.all().forEach(module -> module.turn(false)));
        command("gamemode 0");
        command("scoreboard objectives add points dummy My Server");
        command("scoreboard players set Player0 points 12");
        command("scoreboard players set Someone points 5");
        command("scoreboard objectives setdisplay sidebar points");
        command("effect @p minecraft:speed 100 1");
        command("summon WitherBoss ~ ~4 ~14 {NoAI:1b}");
        command("title @p times 0 600 0");
        command("title @p subtitle {text:\"And below\"}");
        command("title @p title {text:\"Title\"}");
        for (int i = 0; i < 3; i++) command("say Hello");
        ticks(10);
        picture("parts-usual");
        on(() -> {
            for (rekaclient.mods.Part part : Arrays.asList(Reka.mods.scoreboard, Reka.mods.chat, Reka.mods.hotbarPart, Reka.mods.bossBar, Reka.mods.title)) {
                part.turn(true);
                part.scale.value = 0.7f;
            }
            Canvas canvas = new Canvas();
            canvas.begin(null, Reka.game.width, Reka.game.height);
            Reka.mods.scoreboard.moveTo(20, 300, canvas);
            Reka.mods.chat.moveTo(600, 20, canvas);
            Reka.mods.hotbarPart.moveTo(20, 600, canvas);
            Reka.mods.bossBar.moveTo(20, 200, canvas);
            Reka.mods.title.moveTo(800, 500, canvas);
            for (String name : Arrays.asList("Compact Chat", "Clear Chat", "Nick", "PotionHUD", "Custom Crosshair", "Tab List", "Animations")) mod(name).turn(true);
        });
        for (int i = 0; i < 3; i++) command("say Hello again");
        command("tellraw @p {text:\"This is \",extra:[{selector:\"@p\",color:gold},{text:\", hello\"}]}");
        ticks(10);
        tool("keydown", "Tab");
        ticks(5);
        picture("parts-moved");
        tool("keyup", "Tab");
        press("e");
        ticks(10);
        picture("parts-inventory");
        press("Escape");
        pause(300);
        on(() -> minecraft().setScreen(new GameMenuScreen()));
        pause(500);
        picture("parts-pause");
        on(() -> {
            minecraft().setScreen(null);
            Reka.mods.all().forEach(module -> module.turn(false));
        });
        command("gamemode 1");
    }

    private void mods() throws Exception {
        command("effect @p minecraft:speed 100 1");
        on(() -> Reka.mods.all().forEach(module -> module.turn(true)));
        ticks(40);
        picture("mods-all");
        on(() -> Reka.mods.all().forEach(module -> module.turn(false)));
        ticks(5);
        picture("mods-none");
    }

    /** The keys of the mods, held as a player does. */
    private void keys() throws Exception {
        on(() -> Reka.mods.all().forEach(module -> module.turn(false)));
        on(() -> {
            mod("Zoom").turn(true);
            mod("FreeLook").turn(true);
        });
        ticks(5);
        picture("keys-usual");
        tool("keydown", "c");
        ticks(20);
        picture("keys-zoom");
        tool("click", "4", "click", "4", "click", "4");
        ticks(20);
        picture("keys-zoom-more");
        tool("keyup", "c");
        ticks(20);
        float yaw = get(() -> minecraft().player.yaw);
        tool("keydown", "alt");
        ticks(5);
        for (int i = 0; i < 6; i++) tool("mousemove_relative", "60", "0");
        ticks(10);
        picture("keys-free-look");
        check(Math.abs(get(() -> minecraft().player.yaw) - yaw) < 0.1, "The player turned");
        tool("keyup", "alt");
        ticks(5);
        picture("keys-after");
        for (int i = 0; i < 6; i++) tool("mousemove_relative", "60", "0");
        ticks(5);
        check(Math.abs(get(() -> minecraft().player.yaw) - yaw) > 1, "The player does not turn any more");
        press("t");
        pause(500);
        tool("type", "hello /=");
        pause(500);
        picture("keys-chat");
        press("Return");
        pause(500);
        picture("keys-said");
    }
}
