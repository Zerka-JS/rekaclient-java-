package rekaclient.menu;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import rekaclient.Reka;
import rekaclient.cosmetics.Colors;
import rekaclient.draw.Canvas;
import rekaclient.game.Key;
import rekaclient.mods.ClickGui;
import rekaclient.module.Module;
import rekaclient.module.Option;

/** The page with all the options of one mod. */
final class Options {
    private final Ui ui;
    private Module module;
    private Option.Bind listening;
    private Option.Slider typing;
    private String typed = "";
    private final Ui.Scroll scroll = new Ui.Scroll();

    Options(Ui ui) { this.ui = ui; }

    void show(Module module) {
        if (this.module != module) scroll.reset();
        this.module = module;
        typing = null;
    }

    void stopListening() { listening = null; }

    /** True when this key was the answer to "Press a key". */
    boolean listens(Key key) {
        if (listening == null || key == Key.NONE) return false;
        listening.key = key == Key.ESCAPE ? Key.NONE : key;
        listening = null;
        return true;
    }

    void askReset(float x, float y) {
        ui.open(popup -> {
            float u = ui.u, width = 290 * u, height = 118 * u;
            float[] at = ui.popupPanel(x - 90 * u, y, width, height);
            String question = ui.write("Reset all the options of this mod?");
            ui.text(question, at[0] + 18 * u, at[1] + 30 * u, Canvas.fit(question, width - 36 * u, 16 * u, true), true, colors().text.get());
            if (ui.button("yes", ui.write("Reset"), at[0] + 18 * u, at[1] + 60 * u, 120 * u, 40 * u, colors().disabled.get(), colors().text.get())) {
                module.reset();
                ui.closePopup();
            }
            if (ui.button("no", ui.write("Cancel"), at[0] + 152 * u, at[1] + 60 * u, 120 * u, 40 * u)) ui.closePopup();
        });
    }

    private ClickGui colors() { return Reka.mods.menu; }

    void draw(float x, float y, float width, float height) {
        float u = ui.u, top = ui.beginScroll(scroll, x, y, width, height), at = top + 4 * u;
        Option[] shown = module.options.toArray(new Option[0]); // An action can change the list
        boolean isFirst = true;
        for (int i = 0; i < shown.length; i++) {
            if (!(shown[i] instanceof Option.Title) || i + 1 == shown.length || shown[i + 1] instanceof Option.Title) continue;
            // A group: its name, then a panel with one line for each option
            int end = i + 1;
            float room = 0;
            List<Option> lines = new ArrayList<>();
            for (; end < shown.length && !(shown[end] instanceof Option.Title); end++) if (shown[end].isShown()) lines.add(shown[end]);
            if (lines.isEmpty()) continue;
            for (Option option : lines) room += lineHeight(option);
            if (!isFirst) at += 18 * u;
            isFirst = false;
            ui.text(ui.write(shown[i].name), x + 6 * u, at + 14 * u, 19 * u, true, colors().text.get());
            at += 36 * u;
            ui.canvas.round(x, at, width - 16 * u, room + 12 * u, 18 * u, colors().cardTop.get());
            at += 6 * u;
            for (Option option : lines) {
                float line = lineHeight(option);
                if (ui.canvas.isVisible(x, at, width, line)) line(option, x + 20 * u, at, width - 56 * u, line);
                at += line;
            }
            at += 6 * u;
        }
        if (isFirst) ui.canvas.text(ui.write("This mod has no options"), x + width / 2, y + height / 2, 20 * u, false, colors().subtext.get(), Canvas.CENTER);
        ui.endScroll(scroll, at - top + 20 * u, x + width - 6 * u, y);
    }

    private float lineHeight(Option option) { return (ui.write(option.description).isEmpty() ? 50 : 60) * ui.u; }

