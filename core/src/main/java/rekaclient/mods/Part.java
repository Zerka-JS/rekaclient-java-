package rekaclient.mods;

import rekaclient.draw.Canvas;
import rekaclient.module.HudModule;
import rekaclient.module.Option;
import rekaclient.module.Settings;

/** A part of the screen of the game that can go somewhere else, such as the chat. */
public final class Part extends HudModule {
    private final float[] usual; // Where the game draws it: x, y, width and height, in real pixels
    private boolean isMoved, isSeen;
    private int screenWidth, screenHeight;

    Part(String name, String description, float x, float y, float width, float height) {
        super(name, description, "movable", 0, 0);
        title("Main");
        scale = slider("UI Scale", "", 1, 0.3f, 3);
        action("Original Place", "Puts it back where the game wants it.", "Reset", () -> isMoved = false);
        usual = new float[]{x, y, width, height};
    }

    /** Called when the game draws it. The result is null when nothing changes, or the new x and y and how much larger it is. */
    public float[] place(float x, float y, float width, float height, int screenWidth, int screenHeight) {
        isSeen = true;
        this.screenWidth = screenWidth;
        this.screenHeight = screenHeight;
        usual[0] = x / screenWidth;
        usual[1] = y / screenHeight;
        usual[2] = width / screenWidth;
        usual[3] = height / screenHeight;
        if (!isOn() || !isMoved && scale.value == 1) return null;
        float w = width * scale.value, h = height * scale.value;
        return new float[]{isMoved ? placeX * (screenWidth - w) : x, isMoved ? placeY * (screenHeight - h) : y, scale.value};
    }

    @Override protected float[] measure(boolean isEditing) {
        if (!isEditing) return null;
        if (!isSeen) {
            screenWidth = Math.round(unit(16 / 9f));
            screenHeight = Math.round(unit(1));
        }
        float width = usual[2] * screenWidth * scale.value, height = usual[3] * screenHeight * scale.value;
        if (!isMoved) {
            placeX = Math.max(0, Math.min(1, usual[0] * screenWidth / Math.max(1, screenWidth - width)));
            placeY = Math.max(0, Math.min(1, usual[1] * screenHeight / Math.max(1, screenHeight - height)));
        }
        return new float[]{Math.max(8, Math.round(width)), Math.max(8, Math.round(height))};
    }

    @Override public void moveTo(float x, float y, Canvas canvas) {
        isMoved = true;
        super.moveTo(x, y, canvas);
    }

    @Override protected void drawAt(Canvas canvas, float x, float y, float width, float height, boolean isEditing, double time) {
        canvas.round(x, y, width, height, unit(0.008f), 0x607c4dff);
        canvas.text(name.replace("Movable ", ""), x + width / 2, y + height / 2, Canvas.fit(name, width * 0.9f, unit(0.022f), true), true, 0xffffffff, Canvas.CENTER);
    }

    @Override protected void write(Settings.Section section) {
        section.put("moved", isMoved ? "1" : "0");
        super.write(section);
    }

    @Override protected void read(Settings.Section section) {
        super.read(section);
        isMoved = section.is("moved");
    }

    @Override public void reset() {
        super.reset();
        isMoved = false;
    }
}
