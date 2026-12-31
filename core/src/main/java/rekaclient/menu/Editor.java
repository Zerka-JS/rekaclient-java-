package rekaclient.menu;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import rekaclient.Reka;
import rekaclient.draw.Canvas;
import rekaclient.game.Key;
import rekaclient.module.HudModule;
import rekaclient.module.Module;

/** The page where the mods of the screen can be moved. */
final class Editor {
    private final Ui ui;
    private final Consumer<Module> options;
    private float grabX, grabY;
    private HudModule last; // The arrows of the keyboard move this one

    Editor(Ui ui, Consumer<Module> options) {
        this.ui = ui;
        this.options = options;
    }

    /** The mods are there before the rest when they were already on the screen. Once the page goes away, something else draws them. */
    void draw(float opacity, float modOpacity) {
        Canvas canvas = ui.canvas;
        float u = ui.u;
        canvas.setOpacity(opacity);
        canvas.rect(0, 0, canvas.width(), canvas.height(), 0xa6000000);

        List<HudModule> shown = new ArrayList<>();
        if (ui.isActive) {
            canvas.setOpacity(Math.max(opacity, modOpacity));
            for (Module module : Reka.mods.all()) if (module.isOn() && module instanceof HudModule && ((HudModule) module).drawHud(canvas, true, ui.time)) shown.add((HudModule) module);
            canvas.setOpacity(opacity);
        }

        HudModule held = null, over = null;
        for (HudModule module : shown) if (ui.isDragging(module)) held = module;
        for (HudModule module : shown) if (held == null && ui.hovers(module.x, module.y, module.width, module.height) && (over == null || module.width * module.height < over.width * over.height)) over = module; // The smallest one is above
        if (over != null) {
            if (ui.clicks(Ui.LEFT, over.x, over.y, over.width, over.height)) {
                grabX = ui.mouseX - over.x;
                grabY = ui.mouseY - over.y;
                last = over;
                ui.drag(over);
            } else if (ui.clicks(Ui.RIGHT, over.x, over.y, over.width, over.height)) {
                options.accept(over);
                return;
            }
            float wheel = ui.wheel(over.x, over.y, over.width, over.height);
            if (wheel != 0 && over.scale != null) {
                float middleX = over.x + over.width / 2, middleY = over.y + over.height / 2, before = over.scale.value;
                over.scale.set(before * (float) Math.pow(1.06, wheel));
                float by = over.scale.value / before;
                over.width *= by;
                over.height *= by;
                over.moveTo(middleX - over.width / 2, middleY - over.height / 2, canvas);
            }
        }
        if (held != null) {
            float[] place = snap(held, shown, ui.mouseX - grabX, ui.mouseY - grabY);
            held.moveTo(place[0], place[1], canvas);
        }
        for (HudModule module : shown) canvas.border(module.x, module.y, module.width, module.height, 6 * u, Math.max(1, u), module == held || module == over ? 0xffa874ff : 0x40ffffff);

        HudModule named = held != null ? held : over;
        if (named != null) {
            String name = ui.write(named.name) + (named.scale == null ? "" : "  " + Math.round(named.scale.value * 100) + "%");
            float width = Canvas.textWidth(name, 16 * u, true) + 20 * u, x = Math.max(4 * u, Math.min(canvas.width() - width - 4 * u, named.x + named.width / 2 - width / 2));
            float y = named.y > 34 * u ? named.y - 32 * u : named.y + named.height + 6 * u;
            canvas.round(x, y, width, 27 * u, 8 * u, 0xf018161c);
            canvas.text(name, x + width / 2, y + 13.5f * u, 16 * u, true, 0xffffffff, Canvas.CENTER);
        } else if (ui.isActive) {
            String[] help = shown.isEmpty() ? new String[]{"Turn on a mod of the screen first, such as FPS"} : new String[]{"Drag a mod to move it", "Mouse wheel: size  -  Right click: options  -  Escape: back"};
            for (int i = 0; i < help.length; i++) canvas.text(ui.write(help[i]), canvas.width() / 2f, canvas.height() * 0.46f + i * 32 * u, (i == 0 ? 24 : 18) * u, i == 0, i == 0 ? 0xffffffff : 0xffb4adc4, Canvas.CENTER);
        }
    }

    /** The edges and the middles of the screen and of the other mods attract it. */
    private float[] snap(HudModule held, List<HudModule> shown, float x, float y) {
        Canvas canvas = ui.canvas;
        x = Math.max(0, Math.min(canvas.width() - held.width, x));
        y = Math.max(0, Math.min(canvas.height() - held.height, y));
        if (!Reka.mods.menu.hasLines.isOn || Reka.game.isDown(Key.LEFT_SHIFT)) return new float[]{x, y};
        List<Float> lines = new ArrayList<>(), rows = new ArrayList<>();
        float margin = 10 * ui.u;
        for (float line : new float[]{margin, canvas.width() / 2f, canvas.width() - margin}) lines.add(line);
        for (float line : new float[]{margin, canvas.height() / 2f, canvas.height() - margin}) rows.add(line);
        for (HudModule other : shown) {
            if (other == held) continue;
            for (float share : new float[]{0, 0.5f, 1}) {
                lines.add(other.x + other.width * share);
                rows.add(other.y + other.height * share);
            }
        }
        float[] across = nearest(lines, x, held.width), down = nearest(rows, y, held.height);
        if (across != null) canvas.rect(Math.round(across[1]), 0, Math.max(1, Math.round(ui.u)), canvas.height(), 0xffff5cc8);
        if (down != null) canvas.rect(0, Math.round(down[1]), canvas.width(), Math.max(1, Math.round(ui.u)), 0xffff5cc8);
        return new float[]{across == null ? x : across[0], down == null ? y : down[0]};
    }

    private float[] nearest(List<Float> lines, float at, float size) {
        float best = 8 * ui.u;
        float[] result = null;
        for (float line : lines) for (float share : new float[]{0, 0.5f, 1}) {
            float moved = line - size * share, distance = Math.abs(moved - at);
            if (distance >= best) continue;
            best = distance;
            result = new float[]{moved, line};
        }
        return result;
    }

    void key(Key key) {
        if (last == null || !last.isOn()) return;
        int dx = key == Key.LEFT ? -1 : key == Key.RIGHT ? 1 : 0, dy = key == Key.UP ? -1 : key == Key.DOWN ? 1 : 0;
        if (dx != 0 || dy != 0) last.moveTo(last.x + dx, last.y + dy, ui.canvas);
    }
}