    private void line(Option option, float x, float y, float width, float height) {
        Canvas canvas = ui.canvas;
        float u = ui.u, right = x + width, middle = y + height / 2, high = 36 * u, nameRoom = width - 400 * u;
        String name = ui.write(option.name), description = ui.write(option.description);
        ui.text(name, x, description.isEmpty() ? middle : middle - 10 * u, Canvas.fit(name, nameRoom, 18 * u, false), false, colors().text.get());
        if (!description.isEmpty()) ui.text(Canvas.shorten(description, nameRoom, 14.5f * u, false), x, middle + 13 * u, 14.5f * u, false, colors().subtext.get());

        if (option instanceof Option.Toggle) {
            Option.Toggle toggle = (Option.Toggle) option;
            if (ui.toggle(option, toggle.isOn, right - 60 * u, middle - 15 * u, 60 * u, 30 * u)) toggle.isOn = !toggle.isOn;
        } else if (option instanceof Option.Slider) {
            Option.Slider slider = (Option.Slider) option;
            float valueX = right - 76 * u, share = (slider.value - slider.least) / (slider.most - slider.least);
            float next = ui.slider(option, share, right - 370 * u, middle - high / 2, 276 * u, high);
            if (ui.isDragging(option) && next != share) slider.set(round(slider, slider.least + next * (slider.most - slider.least)));
            if (typing == slider) {
                typed = ui.field("number", typed, "", valueX, middle - 16 * u, 76 * u, 32 * u, 16 * u, null);
                try {
                    slider.set(Float.parseFloat(typed.trim().replace(',', '.')));
                } catch (NumberFormatException ignored) { /* Not finished */ }
                if (!ui.hasFocus()) typing = null;
            } else {
                boolean hovers = ui.hovers(valueX, middle - 16 * u, 76 * u, 32 * u);
                canvas.round(valueX, middle - 16 * u, 76 * u, 32 * u, 10 * u, Colors.mix(colors().chip.get(), colors().control.get(), hovers ? 1 : 0));
                canvas.text(slider.text(), valueX + 38 * u, middle, Canvas.fit(slider.text(), 68 * u, 16 * u, false), false, colors().text.get(), Canvas.CENTER);
                if (ui.clicks(valueX, middle - 16 * u, 76 * u, 32 * u)) {
                    typing = slider;
                    ui.focus("number", typed = slider.text());
                }
            }
        } else if (option instanceof Option.Choice) {
            Option.Choice choice = (Option.Choice) option;
            float left = right - 250 * u;
            if (choose(option, ui.write(choice.value()), left, middle - high / 2, 250 * u, high)) list(choice, left, middle + high / 2 + 4 * u, 250 * u);
        } else if (option instanceof Option.Color) {
            color((Option.Color) option, right, middle, high);
        } else if (option instanceof Option.Text) {
            Option.Text text = (Option.Text) option;
            text.value = ui.field(option, text.value, ui.write("Write here..."), right - 370 * u, middle - high / 2, 370 * u, high, 17 * u, null);
        } else if (option instanceof Option.Bind) {
            Option.Bind bind = (Option.Bind) option;
            boolean isListening = listening == bind;
            String label = isListening ? ui.write("Press a key...") : bind.key == Key.NONE ? ui.write("None") : Reka.game.label(bind.key);
            if (ui.button(option, label, right - 170 * u, middle - high / 2, 170 * u, high, isListening ? colors().primary.get() : colors().control.get(), colors().text.get())) listening = bind;
            if (isListening) ui.canvas.text(ui.write("Escape: no key"), right - 184 * u, middle, 14 * u, false, colors().subtext.get(), Canvas.RIGHT);
        } else if (option instanceof Option.Action) {
            Option.Action action = (Option.Action) option;
            if (ui.button(option, ui.write(action.label), right - 170 * u, middle - high / 2, 170 * u, high, action.label.equals("Delete") ? colors().disabled.get() : colors().control.get(), colors().text.get())) {
                action.action.run();
            }
        }
    }

    /** Round values are easier to find with the mouse. */
    private static float round(Option.Slider slider, float value) {
        float range = slider.most - slider.least, step = range <= 0.1f ? 0.001f : range <= 5 ? 0.01f : range <= 30 ? 0.05f : range < 200 ? 0.5f : 1;
        return (float) (Math.round(value / (double) step) * (double) step);
    }

