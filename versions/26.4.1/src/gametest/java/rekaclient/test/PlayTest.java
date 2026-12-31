package rekaclient.test;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.LongSupplier;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import rekaclient.Reka;
import rekaclient.cosmetics.Catalog;
import rekaclient.cosmetics.Item;
import rekaclient.cosmetics.Painter;
import rekaclient.cosmetics.Slot;
import rekaclient.cosmetics.Texture;
import rekaclient.draw.Canvas;
import rekaclient.game.Game;
import rekaclient.mods.Shards;
import rekaclient.module.Module;

/** Plays the real game by itself and takes pictures. The scenes can be chosen with -Prekaclient.scenes=knives,worn. */
public final class PlayTest implements FabricClientGameTest {
    private ClientGameTestContext game;
    private TestSingleplayerContext world;

    @Override public void runTest(ClientGameTestContext game) {
        this.game = game;
        String chosen = System.getProperty("rekaclient.scenes", "");
        List<String> scenes = chosen.isEmpty() ? List.of("knives", "worn", "menu", "mods", "looks", "parts", "launcher") : Arrays.asList(chosen.split(","));
        game.getInput().resizeWindow(1280, 720);
        game.takeScreenshot("title");
        try (TestSingleplayerContext world = game.worldBuilder().setUseConsistentSettings(true).create()) {
            this.world = world;
            command("time set noon");
            command("gamemode creative @a");
            game.waitTicks(40);
            if (scenes.contains("knives")) knives();
            if (scenes.contains("inspect")) inspect();
            if (scenes.contains("worn")) worn();
            if (scenes.contains("menu")) menu();
            if (scenes.contains("launcher")) launcher();
            if (scenes.contains("mods")) mods();
            if (scenes.contains("looks")) looks();
            if (scenes.contains("parts")) parts();
            if (scenes.contains("mood")) mood();
            if (scenes.contains("life")) life();
        }
    }

    private void command(String text) { world.getServer().runCommand(text); }
    private void look(CameraType type) { game.runOnClient(minecraft -> minecraft.options.setCameraType(type)); }

    private static Item item(Slot slot, String id) {
        for (Item item : Catalog.items(slot)) if (item.id.equals(id)) return item;
        return Catalog.items(slot).get(0);
    }

    private void wear(Slot slot, String id) { game.runOnClient(minecraft -> Reka.cosmetics.set(slot, id == null ? null : item(slot, id))); }

    private void knives() {
        command("item replace entity @a weapon.mainhand with diamond_sword");
        game.waitTicks(20);
        game.takeScreenshot("sword");
        List<Item> knives = game.computeOnClient(minecraft -> Catalog.items(Slot.KNIFE)), finishes = game.computeOnClient(minecraft -> Catalog.items(Slot.FINISH));
        for (int i = 0; i < knives.size(); i++) {
            wear(Slot.KNIFE, knives.get(i).id);
            wear(Slot.FINISH, finishes.get(i * 7).id);
            for (int j = 0; j < 4; j++) {
                game.waitTicks(4);
                game.takeScreenshot("knife-" + knives.get(i).id + "-out-" + j);
            }
            game.waitTicks(60);
            game.takeScreenshot("knife-" + knives.get(i).id + "-rest");
            game.getInput().pressMouse(1);
            game.waitTicks(3);
            game.takeScreenshot("knife-" + knives.get(i).id + "-slash");
            game.waitTicks(20);
            game.getInput().holdKey(options -> options.keyShift);
            game.waitTicks(20);
            game.takeScreenshot("knife-" + knives.get(i).id + "-inspect");
            game.getInput().releaseKey(options -> options.keyShift);
            game.waitTicks(20);
        }
        command("enchant @a sharpness");
        game.waitTicks(20);
        game.takeScreenshot("knife-enchanted");
        look(CameraType.THIRD_PERSON_FRONT);
        game.waitTicks(5);
        game.takeScreenshot("knife-third-person");
        look(CameraType.FIRST_PERSON);
        command("item replace entity @a weapon.offhand with shield");
        game.waitTicks(20);
        game.takeScreenshot("knife-shield");
        command("clear @a");
        for (String item : List.of("wooden_sword", "stone_sword", "copper_sword", "iron_sword", "golden_sword", "diamond_sword", "netherite_sword[enchantments={sharpness:1}]", "apple")) command("give @a " + item);
        game.getInput().pressKey(options -> options.keyInventory);
        game.waitTicks(15);
        game.takeScreenshot("knife-icons");
        game.runOnClient(minecraft -> minecraft.gui.setScreen(null));
        command("clear @a");
        game.waitTicks(20);
        game.takeScreenshot("hand");
    }

