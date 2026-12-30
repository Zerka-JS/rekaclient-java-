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
        if (scenes.contains("worn")) worn();
        if (scenes.contains("menu")) menu();
        if (scenes.contains("launcher")) launcher();
        if (scenes.contains("mods")) mods();
        if (scenes.contains("looks")) looks();
        if (scenes.contains("parts")) parts();
        if (scenes.contains("play")) keys();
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
    }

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