    private boolean choose(Object id, String label, float x, float y, float width, float height) {
        float u = ui.u, light = ui.light(id, ui.hovers(x, y, width, height));
        ui.canvas.round(x, y, width, height, height * 0.3f, Colors.mix(colors().control.get(), colors().inactive.get(), light));
        ui.text(Canvas.shorten(label, width - 50 * u, 16 * u, false), x + 14 * u, y + height / 2, 16 * u, false, colors().text.get());
        ui.canvas.icon("down", x + width - 28 * u, y + height / 2 - 6 * u, 13 * u, colors().text.get());
        return ui.clicks(x, y, width, height);
    }

    private void list(Option.Choice choice, float x, float y, float width) {
        Ui.Scroll choices = new Ui.Scroll();
        ui.open(popup -> {
            float u = ui.u, row = 36 * u, height = Math.min(choice.values.length, 9) * row + 12 * u;
            float[] at = ui.popupPanel(x, y, width, height);
            float top = ui.beginScroll(choices, at[0], at[1] + 6 * u, width, height - 12 * u);
            for (int i = 0; i < choice.values.length; i++) {
                float line = top + i * row;
                boolean hovers = ui.hovers(at[0], line, width, row);
                if (hovers || i == choice.index) ui.canvas.round(at[0] + 6 * u, line + 2 * u, width - 12 * u, row - 4 * u, 9 * u, i == choice.index ? colors().primary.get() : colors().control.get());
                String name = ui.write(choice.values[i]);
                ui.text(name, at[0] + 18 * u, line + row / 2, Canvas.fit(name, width - 36 * u, 16 * u, false), false, colors().text.get());
                if (!ui.clicks(at[0], line, width, row)) continue;
                choice.index = i;
                ui.closePopup();
            }
            ui.endScroll(choices, choice.values.length * row, at[0] + width - 9 * u, at[1] + 6 * u);
        });
    }

    // ---------- Colors

    private static String hex(int color) { return String.format(Locale.ROOT, "%06X", color & 0xffffff); }

    /** Two grays, to see how transparent something is. */
    private void squares(float x, float y, float width, float height, float size) {
        ui.canvas.clip(x, y, width, height);
        for (int row = 0; row * size < height; row++) for (int column = 0; column * size < width; column++)
            ui.canvas.rect(x + column * size, y + row * size, size, size, (row + column) % 2 == 0 ? 0xff8a8a8a : 0xff5a5a5a);
        ui.canvas.unclip();
    }

    private void color(Option.Color color, float right, float middle, float high) {
        float u = ui.u, wide = 170 * u, x = right - wide, y = middle - high / 2, light = ui.light(color, ui.hovers(x, y, wide, high));
        ui.canvas.round(x, y, wide, high, high * 0.3f, Colors.mix(colors().control.get(), colors().inactive.get(), light));
        squares(Math.round(x + 9 * u), Math.round(y + 9 * u), Math.round(34 * u), Math.round(high - 18 * u), Math.round(6 * u));
        ui.canvas.rect(Math.round(x + 9 * u), Math.round(y + 9 * u), Math.round(34 * u), Math.round(high - 18 * u), color.get());
        ui.text(color.isRainbow ? ui.write("Chroma") : "#" + hex(color.argb), x + 56 * u, middle, 16 * u, false, colors().text.get());
        if (ui.clicks(x, y, wide, high)) picker(color, x - 190 * u, middle + high / 2 + 4 * u);
    }

    private static float[] toHue(int color) {
        float r = Colors.red(color) / 255f, g = Colors.green(color) / 255f, b = Colors.blue(color) / 255f, most = Math.max(r, Math.max(g, b)), range = most - Math.min(r, Math.min(g, b));
        float hue = range == 0 ? 0 : most == r ? ((g - b) / range % 6 + 6) % 6 : most == g ? (b - r) / range + 2 : (r - g) / range + 4;
        return new float[]{hue / 6, most == 0 ? 0 : range / most, most};
    }