    /** Every way to look at each knife. */
    private void inspect() {
        command("item replace entity @a weapon.mainhand with diamond_sword");
        wear(Slot.FINISH, "fade");
        for (Item knife : game.computeOnClient(minecraft -> Catalog.items(Slot.KNIFE))) {
            wear(Slot.KNIFE, knife.id);
            game.waitTicks(50);
            for (int way = 0; way < (knife.id.equals("karambit") ? 5 : 4); way++) {
                game.getInput().holdKey(options -> options.keyShift);
                for (int i = 0; i < 4; i++) {
                    game.waitTicks(i == 0 ? 18 : 11);
                    game.takeScreenshot("inspect-" + knife.id + "-" + way + "-" + i);
                }
                game.getInput().releaseKey(options -> options.keyShift);
                game.waitTicks(75);
            }
        }
    }

    private void worn() {
        look(CameraType.THIRD_PERSON_BACK);
        for (Slot slot : Slot.WORN) {
            List<Item> items = game.computeOnClient(minecraft -> Catalog.items(slot));
            wear(slot, items.get(items.size() / 2).id);
        }
        game.waitTicks(20);
        game.takeScreenshot("worn-back");
        look(CameraType.THIRD_PERSON_FRONT);
        game.waitTicks(5);
        game.takeScreenshot("worn-front");
        game.getInput().holdKey(options -> options.keyShift);
        game.waitTicks(10);
        game.takeScreenshot("worn-sneak");
        game.getInput().releaseKey(options -> options.keyShift);
        look(CameraType.THIRD_PERSON_BACK);
        game.runOnClient(minecraft -> minecraft.options.keySprint.setDown(true));
        game.getInput().holdKey(options -> options.keyUp);
        game.waitTicks(30);
        game.takeScreenshot("worn-run");
        game.getInput().releaseKey(options -> options.keyUp);
        look(CameraType.FIRST_PERSON);
    }

