package rekaclient.menu;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import rekaclient.Reka;
import rekaclient.cosmetics.Colors;
import rekaclient.cosmetics.Motion;
import rekaclient.draw.Canvas;
import rekaclient.game.Key;
import rekaclient.mods.ClickGui;
import rekaclient.module.HudModule;
import rekaclient.module.Module;

/** The menu that opens with K. The part that knows the version of the game gives it the mouse, the keys and a canvas. */
public final class Menu {
    private enum Page { HOME, MODS, OPTIONS, COSMETICS, CONFIGS, EDIT }

    private static final String[] FILTERS = {"All", "HUD", "Gameplay", "Enabled", "Favorites"};
    private static final String SEARCH = "search";

    private final Ui ui = new Ui();
    private final Options options = new Options(ui);
    private final Wardrobe wardrobe = new Wardrobe(ui);
    private final Editor editor = new Editor(ui, this::showOptions);
    private Page page = Page.HOME;
    private boolean isOpen, startedInEditor, isOverScreen;
    private double closedAt;
    private float veil;            // How much of the game is hidden behind the blur, from 0 to 1
    private final Layer home = new Layer(HOME), panel = new Layer(0.32f), edit = new Layer(0.22f);
    private float turned = 1, sideAt = -1; // The page inside of the panel, and the mark on the left
    private int turnsFrom;         // Where the page comes from: the right, the left, or below
    private int filter;
    private String search = "";
    private Module module;
    private final Ui.Scroll modScroll = new Ui.Scroll(), configScroll = new Ui.Scroll();

    private static final float HOME = 0.55f, LIVELY = 1.55f, FORMED = 0.5f; // Seconds: the first screen, with the animation, and when its logo is there
    private boolean isLively;
    private static final int CELLS = 15;
    private float[] logo; // Where it has something, on a grid

    /** One of the three things that can be on the screen: how far it is on its way in, then on its way out. */
    private static final class Layer {
        private float time;
        private float in, out;

        Layer(float time) { this.time = time; }

        void move(boolean isHere, float step, boolean isStill) {
            if (isStill) {
                in = out = isHere ? 1 : 0;
            } else if (isHere) {
                out = in == 0 ? 1 : Math.min(1, out + step / 0.12f);
                in = Math.min(1, in + step / time);
            } else {
                out = Math.max(0, out - step / 0.17f);
                if (out == 0) in = 0;
            }
        }

        boolean isShown() { return in > 0 && out > 0; }
        /** Each part can start a little after the last one. */
        float part(float from, float length) { return ease((in * time - from) / length); }
    }

    /** Fast at first, then slower and slower. */
    private static float ease(float t) {
        float left = 1 - Math.max(0, Math.min(1, t));
        return 1 - left * left * left;
    }

    // ---------- Open or not

    public boolean isOpen() { return isOpen; }
    /** The mods of the screen are then drawn by the menu itself. */
    public boolean isEditing() { return page == Page.EDIT; }
    /** The mods of the screen go away while the menu comes. */
    public float hudOpacity() { return isOpen || isLeaving() ? 1 - veil : 1; }
    /** For a moment after the menu was closed: the player already plays, and it still has to be drawn. */
    public boolean isLeaving() { return !isOpen && !isOverScreen && Reka.time() - closedAt < 0.5 && (veil > 0.01f || home.isShown() || panel.isShown() || edit.isShown()); }

    /** The options of a mod leave the screen as it is: the player sees what they change. */
    private boolean hidesGame() { return page != Page.EDIT && (page != Page.OPTIONS || module == Reka.mods.menu); }

    public void open(boolean isEditing) {
        ClickGui settings = Reka.mods.menu;
        isOpen = true;
        startedInEditor = isEditing;
        page = isEditing ? Page.EDIT : settings.hasHome.isOn ? Page.HOME : Page.MODS;
        isOverScreen = false;
        if (Reka.time() - closedAt > 0.5) forget();
        setLively(0);
        if (settings.isCentered.isOn) search = "";
        if (!settings.keepsPlace.isOn) modScroll.reset();
        ui.clear();
    }

    /** The first screen comes with the animation, from this time on. */
    private void setLively(float from) {
        if (home.isShown()) return;
        isLively = Reka.mods.animations.hasMenu();
        home.time = isLively ? LIVELY : HOME;
        homeFrom = isLively ? from / LIVELY : 0;
    }

    private float homeFrom;

    private void forget() {
        veil = 0;
        for (Layer layer : new Layer[]{home, panel, edit}) layer.in = layer.out = 0;
    }

