package rekaclient.menu;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import rekaclient.Reka;
import rekaclient.cosmetics.Colors;
import rekaclient.draw.Canvas;
import rekaclient.game.Key;
import rekaclient.mods.ClickGui;

/** The mouse, the keyboard and the small things that every page uses. Each button draws itself and says if it was clicked. */
final class Ui {
    static final int LEFT = 0, RIGHT = 1;

    /** Something above the page: a list of choices, or the choice of a color. */
    interface Popup {
        void draw(Ui ui);
    }

    Canvas canvas;
    float u;                       // One unit: a pixel when the window is about 1000 pixels high
    float mouseX, mouseY, step;
    double time;

    private static final class Press {
        int button;
        boolean isDown;
        float x, y;
    }

    boolean isActive = true;       // Not for a page that is going away: it does not feel the mouse

    private final Deque<Press> presses = new ArrayDeque<>();
    private Press press;           // The one of this picture, until something takes it
    private Object dragged;
    private boolean isHeld;
    private float wheel;

    private Popup popup;
    private float popupX, popupY, popupWidth, popupHeight;
    private boolean isInPopup, isPopupNew;

    private final Map<Object, float[]> lights = new HashMap<>(); // How much each button is lit, and when it was last seen

    ClickGui colors() { return Reka.mods.menu; }

    // ---------- Each picture

    void begin(Canvas canvas, float mouseX, float mouseY, double now) {
        this.canvas = canvas;
        step = (float) Math.max(0, Math.min(0.1, now - time));
        time = now;
        u = Math.min(canvas.height() / 1000f, canvas.width() / 1420f);
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        press = presses.poll();
        if (press != null) {
            this.mouseX = press.x;
            this.mouseY = press.y;
            if (press.button == LEFT) isHeld = press.isDown;
            if (press.isDown && press.button == LEFT && focus != null) blur(); // Unless it is taken again below
        }
        if (!isHeld) dragged = null;
    }

    void end() {
        if (popup != null) {
            Popup shown = popup;
            isInPopup = true;
            shown.draw(this);
            isInPopup = false;
            if (press != null && press.isDown && !isPopupNew && !isIn(popupX, popupY, popupWidth, popupHeight) && popup == shown) popup = null;
            isPopupNew = false;
        }
        press = null;
        wheel = 0;
        typed.setLength(0);
        if (lights.size() > 400) for (Iterator<float[]> all = lights.values().iterator(); all.hasNext();) if ((float) time - all.next()[1] > 2) all.remove();
    }

    void press(int button, boolean isDown, float x, float y) {
        Press next = new Press();
        next.button = button;
        next.isDown = isDown;
        next.x = x;
        next.y = y;
        presses.add(next);
    }

    void scroll(float by) { wheel += by; }

    void clear() {
        presses.clear();
        press = null;
        popup = null;
        dragged = null;
        isHeld = false;
        blur();
    }

    // ---------- The mouse

    private boolean isIn(float x, float y, float width, float height) { return mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height; }

    boolean hovers(float x, float y, float width, float height) {
        return isActive && (popup == null || isInPopup) && (dragged == null) && canvas.contains(mouseX, mouseY) && isIn(x, y, width, height);
    }

    boolean clicks(int button, float x, float y, float width, float height) {
        if (press == null || !press.isDown || press.button != button || !hovers(x, y, width, height)) return false;
        press = null;
        return true;
    }

    /** With the noise of a button. */
    boolean clicks(float x, float y, float width, float height) {
        if (!clicks(LEFT, x, y, width, height)) return false;
        Reka.game.playClick();
        return true;
    }

    /** True for as long as the button is held, once it was pressed there. */
    boolean drags(Object what, float x, float y, float width, float height) {
        if (clicks(LEFT, x, y, width, height)) dragged = what;
        return isHeld && dragged == what;
    }

    void drag(Object what) { dragged = what; }
    boolean isDragging(Object what) { return isHeld && dragged == what; }

    /** How far the wheel turned over this place. Nothing else gets it. */
    float wheel(float x, float y, float width, float height) {
        if (wheel == 0 || !hovers(x, y, width, height)) return 0;
        float by = wheel;
        wheel = 0;
        return by;
    }

    /** Goes softly from 0 to 1 while something is true, and back. */
    float light(Object what, boolean isLit) {
        float[] light = lights.computeIfAbsent(what, key -> new float[]{isLit ? 1 : 0, 0});
        light[1] = (float) time;
        light[0] = colors().isStill.isOn ? (isLit ? 1 : 0) : approach(light[0], isLit ? 1 : 0, 16);
        return light[0];
    }