    private void menu() {
        game.runOnClient(minecraft -> Reka.key(Reka.mods.menu.open.key, true));
        game.waitTicks(20);
        game.takeScreenshot("menu");
        game.runOnClient(minecraft -> Reka.game.closeMenu());
        row("out");
        game.waitTicks(20);
        game.takeScreenshot("menu-closed");

        game.runOnClient(minecraft -> Reka.key(Reka.mods.menu.open.key, true));
        row("in");
        page("MODS");
        row("mods");
        for (String name : List.of("COSMETICS", "CONFIGS", "OPTIONS", "EDIT")) {
            page(name);
            game.waitTicks(name.equals("COSMETICS") ? 60 : 20);
            game.takeScreenshot("page-" + name.toLowerCase());
        }
        page("HOME");
        game.waitTicks(20);
        // Another screen with a blur of its own, while ours is still going away
        game.runOnClient(minecraft -> {
            Reka.game.closeMenu();
            minecraft.gui.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(minecraft.player));
        });
        row("inventory");
        game.runOnClient(minecraft -> minecraft.gui.setScreen(null));
        game.waitTicks(20);
    }

    private void row(String name) { for (int i = 0; i < 4; i++) game.takeScreenshot("row-" + name + "-" + i); }

    private void page(String name) {
        game.runOnClient(minecraft -> {
            try {
                Class<?> menu = Reka.menu.getClass();
                if (name.equals("OPTIONS")) {
                    var show = menu.getDeclaredMethod("showOptions", rekaclient.module.Module.class);
                    show.setAccessible(true);
                    show.invoke(Reka.menu, Reka.mods.find("Keystrokes"));
                } else for (var go : menu.getDeclaredMethods()) if (go.getName().equals("go")) {
                    go.setAccessible(true);
                    for (Object page : go.getParameterTypes()[0].getEnumConstants()) if (page.toString().equals(name)) go.invoke(Reka.menu, page);
                }
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
        });
    }

    /** What is chosen in the launcher while the game is open. */
    private void launcher() {
        game.runOnClient(minecraft -> {
            write(Reka.cosmetics.toText().replaceAll("knife_size:.*", "knife_size:175").replaceAll("fewer_particles:.*", "fewer_particles:1") + "knife:karambit\nhat:samurai\n");
        });
        command("item replace entity @a weapon.mainhand with diamond_sword");
        game.waitTicks(60);
        if (!game.computeOnClient(minecraft -> Reka.cosmetics.knifeSize == 175 && Reka.cosmetics.fewerParticles && Reka.cosmetics.get(Slot.HAT) != null)) throw new AssertionError("The choice of the launcher did not arrive");
        game.takeScreenshot("launcher-size");
        game.runOnClient(minecraft -> {
            var at = minecraft.player.position();
            if (minecraft.particleEngine.createParticle(net.minecraft.core.particles.ParticleTypes.SMOKE, at.x, at.y, at.z, 0, 0, 0) != null) throw new AssertionError("The smoke stays");
            if (minecraft.particleEngine.createParticle(net.minecraft.core.particles.ParticleTypes.CRIT, at.x, at.y, at.z, 0, 0, 0) == null) throw new AssertionError("The hits do not stay");
            String title = org.lwjgl.sdl.SDLVideo.SDL_GetWindowTitle(minecraft.getWindow().handle());
            if (title == null || !title.startsWith("RekaClient 26.4.1")) throw new AssertionError("The launcher cannot find this window: " + title);
        });
    }

    private static void write(String text) {
        try {
            java.nio.file.Files.writeString(Reka.game.folder().resolve("cosmetics.txt"), text);
        } catch (java.io.IOException problem) {
            throw new java.io.UncheckedIOException(problem);
        }
    }

    private static Module mod(String name) { return Reka.mods.find(name); }

    /** One mod alone, with one of its options changed when there is one. */
    private void show(String name, Runnable before, Runnable then) {
        game.runOnClient(minecraft -> {
            mod(name).turn(true);
            before.run();
        });
        game.waitTicks(15);
        then.run();
        game.takeScreenshot("mod-" + name.toLowerCase().replace(' ', '-'));
        game.runOnClient(minecraft -> {
            mod(name).turn(false);
            mod(name).reset();
        });
    }

    private void show(String name) { show(name, () -> {}, () -> {}); }

    // The animations, one moment after the other: the clock of the client only moves when we say so

    private static long stopped;

    private void stopClock(boolean stops) {
        stopped = System.nanoTime();
        game.runOnClient(minecraft -> {
            try {
                var clock = Reka.class.getDeclaredField("clock");
                clock.setAccessible(true);
                clock.set(null, stops ? (LongSupplier) () -> stopped : (LongSupplier) System::nanoTime);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        });
    }

    private void later(double seconds) {
        for (double left = seconds; left > 1e-6; left -= 0.05) {
            double step = Math.min(left, 0.05);
            game.runOnClient(minecraft -> stopped += (long) (step * 1e9));
            game.waitTicks(1);
        }
    }

    private void film(String name, int count, double step) {
        for (int i = 0; i < count; i++) {
            game.takeScreenshot(name + "-" + (char) ('a' + i));
            later(step);
        }
    }

    private void someone(int id, double far) {
        game.runOnClient(minecraft -> {
            var player = new RemotePlayer(minecraft.level, new GameProfile(new UUID(5, id), "Steve"));
            player.setId(id);
            player.snapTo(minecraft.player.getX(), minecraft.player.getY(), minecraft.player.getZ() + far, 180, 0);
            player.setYHeadRot(180);
            player.setYBodyRot(180);
            player.setOldPosAndRot();
            player.yBodyRotO = player.yHeadRotO = 180;
            player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
            minecraft.level.addEntity(player);
        });
    }

    private void life() {
        command("gamerule minecraft:advance_time false");
        command("gamerule minecraft:spawn_mobs false");
        command("execute at @p run tp @p ~ ~ ~ 0 5");
        command("execute at @p run fill ~-6 ~ ~12 ~6 ~6 ~12 oak_planks");
        command("item replace entity @a weapon.mainhand with diamond_sword");
        game.waitTicks(20);
        stopClock(true);
        String[][] all = {{"butterfly", "fade"}, {"karambit", "amethyst"}, {"m9", "galaxy"}};
        for (String[] each : all) {
            wear(Slot.KNIFE, each[0]);
            wear(Slot.FINISH, each[1]);
            game.waitTicks(3);
            later(3);
            game.getInput().pressMouse(1);
            game.waitTicks(2);
            film("trail-" + each[0], 9, 0.045);
            later(1);
        }
        game.runOnClient(minecraft -> Reka.cosmetics.holdsLikeCs = false);
        game.waitTicks(2);
        game.getInput().pressMouse(1);
        game.waitTicks(2);
        film("trail-plain", 9, 0.045);
        game.runOnClient(minecraft -> Reka.cosmetics.holdsLikeCs = true);
        later(1);

        for (String kind : List.of("spider", "sheep", "creeper")) {
            command("execute at @p run summon " + kind + " ~ ~ ~2.6 {NoAI:1b,Health:1f,Rotation:[180f,0f]}");
            game.waitTicks(10);
            if (kind.equals("spider")) command("execute at @p run tp @p ~ ~ ~ 0 25");
            game.waitTicks(3);
            game.takeScreenshot(kind);
            game.getInput().pressMouse(1);
            game.waitTicks(4);
            film(kind, 9, 0.17);
            later(1);
            command("kill @e[type=!player]");
            command("execute at @p run tp @p ~ ~ ~ 0 5");
            game.waitTicks(25);
        }

        someone(-77, 3);
        game.waitTicks(3);
        game.takeScreenshot("player");
        game.runOnClient(minecraft -> {
            Reka.attack(new Game.Hit(-77, 3, true));
            ((LivingEntity) minecraft.level.getEntity(-77)).setHealth(0);
        });
        game.waitTicks(3);
        check(game.computeOnClient(minecraft -> Reka.mods.animations.hides(-77)), "The player who was eliminated is still there");
        film("player", 14, 0.11);
        game.runOnClient(minecraft -> minecraft.level.removeEntity(-77, Entity.RemovalReason.DISCARDED));
        game.waitTicks(3);
        check(!game.computeOnClient(minecraft -> Reka.mods.animations.hides(-77)), "It still hides someone who is gone");

        game.runOnClient(minecraft -> {
            mod("Keystrokes").turn(true);
            minecraft.gui.toastManager().clear();
            Reka.notify("Zoom is on");
        });
        game.getInput().holdKey(options -> options.keyUp);
        game.waitTicks(3);
        film("keys", 6, 0.06);
        game.getInput().releaseKey(options -> options.keyUp);
        game.waitTicks(2);
        film("keys-up", 4, 0.06);
        game.getInput().pressKey(InputConstants.KEY_K);
        game.waitTicks(3);
        film("menu", 16, 0.1);
        game.runOnClient(minecraft -> minecraft.gui.setScreen(null));
        game.waitTicks(5);
        cost();
        stopClock(false);
    }

    private static void check(boolean isRight, String problem) { if (!isRight) throw new AssertionError(problem); }

    /** What an elimination costs to the thread of the game, without the graphics card. */
    private void cost() {
        someone(-78, 3);
        game.waitTicks(3);
        game.runOnClient(minecraft -> {
            long shape = 0;
            Game.Living living = Reka.game.living(-78);
            for (int i = 0; i < 300; i++) {
                long start = System.nanoTime();
                new Shards(living.body(), 0);
                if (i >= 200) shape += System.nanoTime() - start;
            }
            System.out.printf(Locale.ROOT, "COST of one elimination: %.3f ms once%n", shape / 100 / 1e6);
            Reka.attack(new Game.Hit(-78, 3, true));
            ((LivingEntity) minecraft.level.getEntity(-78)).setHealth(0);
        });
        game.waitTicks(3);
        for (double at : new double[]{0.2, 0.4, 0.4}) {
            later(at);
            game.runOnClient(minecraft -> {
                int[] corners = new int[1];
                Painter sink = new Painter() {
                    @Override public void draw(Texture texture, boolean glows, boolean canGlint, Shape shape) {}
                    @Override public void paint(Object picture, boolean isSolid, Paint shape) { shape.emit((x, y, z, u, v, color) -> corners[0]++); }
                };
                long all = 0;
                for (int i = 0; i < 600; i++) {
                    corners[0] = 0;
                    long start = System.nanoTime();
                    Reka.mods.animations.drawFallen(body -> sink);
                    if (i >= 400) all += System.nanoTime() - start;
                }
                System.out.printf(Locale.ROOT, "COST of its picture: %.3f ms, %d corners%n", all / 200 / 1e6, corners[0]);
            });
        }
    }

    /** The dark game with its purple sky, from everywhere. */
    private void mood() {
        command("gamerule minecraft:advance_time false");
        command("execute at @p run tp @p ~ ~ ~ 0 0");
        command("execute at @p run fill ~-6 ~ ~12 ~-2 ~5 ~12 oak_planks");
        command("execute at @p run setblock ~2 ~ ~4 torch");
        command("execute at @p run summon cow ~2 ~ ~6 {NoAI:1b}");
        command("item replace entity @a weapon.mainhand with diamond_sword");
        wear(Slot.KNIFE, "karambit");
        game.waitTicks(80);
        game.takeScreenshot("mood-before");
        game.runOnClient(minecraft -> mod("Purple Night").turn(true));
        game.waitTicks(60);
        game.takeScreenshot("mood");
        game.getInput().pressMouse(1);
        game.waitTicks(3);
        game.takeScreenshot("mood-slash");
        wear(Slot.KNIFE, "butterfly");
        game.waitTicks(5);
        game.takeScreenshot("mood-out");
        command("enchant @a sharpness");
        game.waitTicks(60);
        game.takeScreenshot("mood-enchanted");
        look(CameraType.THIRD_PERSON_BACK);
        game.waitTicks(5);
        game.takeScreenshot("mood-back");
        look(CameraType.THIRD_PERSON_FRONT);
        game.waitTicks(5);
        game.takeScreenshot("mood-front");
        look(CameraType.FIRST_PERSON);
        command("execute at @p run tp @p ~ ~ ~ 0 -35");
        game.waitTicks(5);
        game.takeScreenshot("mood-sky");
        command("time set 13000");
        command("execute at @p run tp @p ~ ~ ~ 90 -5");
        game.waitTicks(40);
        game.takeScreenshot("mood-sunset");
        command("time set noon");
        game.getInput().pressKey(options -> options.keyInventory);
        game.waitTicks(15);
        game.takeScreenshot("mood-inventory");
        game.runOnClient(minecraft -> {
            minecraft.gui.setScreen(null);
            for (String name : List.of("Motion Blur", "Depth Of Field", "Saturation")) mod(name).turn(true);
        });
        game.waitTicks(20);
        game.takeScreenshot("mood-filters");
        game.runOnClient(minecraft -> { for (String name : List.of("Motion Blur", "Depth Of Field", "Saturation", "Purple Night")) mod(name).turn(false); });
        game.waitTicks(40);
        game.takeScreenshot("mood-after");
    }

    /** The mods that change the world. */
    private void looks() {
        game.runOnClient(minecraft -> Reka.mods.all().forEach(module -> module.turn(false)));
        command("gamerule minecraft:advance_time false");
        command("gamerule minecraft:advance_weather false");
        command("execute at @p run tp @p ~ ~ ~ 0 20");
        command("execute at @p run setblock ~1 ~ ~3 chest");
        command("execute at @p run setblock ~-1 ~ ~2 grass_block");
        command("execute at @p run fill ~-6 ~ ~12 ~6 ~5 ~12 oak_planks");
        command("execute at @p run summon cow ~2 ~ ~6 {NoAI:1b,CustomName:\"Cow\",CustomNameVisible:1b}");
        command("execute at @p run summon tnt ~-3 ~ ~6 {fuse:400}");
        command("execute at @p run summon item ~0.5 ~1 ~2 {Item:{id:\"minecraft:diamond_sword\",components:{\"minecraft:enchantments\":{\"minecraft:sharpness\":1}}},PickupDelay:32767}");
        command("execute at @p run summon item ~0 ~1 ~2.5 {Item:{id:\"minecraft:stone\",count:5},PickupDelay:32767}");
        game.waitTicks(30);
        game.takeScreenshot("mod-none");
        show("Block Outline", () -> {}, () -> {});
        show("Hitbox");
        show("Chunk Border");
        show("TNT Timer");
        show("Item Physics");
        show("Fog Color");
        show("Glint Color", () -> Reka.mods.glint.color.argb = 0xff00ff40, () -> {});
        show("Hurt Color", () -> Reka.mods.hurt.color.argb = 0xd000ff40, () -> {
            command("damage @e[type=cow,limit=1] 1");
            game.waitTicks(3);
        });
        show("Weather Changer");
        show("Weather Changer", () -> Reka.mods.weather.isSnow.isOn = true, () -> {});
        show("Time Changer");
        command("time set midnight");
        game.waitTicks(10);
        game.takeScreenshot("mod-night");
        show("Fullbright");
        show("Time Changer");
        command("time set noon");
        show("Saturation", () -> Reka.mods.saturation.intensity.value = 0, () -> {});
        show("Deepfry");
        show("Depth Of Field", () -> Reka.mods.depth.strength.value = 2, () -> {});
        show("Motion Blur", () -> {}, () -> {
            game.runOnClient(minecraft -> minecraft.player.turn(300, 0));
            game.waitTick();
        });
        game.runOnClient(minecraft -> minecraft.player.turn(-300, 0));
        for (var option : game.computeOnClient(minecraft -> List.of(Reka.mods.rendering.sky, Reka.mods.rendering.entities, Reka.mods.rendering.blockEntities, Reka.mods.rendering.terrain)))
            show("Render Option", () -> option.isOn = false, () -> {});
        command("item replace entity @a weapon.mainhand with diamond_sword");
        game.waitTicks(20);
        show("Block Hit", () -> {}, () -> {
            game.getInput().holdKey(options -> options.keyUse);
            game.waitTicks(5);
        });
        game.getInput().releaseKey(options -> options.keyUse);
        command("item replace entity @a weapon.mainhand with diamond_sword[blocks_attacks={}]"); // The same, done by the game
        game.waitTicks(20);
        game.getInput().holdKey(options -> options.keyUse);
        game.waitTicks(5);
        game.takeScreenshot("mod-block-hit-usual");
        game.getInput().releaseKey(options -> options.keyUse);
        show("View Model", () -> Reka.mods.viewModel.turnZ.value = 45, () -> {});
        look(CameraType.THIRD_PERSON_FRONT);
        show("Nametag", () -> Reka.mods.nametag.text.argb = 0xffff60ff, () -> {});
        look(CameraType.FIRST_PERSON);
        command("kill @e[type=!player]");
    }

    /** The mods that change the interface of the game. */
    private void parts() {
        game.runOnClient(minecraft -> Reka.mods.all().forEach(module -> module.turn(false)));
        command("gamemode survival @a");
        command("scoreboard objectives add points dummy \"My Server\"");
        command("scoreboard players set Player0 points 12");
        command("scoreboard players set Someone points 5");
        command("scoreboard objectives setdisplay sidebar points");
        command("bossbar add rekaclient:test \"The Boss\"");
        command("bossbar set rekaclient:test value 60");
        command("bossbar set rekaclient:test players @a");
        command("effect give @a speed 100 1");
        command("title @a times 0 600 0");
        command("title @a subtitle \"And below\"");
        command("title @a title \"Title\"");
        for (int i = 0; i < 3; i++) command("say Hello");
        game.waitTicks(10);
        game.takeScreenshot("parts-usual");
        game.runOnClient(minecraft -> {
            for (var part : List.of(Reka.mods.scoreboard, Reka.mods.chat, Reka.mods.hotbarPart, Reka.mods.bossBar, Reka.mods.title)) {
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
            for (String name : List.of("Compact Chat", "Clear Chat", "Nick", "PotionHUD", "Custom Crosshair", "Tab List", "Subtitles", "Animations")) mod(name).turn(true);
        });
        for (int i = 0; i < 3; i++) command("say Hello again");
        command("tellraw @a [\"This is \",{\"selector\":\"@p\",\"color\":\"gold\"},\", hello\"]");
        game.waitTicks(10);
        game.getInput().holdKey(options -> options.keyPlayerList);
        game.waitTicks(5);
        game.takeScreenshot("parts-moved");
        game.getInput().releaseKey(options -> options.keyPlayerList);
        game.getInput().pressKey(options -> options.keyInventory);
        game.waitTicks(10);
        game.takeScreenshot("parts-inventory");
        game.runOnClient(minecraft -> minecraft.gui.setScreen(null));
        game.runOnClient(minecraft -> minecraft.gui.setScreen(new PauseScreen(true)));
        game.waitTicks(5);
        game.takeScreenshot("parts-pause");
        game.runOnClient(minecraft -> {
            minecraft.gui.setScreen(null);
            Reka.mods.all().forEach(module -> module.turn(false));
        });
        command("gamemode creative @a");
    }

    private void mods() {
        List<Module> all = game.computeOnClient(minecraft -> Reka.mods.all());
        game.runOnClient(minecraft -> all.forEach(module -> module.turn(true)));
        game.waitTicks(40);
        game.takeScreenshot("mods-all");
        game.runOnClient(minecraft -> all.forEach(module -> module.turn(false)));
    }
}