    /** Straight to the cosmetics, for the buttons in the screens of the game. */
    public void openCosmetics() {
        open(false);
        isOverScreen = true;
        page = Page.COSMETICS;
    }

    /** Called when the screen goes away, whatever the reason is. */
    public void closed() {
        if (!isOpen) return;
        isOpen = false;
        closedAt = Reka.time();
        ui.clear();
        options.stopListening();
        Reka.apply();
        Reka.save();
    }

    private void close() {
        closed();
        Reka.game.closeMenu();
    }

    private void go(Page next) {
        if (next == Page.HOME) setLively(FORMED - 0.04f); // The logo is there already
        turned = 0.12f;
        turnsFrom = next == Page.OPTIONS && module != Reka.mods.menu ? 1 : page == Page.OPTIONS && next == Page.MODS ? -1 : 0;
        page = next;
        ui.closePopup();
        ui.blur();
        options.stopListening();
        Reka.apply();
    }

    private void showOptions(Module module) {
        this.module = module;
        options.show(module);
        go(Page.OPTIONS);
    }

    private void back() {
        if (ui.hasPopup()) ui.closePopup();
        else if (page == Page.OPTIONS && module != Reka.mods.menu) go(Page.MODS);
        else if (page == Page.EDIT && startedInEditor || page == Page.HOME || !Reka.mods.menu.hasHome.isOn && page != Page.EDIT) close();
        else go(Reka.mods.menu.hasHome.isOn ? Page.HOME : Page.MODS);
    }

    // ---------- What the player does

    /** The place is in real pixels. */
    public void mouse(int button, boolean isDown, float x, float y) {
        if (isDown && options.listens(Key.mouse(button))) return;
        ui.press(button, isDown, x, y);
    }

    /** One step is 1. */
    public void scroll(float by) { ui.scroll(by); }
    public void type(char letter) { ui.type(letter); }

    public void key(Key key, boolean hasControl) {
        if (options.listens(key) || ui.typeKey(key, hasControl)) return;
        if (key == Key.ESCAPE) back();
        else if (Reka.mods.menu.open.is(key) || page == Page.EDIT && Reka.mods.menu.edit.is(key)) close();
        else if (key == Key.F && hasControl && page != Page.EDIT) {
            if (page != Page.COSMETICS) go(Page.MODS);
            ui.focus(page == Page.COSMETICS ? Wardrobe.SEARCH : SEARCH, page == Page.COSMETICS ? wardrobe.search : search);
        } else if (page == Page.EDIT) {
            editor.key(key);
        }
    }

    // ---------- Each picture

    public void draw(Canvas canvas, float mouseX, float mouseY, double time) {
        ui.begin(canvas, mouseX, mouseY, time);
        ClickGui colors = Reka.mods.menu;
        colors.apply();
        boolean isStill = colors.isStill.isOn, isEditor = page == Page.EDIT, isHome = page == Page.HOME;
        float wanted = isOpen && hidesGame() ? 1 : 0;
        veil = isStill ? wanted : ui.approach(veil, wanted, isOpen ? 9 : 14);
        if (isOpen && isHome && home.in == 0) home.in = homeFrom;
        if (home.in > 0 && home.out == 0) home.out = 1;
        home.move(isOpen && isHome, ui.step, isStill);
        if (!panel.isShown()) sideAt = -1; // Nothing to slide from
        panel.move(isOpen && !isHome && !isEditor, ui.step, isStill);
        edit.move(isOpen && isEditor, ui.step, isStill);
        turned = isStill ? 1 : Math.min(1, turned + ui.step / 0.3f);

        canvas.blur(veil * colors.blur.value * canvas.height() * 0.0055f);
        canvas.setOpacity(veil);
        canvas.rect(0, 0, canvas.width(), canvas.height(), 0x73080510);
        // What goes away is under what comes
        for (int pass = 0; pass < 2; pass++) {
            ui.isActive = pass == 1;
            if (edit.isShown() && (isOpen && isEditor) == ui.isActive) editor.draw(edit.out * edit.part(0, edit.time), 1 - veil);
            if (panel.isShown() && (isOpen && !isHome && !isEditor) == ui.isActive) panel();
            if (home.isShown() && (isOpen && isHome) == ui.isActive) home();
        }
        ui.isActive = isOpen;
        canvas.zoom(1, 0, 0);
        canvas.setOpacity(1);
        ui.end();
    }

    // ---------- The first screen, as in the Bedrock version