    float approach(float now, float wanted, float speed) {
        float next = now + (wanted - now) * (1 - (float) Math.exp(-step * speed));
        return Math.abs(next - wanted) < 0.002f ? wanted : next;
    }

    // ---------- What is above the page

    void open(Popup next) {
        popup = next;
        isPopupNew = true;
    }

    void closePopup() { popup = null; }
    boolean hasPopup() { return popup != null; }

    /** To call first in Popup.draw(): it stays inside of the window. The result is where it is. */
    float[] popupPanel(float x, float y, float width, float height) {
        popupWidth = width;
        popupHeight = height;
        popupX = Math.round(Math.max(8 * u, Math.min(canvas.width() - width - 8 * u, x)));
        popupY = Math.round(Math.max(8 * u, Math.min(canvas.height() - height - 8 * u, y)));
        canvas.glow(popupX, popupY, width, height, 12 * u, 24 * u, 0x90000000);
        canvas.round(popupX, popupY, width, height, 12 * u, colors().sidebar.get() | 0xff000000);
        canvas.border(popupX, popupY, width, height, 12 * u, Math.max(1, 1.5f * u), colors().control.get());
        return new float[]{popupX, popupY};
    }

    // ---------- Texts that the player writes

    private Object focus;
    private String value = "";
    private int caret;
    private final StringBuilder typed = new StringBuilder();
    private boolean isEntered;

    void blur() { focus = null; }
    boolean hasFocus() { return focus != null; }

    void type(char letter) {
        if (focus == null || letter < ' ' || letter == 127 || letter == '\u00a7') return;
        value = value.substring(0, caret) + letter + value.substring(caret);
        caret++;
    }

    /** True when the text field takes the key. */
    boolean typeKey(Key key, boolean hasControl) {
        if (focus == null) return false;
        switch (key) {
            case BACKSPACE:
                int from = hasControl ? Math.max(0, value.lastIndexOf(' ', Math.max(0, caret - 2))) : Math.max(0, caret - 1);
                value = value.substring(0, from) + value.substring(caret);
                caret = from;
                break;
            case DELETE: if (caret < value.length()) value = value.substring(0, caret) + value.substring(caret + 1); break;
            case LEFT: caret = Math.max(0, caret - 1); break;
            case RIGHT: caret = Math.min(value.length(), caret + 1); break;
            case HOME: caret = 0; break;
            case END: caret = value.length(); break;
            case ENTER: case KP_ENTER: isEntered = true; break;
            case ESCAPE: blur(); break;
            case V:
                if (!hasControl) break;
                String text = Reka.game.clipboard();
                if (text != null) for (char letter : text.replace('\n', ' ').replace("\r", "").toCharArray()) type(letter);
                break;
            case C: if (hasControl) Reka.game.setClipboard(value); break;
            default:
        }
        return true;
    }

    /** A field with its text. The result is the new text, at each letter. */
    String field(Object id, String text, String hint, float x, float y, float width, float height, float size, String icon) {
        boolean isFocused = focus != null && focus.equals(id);
        float left = x + (icon == null ? height * 0.35f : height), room = width - (left - x) - height * 0.35f;
        if (clicks(LEFT, x, y, width, height)) {
            focus = id;
            value = text;
            caret = text.length();
            if (!text.isEmpty()) while (caret > 0 && Canvas.textWidth(text.substring(0, caret - 1), size, false) > mouseX - left) caret--;
            isFocused = true;
        }
        canvas.round(x, y, width, height, height * 0.3f, colors().chip.get());
        float light = light(id, isFocused);
        if (light > 0) canvas.border(x, y, width, height, height * 0.3f, Math.max(1, 1.5f * u), Colors.fade(colors().primary.get(), light));
        if (icon != null) canvas.icon(icon, x + height * 0.3f, y + height * 0.28f, height * 0.44f, colors().subtext.get());
        if (isFocused) {
            text = value;
            if (isEntered) blur();
            isEntered = false;
        }
        canvas.clip(left - 1, y, room + 2, height);
        float shift = isFocused ? Math.max(0, Canvas.textWidth(value.substring(0, caret), size, false) - room + 2 * u) : 0;
        if (text.isEmpty() && !isFocused) canvas.text(hint, left, y + height / 2, size, false, colors().subtext.get(), Canvas.LEFT);
        canvas.text(text, left - shift, y + height / 2, size, false, colors().text.get(), Canvas.LEFT);
        if (isFocused && time % 1 < 0.6) canvas.rect(Math.round(left - shift + Canvas.textWidth(value.substring(0, caret), size, false)), y + height * 0.22f, Math.max(1, Math.round(1.6f * u)), height * 0.56f, colors().knob.get());
        canvas.unclip();
        return text;
    }

