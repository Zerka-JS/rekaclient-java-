package rekaclient.test;

import java.util.Arrays;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import rekaclient.Reka;
import rekaclient.cosmetics.Catalog;
import rekaclient.cosmetics.Item;
import rekaclient.cosmetics.Slot;
import rekaclient.module.Module;

/** Plays the real game by itself and takes pictures. The scenes can be chosen with -Prekaclient.scenes=knives,worn. */
public final class PlayTest implements FabricClientGameTest {
    private ClientGameTestContext game;
    private TestSingleplayerContext world;

    @Override public void runTest(ClientGameTestContext game) {
        this.game = game;
        String chosen = System.getProperty("rekaclient.scenes", "");
        List<String> scenes = chosen.isEmpty() ? List.of("knives", "worn", "menu", "mods") : Arrays.asList(chosen.split(","));
        game.getInput().resizeWindow(1280, 720);
        game.takeScreenshot("title");
        try (TestSingleplayerContext world = game.worldBuilder().setUseConsistentSettings(true).create()) {
            this.world = world;
            command("time set noon");
            command("gamemode creative @a");
            game.waitTicks(40);
            if (scenes.contains("knives")) knives();
            if (scenes.contains("worn")) worn();
            if (scenes.contains("menu")) menu();
            if (scenes.contains("mods")) mods();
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
        game.waitTicks(20);
        game.takeScreenshot("hand");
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
        game.waitTicks(10);
    }

    private void mods() {
        List<Module> all = game.computeOnClient(minecraft -> Reka.mods.all());
        game.runOnClient(minecraft -> all.forEach(module -> module.turn(true)));
        game.waitTicks(40);
        game.takeScreenshot("mods-all");
        game.runOnClient(minecraft -> all.forEach(module -> module.turn(false)));
    }
}