    private void home() {
        Canvas canvas = ui.canvas;
        ClickGui colors = Reka.mods.menu;
        float size = Math.min(canvas.height(), canvas.width() / 0.6f), x = canvas.width() / 2f, top = canvas.height() / 2f - 0.17f * size;

        float come, mark = 0.15f * size, age = home.in * home.time;
        if (isLively && home.in < 1) {
            livelyLogo(x, top + mark / 2, mark, size, age);
            livelyName(x, top + 0.18f * size, size, age);
        } else {
            come = home.part(0, 0.4f);
            piece(come, 0.8f, x, top + mark / 2, size);
            canvas.icon("logo-large", x - mark / 2, top + rise(come, size), mark, colors.logo.get());
            come = home.part(0.05f, 0.35f);
            piece(come, 1, x, top, size);
            canvas.text("REKACLIENT", x, top + 0.18f * size + rise(come, size), 0.044f * size, true, colors.text.get(), Canvas.CENTER);
        }

        float height = 0.054f * size, gap = 0.009f * size, wide = 0.2f * size, y = top + 0.225f * size, left = x - wide / 2;
        String[] names = {"MODS", "Cosmetics", "Move the HUD", "Settings", "Configs"}, icons = {"", "hanger", "styluswhite", "settingswhite", "sliders"};
        float[] places = {left, left - height - gap, left + wide + gap, left - 2 * (height + gap), left + wide + height + 2 * gap};
        for (int n = 0; n < 5; n++) {
            int i = isLively ? 4 - n : n; // The others come out from under the first one
            float width = i == 0 ? wide : height, radius = 0.009f * size;
            float light = ui.light("home " + i, ui.hovers(places[i], y, width, height));
            boolean clicks = ui.clicks(places[i], y, width, height);
            if (isLively && home.in < 1) {
                livelyButton(i, names[i], icons[i], x, places[i], y, width, height, radius, size, light, age);
                if (clicks) press(i);
                continue;
            }
            come = isLively ? 1 : home.part(0.1f + 0.05f * ((i + 1) / 2), 0.35f);
            float at = y + rise(come, size);
            piece(come, 1, places[i] + width / 2, at + height / 2, size);
            canvas.zoom(1 + 0.045f * light, places[i] + width / 2, at + height / 2);
            int paint = Colors.mix(0xffd6d4dc, colors.text.get(), light);
            if (i == 0) canvas.glow(places[i], at, width, height, radius, 0.022f * size, Colors.fade(colors.primary.get(), 0.25f + 0.4f * light));
            canvas.round(places[i], at, width, height, radius, i == 0 ? Colors.mix(colors.primary.get(), 0xffffffff, 0.1f * light) : Colors.mix(0xb80e0d13, 0xc82a2730, light));
            canvas.border(places[i], at, width, height, radius, Math.max(1, 0.0012f * size), Colors.fade(0xffffffff, 0.14f + 0.36f * light));
            String name = ui.write(names[i]);
            if (i == 0) {
                canvas.text(name, x, at + height / 2, 0.022f * size, true, paint, Canvas.CENTER);
            } else {
                float icon = 0.46f * height;
                canvas.icon(icons[i], places[i] + (height - icon) / 2, at + (height - icon) / 2, icon, paint);
                canvas.zoom(1, 0, 0);
                if (light > 0) canvas.text(name, places[i] + height / 2, at + height + (0.012f + 0.006f * light) * size, 0.0155f * size, false, Colors.fade(colors.text.get(), light), Canvas.CENTER);
            }
            if (clicks) press(i);
        }
        canvas.zoom(1, 0, 0);
    }

    private void press(int button) {
        if (button == 3) showOptions(Reka.mods.menu);
        else go(button == 0 ? Page.MODS : button == 1 ? Page.COSMETICS : button == 2 ? Page.EDIT : Page.CONFIGS);
    }

    // ---------- The same one, that comes to life: the pieces of the logo come together, then everything springs out of it