    private void picker(Option.Color color, float x, float y) {
        float[] parts = toHue(color.argb); // Kept here: a gray has no hue any more
        String[] text = {hex(color.argb)};
        Object square = new Object(), hueBar = new Object(), opacityBar = new Object(), chroma = new Object();
        ui.open(popup -> {
            Canvas canvas = ui.canvas;
            float u = ui.u, width = 360 * u;
            float[] at = ui.popupPanel(x, y, width, 398 * u);
            float left = Math.round(at[0] + 18 * u), top = Math.round(at[1] + 18 * u), wide = Math.round(width - 36 * u), high = Math.round(190 * u);
            int before = color.argb;

            canvas.corners(left, top, wide, high, 0xffffffff, Colors.hue(parts[0], 1, 1), Colors.hue(parts[0], 1, 1), 0xffffffff);
            canvas.gradient(left, top, wide, high, 0x00000000, 0xff000000, true);
            if (ui.drags(square, left, top, wide, high)) {
                parts[1] = Math.max(0, Math.min(1, (ui.mouseX - left) / wide));
                parts[2] = 1 - Math.max(0, Math.min(1, (ui.mouseY - top) / high));
                set(color, parts);
            }
            canvas.circle(left + wide * parts[1], top + high * (1 - parts[2]), 9 * u, 0xffffffff);
            canvas.circle(left + wide * parts[1], top + high * (1 - parts[2]), 7 * u, color.argb | 0xff000000);

            float bar = Math.round(18 * u), hueY = top + high + Math.round(16 * u), opacityY = hueY + bar + Math.round(14 * u);
            for (int i = 0; i < 6; i++) canvas.gradient(left + wide * i / 6, hueY, wide / 6, bar, Colors.hue(i / 6f, 1, 1), Colors.hue((i + 1) / 6f, 1, 1), false);
            if (ui.drags(hueBar, left, hueY - 4 * u, wide, bar + 8 * u)) {
                parts[0] = Math.max(0, Math.min(0.999f, (ui.mouseX - left) / wide));
                set(color, parts);
            }
            handle(left + wide * parts[0], hueY, bar);
            squares(left, opacityY, wide, bar, Math.round(6 * u));
            canvas.gradient(left, opacityY, wide, bar, color.argb & 0xffffff, color.argb | 0xff000000, false);
            if (ui.drags(opacityBar, left, opacityY - 4 * u, wide, bar + 8 * u)) color.argb = Math.round(255 * Math.max(0, Math.min(1, (ui.mouseX - left) / wide))) << 24 | color.argb & 0xffffff;
            handle(left + wide * color.opacity(), opacityY, bar);

            float line = opacityY + bar + 18 * u;
            if (before != color.argb) text[0] = hex(color.argb);
            String next = ui.field("hex", text[0], "FFFFFF", left, line, 130 * u, 36 * u, 17 * u, null);
            if (!next.equals(text[0])) {
                text[0] = next;
                String digits = next.trim().replace("#", "");
                if (digits.matches("[0-9a-fA-F]{6}")) {
                    color.argb = color.argb & 0xff000000 | Integer.parseInt(digits, 16);
                    System.arraycopy(toHue(color.argb), 0, parts, 0, 3);
                }
            }
            canvas.text(Math.round(color.opacity() * 100) + "%", left + 144 * u, line + 18 * u, 17 * u, false, colors().subtext.get(), Canvas.LEFT);
            if (ui.button("usual color", ui.write("Reset"), left + wide - 110 * u, line, 110 * u, 36 * u)) {
                color.reset();
                text[0] = hex(color.argb);
                System.arraycopy(toHue(color.argb), 0, parts, 0, 3);
            }
            line += 52 * u;
            ui.text(ui.write("Chroma"), left, line + 14 * u, 17 * u, false, colors().text.get());
            if (ui.toggle(chroma, color.isRainbow, left + wide - 56 * u, line, 56 * u, 28 * u)) color.isRainbow = !color.isRainbow;
        });
    }

    private static void set(Option.Color color, float[] parts) { color.argb = color.argb & 0xff000000 | Colors.hue(parts[0], parts[1], parts[2]) & 0xffffff; }

    private void handle(float x, float y, float height) {
        float u = ui.u;
        ui.canvas.round(x - 5 * u, y - 4 * u, 10 * u, height + 8 * u, 5 * u, 0xff000000);
        ui.canvas.round(x - 4 * u, y - 3 * u, 8 * u, height + 6 * u, 4 * u, 0xffffffff);
    }
}
