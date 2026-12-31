package rekaclient;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import rekaclient.game.Body;
import rekaclient.game.Game;
import rekaclient.game.Key;

/** A game without a game: remembers what it is asked. */
public final class FakeGame extends Game {
    final Path folder;
    final Set<Key> down = EnumSet.noneOf(Key.class);
    final Set<Control> held = EnumSet.noneOf(Control.class);
    final List<String> said = new ArrayList<>(), told = new ArrayList<>();
    boolean isFrench;
    int menuOpened, menuClosed, warnings;

    public FakeGame(Path folder) {
        this.folder = folder;
        width = 1920;
        height = 1080;
        fps = 240;
        isInWorld = true;
        x = 120.4;
        y = eyeY = 64;
        z = -33.7;
        eyeY += 1.62;
        yaw = 40;
        ping = 23;
        level = 30;
        saturation = 7;
        food = 15;
        hand.id = "diamond_sword";
        hand.name = "Diamond Sword";
        hand.count = 1;
        hand.left = 1200;
        hand.most = 1561;
        items.put("arrow", 64);
        items.put("golden_apple", 5);
        targetName = "Grass Block";
        targetId = "grass_block";
        targetBoxes = Arrays.asList(new double[]{1, 2, 3, 2, 3, 4});
        Effect speed = new Effect();
        speed.id = "speed";
        speed.name = "Speed";
        speed.level = 2;
        speed.ticks = 1234;
        effects = Arrays.asList(speed);
        List<Entity> all = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            Entity entity = new Entity();
            entity.id = i;
            entity.x = i * 3;
            entity.width = 0.6f;
            entity.height = 1.8f;
            entity.eyes = 1.62f;
            entity.lookZ = 1;
            entity.isAlive = i < 2;
            entity.fuse = i == 2 ? 50 : -1;
            all.add(entity);
        }
        entities = all;
        for (String name : new String[]{"Alex", "Steve"}) {
            Person person = new Person();
            person.name = person.shown = name;
            person.ping = 50;
            if (people.isEmpty()) people = new ArrayList<>();
            people.add(person);
        }
        playerName = "Steve";
    }

    @Override public Path folder() { return folder; }
    @Override public String version() { return "test"; }
    @Override public void say(String text) { said.add(text); }
    @Override public void tell(String text) { told.add(text); }
    @Override public void setPerspective(int perspective) { this.perspective = perspective; }
    @Override public boolean isDown(Control control) { return down.contains(keyOf(control)); }
    @Override public void hold(Control control, boolean isDown) { if (isDown) held.add(control); else held.remove(control); }
    @Override public Key keyOf(Control control) {
        switch (control) {
            case FORWARD: return Key.W;
            case BACK: return Key.S;
            case LEFT: return Key.A;
            case RIGHT: return Key.D;
            case JUMP: return Key.SPACE;
            case SNEAK: return Key.LEFT_SHIFT;
            case SPRINT: return Key.LEFT_CONTROL;
            case ATTACK: return Key.MOUSE_LEFT;
            case USE: return Key.MOUSE_RIGHT;
            case DROP: return Key.Q;
            default: return Key.TAB;
        }
    }
    @Override public boolean isDown(Key key) { return down.contains(key); }
    @Override public String label(Key key) { return key.label(); }
    @Override public String clipboard() { return "pasted"; }
    @Override public void setClipboard(String text) {}
    @Override public void openMenu() {
        menuOpened++;
        hasScreen = true;
    }
    @Override public void closeMenu() {
        menuClosed++;
        hasScreen = false;
    }
    @Override public void playClick() {}
    @Override public void playWarning() { warnings++; }
    @Override public float[] project(double x, double y, double z) { return new float[]{900, 400}; }
    boolean victimIsDead, victimIsGone;
    @Override public Living living(int entity) {
        return entity > 5 ? null : new Living(entity, entity == 0, 0.6f) {
            @Override public boolean isDead() { return victimIsDead; }
            @Override public boolean isGone() { return victimIsGone; }
            @Override public Body body() { return aBody(); }
        };
    }

    /** A head with a hat, and a flat cape. */
    static Body aBody() {
        Body body = new Body();
        body.height = 1.8f;
        body.ground = 0.5f;
        Body.Skin skin = body.skin("skin", -1);
        box(skin, -0.25f, 1.4f, -0.25f, 0.5f, 0.5f, 0.5f);
        box(skin, -0.28f, 1.37f, -0.28f, 0.56f, 0.56f, 0.56f);
        box(body.skin("body", 0xffff8000), -0.25f, 0.7f, -0.125f, 0.5f, 0.7f, 0.25f);
        box(body.skin("cape", -1), -0.3f, 0.4f, 0.2f, 0.6f, 1, 0);
        return body;
    }

    private static void box(Body.Skin skin, float x, float y, float z, float wide, float high, float deep) {
        for (int axis = 0; axis < 3; axis++)
            for (int side = 0; side < 2; side++) {
                for (int i = 0; i < 4; i++) {
                    float[] at = new float[3];
                    float p = i == 1 || i == 2 ? 1 : 0, q = i > 1 ? 1 : 0;
                    at[axis] = side;
                    at[(axis + 1) % 3] = p;
                    at[(axis + 2) % 3] = q;
                    skin.add(x + at[0] * wide, y + at[1] * high, z + at[2] * deep, p / 4 + axis * 0.25f, q / 4 + side * 0.25f);
                }
            }
        skin.boxEnds();
    }
    @Override public void showHurt(int entity) {}
    @Override public void showCritical(int entity, int times) {}
    @Override public void reloadWorld() {}
    @Override public void setGuiScale(int scale) {}
    @Override public boolean wearSkinOf(String name, boolean isSaved) { return name.isEmpty(); }
    @Override public boolean isFrench() { return isFrench; }
}