    private void livelyLogo(float x, float y, float mark, float size, float age) {
        Canvas canvas = ui.canvas;
        int color = Reka.mods.menu.logo.get();
        if (logo == null) logo = Canvas.iconGrid("logo-large", CELLS);
        float left = 1 - Motion.ease((age - 0.58f) / 0.25f);
        canvas.setOpacity(home.out * left);
        for (int i = 0; i < logo.length && left > 0; i++) {
            float random = Colors.noise(i % CELLS, i / CELLS, 3), k = Motion.clamp((age - random * 0.16f) / 0.46f);
            if (logo[i] < 0.12f || k <= 0) continue;
            float there = k < 0.5f ? 2 * k * k : 1 - (2 - 2 * k) * (2 - 2 * k) / 2, gridX = (i % CELLS + 0.5f) / CELLS - 0.5f, gridY = (i / CELLS + 0.5f) / CELLS - 0.5f;
            double turn = Math.atan2(gridY, gridX) + (1 - there) * 2.6;
            float far = Motion.mix((0.5f + random * 0.35f) * size, (float) Math.sqrt(gridX * gridX + gridY * gridY) * mark, there);
            float atX = x + (float) Math.cos(turn) * far, atY = y + (float) Math.sin(turn) * far * Motion.mix(0.8f, 1, there), half = mark / CELLS * 0.45f * Motion.mix(1.9f, 1, there);
            double angle = turn * 2 * (1 - there);
            float c = (float) Math.cos(angle) * half, s = (float) Math.sin(angle) * half;
            canvas.shape(atX - c + s, atY - s - c, atX - c - s, atY - s + c, atX + c - s, atY + s + c, atX + c + s, atY + s - c, random > 0.5f ? Colors.fade(color, logo[i]) : Colors.fade(Colors.mix(color, 0xffffffff, 0.45f * (1 - there)), logo[i]));
        }
        float solid = Motion.ease((age - 0.5f) / 0.14f);
        if (solid > 0) {
            float wide = mark * (1 + 0.12f * Motion.arch((age - 0.5f) / 0.3f));
            canvas.setOpacity(home.out * solid);
            canvas.icon("logo-large", x - wide / 2, y - wide / 2, wide, color);
        }
        float wave = Motion.out((age - 0.5f) / 0.45f);
        if (wave > 0 && wave < 1) {
            float radius = mark * (0.55f + 0.9f * wave);
            canvas.setOpacity(home.out * (1 - wave));
            canvas.border(x - radius, y - radius, 2 * radius, 2 * radius, radius, Math.max(1, 0.012f * size * (1 - wave)), 0xffcdbcff);
        }
    }

    private void livelyName(float x, float y, float size, float age) {
        final String name = "REKACLIENT";
        for (int i = 0; i < name.length(); i++) {
            float k = Motion.spring((age - 0.58f - Math.abs(i - 4.5f) * 0.025f) * 1.5f);
            if (k <= 0) continue;
            ui.canvas.setOpacity(home.out * Math.min(1, k));
            ui.canvas.letter(name, i, x, y, 0.044f * size, true, Reka.mods.menu.text.get(), (1 - k) * 0.035f * size);
        }
    }

    /** It unfolds from the middle of the screen. */
    private void livelyButton(int i, String name, String icon, float x, float left, float y, float width, float height, float radius, float size, float light, float age) {
        float k = Motion.spring((age - 0.68f - (i + 1) / 2 * 0.075f) * 1.35f);
        if (k <= 0.02f) return;
        Canvas canvas = ui.canvas;
        ClickGui colors = Reka.mods.menu;
        float middle = left + width / 2, atX = middle + (x - middle) * (1 - k) * 0.55f, atY = y + height / 2, wide = width * k, high = i == 0 ? height * (0.6f + 0.4f * k) : height, startX = atX - wide / 2, startY = atY - high / 2;
        canvas.setOpacity(home.out * Math.min(1, k * 1.4f));
        canvas.zoom(1 + 0.045f * light, atX, atY);
        if (i == 0) canvas.glow(startX, startY, wide, high, radius, 0.022f * size, Colors.fade(colors.primary.get(), 0.25f + 0.4f * light));
        canvas.round(startX, startY, wide, high, radius, i == 0 ? Colors.mix(colors.primary.get(), 0xffffffff, 0.1f * light) : Colors.mix(0xb80e0d13, 0xc82a2730, light));
        canvas.border(startX, startY, wide, high, radius, Math.max(1, 0.0012f * size), Colors.fade(0xffffffff, 0.14f + 0.36f * light));
        int paint = Colors.mix(0xffd6d4dc, colors.text.get(), light);
        if (i > 0) {
            float side = 0.46f * height * Math.min(1.1f, k);
            canvas.icon(icon, atX - side / 2, atY - side / 2, side, paint);
            canvas.zoom(1, 0, 0);
            if (light > 0) canvas.text(ui.write(name), middle, y + height + (0.012f + 0.006f * light) * size, 0.0155f * size, false, Colors.fade(colors.text.get(), light), Canvas.CENTER);
            return;
        }
        canvas.text(ui.write(name), atX, atY, 0.022f * size, true, paint, Canvas.CENTER);
        float sweep = (age - 0.95f) / 0.5f, at = atX + Motion.mix(-0.62f, 0.62f, sweep) * width, slope = 0.02f * size, band = 0.016f * size;
        if (sweep > 0 && sweep < 1) { // A light that passes over it
            canvas.clip(startX + 1, startY + 1, wide - 2, high - 2);
            canvas.shape(at - band + slope, startY, at - band - slope, startY + high, at + band - slope, startY + high, at + band + slope, startY, Colors.fade(0xffffffff, 0.32f * Motion.arch(sweep)));
            canvas.unclip();
        }
    }

