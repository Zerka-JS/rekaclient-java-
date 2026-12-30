package rekaclient.fabric;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import rekaclient.Reka;
import rekaclient.game.Key;

/** Gives the mouse and the keys to our menu. */
public final class MenuScreen extends Screen {
    private final Screen parent;

    public MenuScreen(Screen parent) {
        super(Component.literal(Reka.NAME));
        this.parent = parent;
    }

    private static float mouseX() {
        var window = Minecraft.getInstance().getWindow();
        return (float) (Minecraft.getInstance().mouseHandler.xpos * window.getWidth() / window.getScreenWidth());
    }

    private static float mouseY() {
        var window = Minecraft.getInstance().getWindow();
        return (float) (Minecraft.getInstance().mouseHandler.ypos * window.getHeight() / window.getScreenHeight());
    }

    @Override public void added() {
        super.added();
        minecraft.textInputManager().startTextInput(this);
    }

    @Override public void removed() {
        minecraft.textInputManager().stopTextInput(this);
        Reka.menu.closed();
        super.removed();
    }

    @Override public void onClose() { minecraft.gui.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override public void extractBackground(GuiGraphicsExtractor graphics) {
        if (minecraft.level == null) extractPanorama(graphics);
    }

    @Override public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        var window = minecraft.getWindow();
        Reka.drawMenu(new Flat(graphics), window.getWidth(), window.getHeight(), mouseX(), mouseY());
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean isDouble) {
        press(event.button(), true);
        return true;
    }

    @Override public boolean mouseReleased(MouseButtonEvent event) {
        press(event.button(), false);
        return true;
    }

    private static void press(int button, boolean isDown) {
        Key key = Keys.ofButton(button);
        if (key != Key.NONE) Reka.menu.mouse(key.ordinal() - Key.MOUSE_LEFT.ordinal(), isDown, mouseX(), mouseY());
    }

    @Override public boolean mouseScrolled(double x, double y, double sideways, double by) {
        Reka.menu.scroll((float) by);
        return true;
    }

    @Override public boolean keyPressed(KeyEvent event) {
        Key key = Keys.of(event.key());
        if (key != Key.NONE) Reka.menu.key(key, event.hasControlDownWithQuirk());
        return true;
    }

    @Override public boolean charTyped(CharacterEvent event) {
        if (event.isAllowedChatCharacter() && Character.isBmpCodePoint(event.codepoint())) Reka.menu.type((char) event.codepoint());
        return true;
    }
}
