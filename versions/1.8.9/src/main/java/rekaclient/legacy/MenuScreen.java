package rekaclient.legacy;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import rekaclient.Reka;
import rekaclient.game.Key;

/** Gives the mouse and the keys to our menu. */
public final class MenuScreen extends Screen {
    private final Screen parent;

    public MenuScreen(Screen parent) { this.parent = parent; }

    private static float mouseX() { return Mouse.getX(); }
    private static float mouseY() { return MinecraftClient.getInstance().field_0_2582 - Mouse.getY() - 1; }

    void leave() { client.setScreen(parent); }

    @Override public void init() { Keyboard.enableRepeatEvents(true); }
    @Override public void removed() {
        Keyboard.enableRepeatEvents(false);
        Reka.menu.closed();
    }

    @Override public boolean method_2222() { return false; } // The game goes on

    @Override public void render(int x, int y, float ticks) {
        if (client.world == null) Interface.drawNight();
        Reka.drawMenu(new Flat(), client.field_0_2581, client.field_0_2582, mouseX(), mouseY());
    }

    @Override public void method_0_2801() {
        int button = Mouse.getEventButton(), wheel = Mouse.getEventDWheel();
        Key key = button < 0 ? Key.NONE : Key.mouse(button);
        if (key != Key.NONE) Reka.menu.mouse(key.ordinal() - Key.MOUSE_LEFT.ordinal(), Mouse.getEventButtonState(), mouseX(), mouseY());
        if (wheel != 0) Reka.menu.scroll(Math.abs(wheel) < 120 ? Integer.signum(wheel) : wheel / 120f);
    }

    @Override public void method_0_2802() {
        if (Keyboard.getEventKeyState()) {
            Key key = Keys.of(Keyboard.getEventKey());
            char letter = Keyboard.getEventCharacter();
            boolean isControl = Screen.method_2238();
            if (key != Key.NONE) Reka.menu.key(key, isControl);
            if (letter >= ' ' && letter != 127 && !isControl) Reka.menu.type(letter);
        }
        client.method_0_2243(); // The whole screen, and the pictures of the player
    }
}