    /** Everything comes up a little while it appears. */
    private static float rise(float come, float size) { return 0.03f * size * (1 - come); }

    private void piece(float come, float smallest, float x, float y, float size) {
        ui.canvas.setOpacity(come * home.out);
        ui.canvas.zoom(smallest + (1 - smallest) * come, x, y);
    }

    // ---------- The large panel

    private void panel() {
        Canvas canvas = ui.canvas;
        ClickGui colors = Reka.mods.menu;
        float come = panel.part(0, panel.time), opacity = come * panel.out;
        float u = ui.u, width = 1340 * u, height = 880 * u, side = 236 * u, corner = 24 * u;
        float x = Math.round((canvas.width() - width) / 2), y = Math.round((canvas.height() - height) / 2);
        canvas.setOpacity(opacity);
        canvas.zoom((0.93f + 0.07f * come) * (0.96f + 0.04f * panel.out), canvas.width() / 2f, canvas.height() / 2f);
        canvas.glow(x, y, width, height, corner, 44 * u, 0x99000000);
        canvas.round(x, y, width, height, corner, colors.panel.get());
        canvas.clip(x, y, side, height);
        canvas.round(x, y, side, height, corner, 0, 0, corner, colors.sidebar.get());
        canvas.unclip();
        canvas.border(x, y, width, height, corner, Math.max(1, 1.4f * u), Colors.fade(colors.control.get(), 0.8f));

        float over = ui.light("logo", ui.hovers(x + 16 * u, y + 20 * u, side - 32 * u, 62 * u));
        canvas.icon("white-logo", x + 22 * u, y + 24 * u, 54 * u, Colors.mix(colors.logo.get(), 0xffffffff, 0.35f * over));
        ui.text("Rekaclient", x + 84 * u, y + 51 * u, Canvas.fit("Rekaclient", side - 100 * u, 24 * u, true), true, colors.text.get());
        boolean goesHome = ui.clicks(x + 16 * u, y + 20 * u, side - 32 * u, 62 * u);

        String[] icons = {"folderwhite", "hanger", "settingswhite", "sliders", "styluswhite"}, names = {"Mods", "Cosmetics", "Settings", "Configs", "Move the HUD"};
        Page[] pages = {Page.MODS, Page.COSMETICS, Page.OPTIONS, Page.CONFIGS, Page.EDIT};
        int here = -1;
        for (int i = 0; i < 5; i++) if (page == pages[i]) here = i;
        if (page == Page.OPTIONS && module != colors) here = 0;
        float left = x + 16 * u, wide = side - 32 * u, high = 48 * u, first = y + 112 * u, line = 54 * u;
        if (here >= 0 && here < 4) {
            sideAt = sideAt < 0 || come < 0.3f || colors.isStill.isOn ? here : ui.approach(sideAt, here, 18);
            canvas.round(left, first + sideAt * line, wide, high, 12 * u, colors.primary.get());
        }
        for (int i = 0; i < 5; i++) {
            float top = first + i * line, light = i < 4 ? Math.max(0, 1 - Math.abs(sideAt - i)) : 0;
            over = ui.light("over " + i, ui.hovers(left, top, wide, high));
            canvas.round(left, top, wide, high, 12 * u, Colors.fade(colors.control.get(), over * (1 - light)));
            int paint = Colors.mix(colors.cardText.get(), colors.text.get(), Math.max(light, over));
            canvas.icon(icons[i], left + (14 + 3 * over * (1 - light)) * u, top + 13 * u, 22 * u, paint);
            String name = ui.write(names[i]);
            ui.text(name, left + (48 + 3 * over * (1 - light)) * u, top + high / 2, Canvas.fit(name, wide - 58 * u, 18.5f * u, true), true, paint);
            if (!ui.clicks(left, top, wide, high) || i == here && page == pages[i]) continue;
            if (i == 2) showOptions(colors);
            else go(pages[i]);
        }
        int count = 0;
        for (Module each : Reka.mods.all()) if (each.isOn()) count++;
        ui.text(count == 1 ? ui.write("1 mod enabled") : Words.of("{} mods enabled", count), x + 26 * u, y + height - 58 * u, 16 * u, false, colors.subtext.get());
        ui.text("Minecraft " + Reka.game.version(), x + 26 * u, y + height - 32 * u, 14 * u, false, Colors.fade(colors.subtext.get(), 0.7f));

        // The page comes from the side where the player goes
        float arrived = ease(turned), away = (1 - arrived) * 34 * u;
        canvas.clip(x + side, y, width - side, height);
        canvas.setOpacity(opacity * arrived);
        float pageX = x + side + 28 * u + turnsFrom * away, room = width - side - 56 * u, top = y + 26 * u + (turnsFrom == 0 ? away * 0.6f : 0), inside = height - 26 * u - 74 * u;
        if (page == Page.MODS) mods(pageX, top, room, inside);
        else if (page == Page.OPTIONS) settings(pageX, top, room, inside);
        else if (page == Page.COSMETICS) wardrobe.draw(pageX, top, room, height - 26 * u);
        else if (page == Page.CONFIGS) configs(pageX, top, room);
        canvas.unclip();
        canvas.setOpacity(opacity);
        if (goesHome) go(Page.HOME);
    }