    /** Puts the caret in a field that has just appeared. */
    void focus(Object id, String text) {
        focus = id;
        value = text;
        caret = text.length();
    }

    // ---------- Buttons

    boolean button(Object id, String label, float x, float y, float width, float height, int color, int textColor) {
        float light = light(id, hovers(x, y, width, height));
        canvas.round(x, y, width, height, height * 0.3f, Colors.mix(color, Colors.mix(color, 0xffffffff, 0.16f), light));
        canvas.text(label, x + width / 2, y + height / 2, Canvas.fit(label, width - height * 0.4f, height * 0.42f, true), true, textColor, Canvas.CENTER);
        return clicks(x, y, width, height);
    }

    boolean button(Object id, String label, float x, float y, float width, float height) { return button(id, label, x, y, width, height, colors().control.get(), colors().text.get()); }

    boolean toggle(Object id, boolean isOn, float x, float y, float width, float height) {
        float light = light(id, isOn), in = height * 0.14f, radius = height / 2 - in;
        canvas.round(x, y, width, height, height / 2, Colors.mix(colors().inactive.get(), colors().primary.get(), light));
        canvas.circle(x + in + radius + (width - 2 * in - 2 * radius) * light, y + height / 2, radius, colors().knob.get());
        return clicks(x, y, width, height);
    }

    /** From 0 to 1. */
    float slider(Object id, float value, float x, float y, float width, float height) {
        float bar = Math.max(2, height * 0.24f), radius = height * 0.34f;
        if (drags(id, x - radius, y, width + 2 * radius, height)) value = Math.max(0, Math.min(1, (mouseX - x) / width));
        float light = light(id, isDragging(id) || hovers(x - radius, y, width + 2 * radius, height));
        canvas.round(x, y + (height - bar) / 2, width, bar, bar / 2, colors().inactive.get());
        canvas.round(x, y + (height - bar) / 2, width * value, bar, bar / 2, colors().primary.get());
        canvas.circle(x + width * value, y + height / 2, radius * (1 + 0.15f * light), colors().knob.get());
        return value;
    }

    // ---------- A page that is longer than the window

    static final class Scroll {
        float at, wanted, length, room;

        void reset() { at = wanted = 0; }
    }

    private float grabbed;

    /** Everything until endScroll() is shifted by this much. */
    float beginScroll(Scroll scroll, float x, float y, float width, float height) {
        scroll.room = height;
        scroll.wanted -= wheel(x, y, width, height) * 110 * u;
        float most = Math.max(0, scroll.length - height);
        if (isDragging(scroll)) scroll.at = scroll.wanted = (mouseY - y - grabbed) / (height - thumb(scroll)) * most;
        scroll.wanted = Math.max(0, Math.min(most, scroll.wanted));
        scroll.at = colors().isStill.isOn ? scroll.wanted : Math.max(0, Math.min(most, approach(scroll.at, scroll.wanted, 18)));
        if (Math.abs(scroll.at - scroll.wanted) < 0.5f) scroll.at = scroll.wanted;
        canvas.clip(x, y, width, height);
        return y - Math.round(scroll.at);
    }

    private float thumb(Scroll scroll) { return Math.max(40 * u, scroll.room * scroll.room / Math.max(scroll.length, 1)); }

    void endScroll(Scroll scroll, float length, float barX, float y) {
        canvas.unclip();
        scroll.length = length;
        if (length <= scroll.room + 1) return;
        float thumb = thumb(scroll), top = y + (scroll.room - thumb) * scroll.at / (length - scroll.room), width = 6 * u;
        if (clicks(LEFT, barX - 5 * u, top, width + 10 * u, thumb)) {
            grabbed = mouseY - top;
            drag(scroll);
        }
        float light = light(scroll, isDragging(scroll) || hovers(barX - 5 * u, top, width + 10 * u, thumb));
        canvas.round(barX, top, width, thumb, width / 2, Colors.mix(colors().chip.get(), colors().inactive.get(), 0.6f + 0.4f * light));
    }

    // ---------- Words

    String write(String english) { return Words.of(english); }

    void text(String text, float x, float y, float size, boolean isBold, int color) { canvas.text(text, x, y, size, isBold, color, Canvas.LEFT); }
}