    /** Several sets of mods and settings. */
    private void configs(float x, float y, float width) {
        Canvas canvas = ui.canvas;
        ClickGui colors = Reka.mods.menu;
        float u = ui.u;
        ui.text(ui.write("Configs"), x, y + 12 * u, 26 * u, true, colors.text.get());
        String about = ui.write("Several sets of mods and settings, for example one for each server.");
        ui.text(Canvas.shorten(about, width - 260 * u, 15 * u, false), x, y + 38 * u, 15 * u, false, colors.subtext.get());
        boolean adds = ui.button("add config", ui.write("Add a new config"), x + width - 236 * u, y, 220 * u, 46 * u, colors.primary.get(), colors.text.get()), deletes = false;

        String[] names = colors.config.values.clone();
        int chosen = colors.config.index, next = chosen;
        float top = y + 72 * u, high = 74 * u, step = 86 * u, wide = width - 16 * u;
        float at = ui.beginScroll(configScroll, x, top, width, 880 * u - 26 * u - 72 * u);
        for (int i = 0; i < names.length; i++, at += step) {
            if (!canvas.isVisible(x, at, wide, high)) continue;
            boolean isChosen = i == chosen;
            float light = ui.light("config " + names[i], ui.hovers(x, at, wide, high)), on = ui.light("config on " + names[i], isChosen);
            canvas.round(x, at, wide, high, 14 * u, Colors.mix(colors.cardTop.get(), colors.cardIcon.get(), 0.4f * light));
            canvas.round(x, at, wide, high, 14 * u, Colors.fade(colors.primary.get(), 0.12f * on));
            canvas.border(x, at, wide, high, 14 * u, Math.max(1, 1.5f * u), Colors.fade(Colors.mix(colors.cardIcon.get(), colors.primary.get(), on), 0.6f + 0.4f * Math.max(light, on)));
            canvas.icon("sliders", x + 24 * u, at + 23 * u, 28 * u, colors.icon.get());
            ui.text(names[i], x + 72 * u, at + high / 2, 20 * u, true, colors.text.get());
            float right = x + wide - 18 * u;
            if (isChosen) {
                if (!names[i].equals("default")) {
                    deletes = ui.button("delete config", ui.write("Delete"), right - 120 * u, at + 16 * u, 120 * u, 42 * u, colors.disabled.get(), colors.text.get());
                    right -= 140 * u;
                }
                canvas.text(ui.write("In use"), right, at + high / 2, 17 * u, false, colors.subtext.get(), Canvas.RIGHT);
            } else if (ui.clicks(x, at, wide, high)) {
                next = i;
            }
        }
        ui.endScroll(configScroll, names.length * step, x + width - 6 * u, top);
        if (adds) Reka.addConfig();
        else if (deletes) askDelete(x + width - 340 * u, y + 60 * u);
        else if (next != chosen) {
            colors.config.index = next;
            Reka.apply();
        }
    }

    private void askDelete(float x, float y) {
        ui.open(popup -> {
            float u = ui.u, width = 320 * u;
            ClickGui colors = Reka.mods.menu;
            float[] at = ui.popupPanel(x, y, width, 118 * u);
            String question = Words.of("Delete {}?", colors.config.value());
            ui.text(question, at[0] + 18 * u, at[1] + 30 * u, Canvas.fit(question, width - 36 * u, 17 * u, true), true, colors.text.get());
            if (ui.button("yes", ui.write("Delete"), at[0] + 18 * u, at[1] + 60 * u, 134 * u, 40 * u, colors.disabled.get(), colors.text.get())) {
                Reka.removeConfig();
                ui.closePopup();
            }
            if (ui.button("no", ui.write("Cancel"), at[0] + 166 * u, at[1] + 60 * u, 134 * u, 40 * u)) ui.closePopup();
        });
    }

    private void settings(float x, float y, float width, float height) {
        ClickGui colors = Reka.mods.menu;
        float u = ui.u;
        boolean isMenu = module == colors;
        float left = x;
        if (!isMenu) {
            if (ui.button("back", ui.write("Back"), x, y, 104 * u, 46 * u, colors.chip.get(), colors.text.get())) go(Page.MODS);
            left += 122 * u;
        }
        String name = ui.write(isMenu ? "Settings" : module.name);
        float right = x + width - (isMenu ? 120 : 268) * u;
        ui.text(Canvas.shorten(name, right - left - 16 * u, 26 * u, true), left, y + (isMenu ? 23 : 12) * u, 26 * u, true, colors.text.get());
        if (!isMenu) ui.text(Canvas.shorten(ui.write(module.description), right - left - 16 * u, 15 * u, false), left, y + 38 * u, 15 * u, false, colors.subtext.get());
        if (ui.button("reset", ui.write("Reset"), right, y, 104 * u, 46 * u, colors.chip.get(), colors.text.get())) options.askReset(right, y + 54 * u);
        if (!isMenu && ui.button("on", ui.write(module.isOn() ? "ENABLED" : "DISABLED"), right + 118 * u, y, 150 * u, 46 * u, module.isOn() ? colors.enabled.get() : colors.disabled.get(), colors.text.get())) module.turn(!module.isOn());
        options.draw(x, y + 64 * u, width, height + 36 * u - 28 * u);
    }

    /** In the order of the search: first the names that start with it. */
    private List<Module> found() {
        String text = search.trim().toLowerCase(Locale.ROOT);
        List<Module> first = new ArrayList<>(), then = new ArrayList<>();
        for (Module each : Reka.mods.all()) {
            boolean isHud = each instanceof HudModule;
            if (text.isEmpty() && (filter == 1 && !isHud || filter == 2 && isHud || filter == 3 && !each.isOn() || filter == 4 && !each.isFavorite)) continue;
            String name = each.name.toLowerCase(Locale.ROOT), own = ui.write(each.name).toLowerCase(Locale.ROOT);
            if (name.startsWith(text) || own.startsWith(text)) first.add(each);
            else if (name.contains(text) || own.contains(text) || each.words().contains(text) || text.length() > 2 && (each.description.toLowerCase(Locale.ROOT).contains(text) || ui.write(each.description).toLowerCase(Locale.ROOT).contains(text))) then.add(each);
        }
        first.addAll(then);
        if (text.isEmpty() && Reka.mods.menu.enabledFirst.isOn) first.sort((a, b) -> Boolean.compare(b.isOn(), a.isOn()));
        return first;
    }

    private void mods(float x, float y, float width, float height) {
        Canvas canvas = ui.canvas;
        ClickGui colors = Reka.mods.menu;
        float u = ui.u, left = x, chip = 40 * u, chipY = y + 3 * u;
        ui.text(ui.write("Mods"), x, y + 23 * u, 28 * u, true, colors.text.get());
        left += Canvas.textWidth(ui.write("Mods"), 28 * u, true) + 22 * u;
        for (int i = 0; i < FILTERS.length; i++) {
            String name = ui.write(FILTERS[i]);
            float wide = Canvas.textWidth(name, 17 * u, true) + 32 * u, light = ui.light("filter " + i, filter == i && search.isEmpty()), over = ui.light("filter over " + i, ui.hovers(left, chipY, wide, chip));
            canvas.round(left, chipY, wide, chip, chip / 2, Colors.mix(Colors.mix(colors.chip.get(), colors.control.get(), over), colors.primary.get(), light));
            canvas.text(name, left + wide / 2, chipY + chip / 2, 17 * u, true, Colors.mix(colors.cardText.get(), colors.text.get(), Math.max(light, over)), Canvas.CENTER);
            if (ui.clicks(left, chipY, wide, chip)) {
                filter = i;
                search = "";
                modScroll.reset();
            }
            left += wide + 8 * u;
        }
        String next = ui.field(SEARCH, search, ui.write("Search..."), x + width - 284 * u, y, 268 * u, 46 * u, 18 * u, "search");
        if (!next.equals(search)) modScroll.reset();
        search = next;

        List<Module> found = found();
        float top = y + 66 * u, gap = 16 * u, wide = (width - 3 * gap - 14 * u) / 4, high = 196 * u, room = height + 8 * u;
        float at = ui.beginScroll(modScroll, x, top, width, room);
        for (int i = 0; i < found.size(); i++) card(found.get(i), x + i % 4 * (wide + gap), at + i / 4 * (high + gap), wide, high);
        if (found.isEmpty()) canvas.text(ui.write(filter == 4 && search.isEmpty() ? "Click on the star of a mod to keep it here" : "No mod found"), x + width / 2, top + room / 2, 20 * u, false, colors.subtext.get(), Canvas.CENTER);
        ui.endScroll(modScroll, (found.size() + 3) / 4 * (high + gap), x + width - 6 * u, top);
    }

    private void card(Module each, float x, float y, float width, float height) {
        Canvas canvas = ui.canvas;
        if (!canvas.isVisible(x, y, width, height)) return;
        ClickGui colors = Reka.mods.menu;
        float u = ui.u, corner = 14 * u, strip = 36 * u, top = height - 2 * strip;
        boolean hovers = ui.hovers(x, y, width, height);
        float light = ui.light(each, hovers), on = ui.light(each.name + " on", each.isOn());
        int state = Colors.mix(colors.disabled.get(), colors.enabled.get(), on);
        if (light > 0.01f) canvas.glow(x, y + 4 * u, width, height, corner, 16 * u, Colors.fade(0xff000000, 0.45f * light));
        canvas.round(x, y, width, height, corner, Colors.mix(colors.cardTop.get(), colors.cardIcon.get(), 0.3f * light));
        canvas.round(x, y, width, height, corner, Colors.fade(colors.enabled.get(), 0.1f * on));
        float icon = (38 + 5 * light) * u;
        canvas.icon(each.icon, x + (width - icon) / 2, y + 46 * u - icon / 2, icon, colors.icon.get());
        String name = ui.write(each.name);
        canvas.text(name, x + width / 2, y + top - 25 * u, Canvas.fit(name, width - 20 * u, 18.5f * u, true), true, Colors.mix(colors.cardText.get(), colors.text.get(), light), Canvas.CENTER);

        float starX = x + width - 32 * u, starY = y + 10 * u, star = ui.light(each.name + " star", each.isFavorite), overStar = ui.light(each.name + " star over", ui.hovers(starX - 6 * u, starY - 6 * u, 34 * u, 34 * u));
        if (light > 0 && star < 1) canvas.icon("star-line", starX, starY, 22 * u, Colors.fade(colors.text.get(), light * (1 - star) * (0.35f + 0.55f * overStar)));
        if (star > 0) canvas.icon("star", starX + 11 * u * (1 - star), starY + 11 * u * (1 - star), 22 * u * star, 0xffffc733);
        if (ui.clicks(starX - 6 * u, starY - 6 * u, 34 * u, 34 * u)) each.isFavorite = !each.isFavorite;

        float optionsY = y + top, stateY = optionsY + strip;
        float over = ui.light(each.name + " options", ui.hovers(x, optionsY, width, strip)), overState = ui.light(each.name + " state", ui.hovers(x, stateY, width, strip));
        canvas.rect(x, optionsY, width, strip, Colors.fade(colors.cardIcon.get(), 0.6f + 0.4f * over));
        canvas.text(ui.write("OPTIONS"), x + width / 2, optionsY + strip / 2, 14.5f * u, false, colors.text.get(), Canvas.CENTER);
        canvas.round(x, stateY, width, strip, 0, 0, corner, corner, Colors.mix(state, 0xffffffff, 0.12f * overState));
        canvas.text(ui.write(each.isOn() ? "ENABLED" : "DISABLED"), x + width / 2, stateY + strip / 2, 15 * u, true, colors.text.get(), Canvas.CENTER);
        canvas.border(x, y, width, height, corner, Math.max(1, 1.5f * u), Colors.fade(Colors.mix(colors.cardIcon.get(), colors.enabled.get(), on), 0.55f + 0.45f * light));
        if (ui.clicks(x, optionsY, width, strip) || ui.clicks(Ui.RIGHT, x, y, width, height)) showOptions(each);
        else if (ui.clicks(x, stateY, width, strip) || ui.clicks(x, y, width, top)) each.turn(!each.isOn());
    }
}
