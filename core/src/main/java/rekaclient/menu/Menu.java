package rekaclient.menu;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import rekaclient.Reka;
import rekaclient.cosmetics.Colors;
import rekaclient.draw.Canvas;
import rekaclient.game.Key;
import rekaclient.mods.ClickGui;
import rekaclient.module.HudModule;
import rekaclient.module.Module;

/** The menu that opens with K. The part that knows the version of the game gives it the mouse, the keys and a canvas. */
public final class Menu {
    private enum Page { HOME, MODS, OPTIONS, COSMETICS, EDIT }

    private static final String[] FILTERS = {"All", "HUD", "Gameplay", "Enabled", "Favorites"};
    private static final String SEARCH = "search";

    private final Ui ui = new Ui();
    private final Options options = new Options(ui);
    private final Wardrobe wardrobe = new Wardrobe(ui);
    private final Editor editor = new Editor(ui, this::showOptions);
    private Page page = Page.HOME;
    private boolean isOpen, startedInEditor;
    private float shown;
    private int filter;
    private String search = "";
    private Module module;
    private final Ui.Scroll modScroll = new Ui.Scroll();

    // ---------- Open or not

    public boolean isOpen() { return isOpen; }
    /** The mods of the screen are then drawn by the menu itself. */
    public boolean isEditing() { return page == Page.EDIT; }

    public void open(boolean isEditing) {
        ClickGui settings = Reka.mods.menu;
        isOpen = true;
        startedInEditor = isEditing;
        page = isEditing ? Page.EDIT : settings.hasHome.isOn ? Page.HOME : Page.MODS;
        shown = 0;
        if (settings.isCentered.isOn) search = "";
        if (!settings.keepsPlace.isOn) modScroll.reset();
        ui.clear();
    }

    /** Straight to the cosmetics, for the buttons in the screens of the game. */
    public void openCosmetics() {
        open(false);
        page = Page.COSMETICS;
    }

    /** Called when the screen goes away, whatever the reason is. */
    public void closed() {
        if (!isOpen) return;
        isOpen = false;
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
        shown = Reka.mods.menu.isStill.isOn ? 1 : ui.approach(shown, 1, 14);
        canvas.setOpacity(shown);
        Reka.mods.menu.apply();
        if (page == Page.EDIT) {
            editor.draw();
        } else {
            canvas.rect(0, 0, canvas.width(), canvas.height(), page == Page.HOME ? 0x73000000 : 0x8c000000);
            if (page == Page.HOME) home();
            else panel();
        }
        ui.end();
        canvas.setOpacity(1);
    }

    private void home() {
        Canvas canvas = ui.canvas;
        ClickGui colors = Reka.mods.menu;
        float u = ui.u, x = canvas.width() / 2f, y = canvas.height() / 2f + (1 - shown) * 20 * u;
        canvas.icon("white-logo", x - 90 * u, y - 285 * u, 180 * u, colors.logo.get());
        canvas.text("RekaClient", x, y - 70 * u, 46 * u, true, colors.text.get(), Canvas.CENTER);
        if (ui.button("mods", ui.write("MODS"), x - 210 * u, y - 5 * u, 420 * u, 84 * u, colors.primary.get(), colors.text.get())) go(Page.MODS);

        String[] icons = {"settingswhite", "styluswhite", "movable"}, names = {"Settings", "Cosmetics", "Move the HUD"};
        for (int i = 0; i < 3; i++) {
            float left = x - 210 * u + i * 145 * u, top = y + 99 * u, size = 130 * u;
            float light = ui.light(names[i], ui.hovers(left, top, size, size));
            canvas.round(left, top, size, size, 22 * u, Colors.mix(0xe61c1a20, 0xe6322a3f, light));
            canvas.icon(icons[i], left + size * 0.32f, top + size * 0.2f, size * 0.36f, Colors.mix(colors.icon.get(), 0xffffffff, light));
            String name = ui.write(names[i]);
            canvas.text(name, left + size / 2, top + size * 0.78f, Canvas.fit(name, size * 0.86f, 18 * u, true), true, colors.cardText.get(), Canvas.CENTER);
            if (!ui.clicks(left, top, size, size)) continue;
            if (i == 0) showOptions(Reka.mods.menu);
            else go(i == 1 ? Page.COSMETICS : Page.EDIT);
        }
        canvas.text("Minecraft " + Reka.game.version(), x, y + 262 * u, 16 * u, false, colors.subtext.get(), Canvas.CENTER);
    }

    // ---------- The large panel

    private void panel() {
        Canvas canvas = ui.canvas;
        ClickGui colors = Reka.mods.menu;
        float u = ui.u, width = 1340 * u, height = 880 * u, side = 236 * u;
        float x = Math.round((canvas.width() - width) / 2), y = Math.round((canvas.height() - height) / 2 + (1 - shown) * 20 * u);
        canvas.glow(x, y, width, height, 26 * u, 40 * u, 0x80000000);
        canvas.round(x, y, width, height, 26 * u, colors.panel.get());
        canvas.round(x, y, side, height, 26 * u, 0, 0, 26 * u, colors.sidebar.get());

        canvas.icon("white-logo", x + 24 * u, y + 26 * u, 50 * u, colors.logo.get());
        ui.text("RekaClient", x + 86 * u, y + 51 * u, 23 * u, true, colors.text.get());
        String[] icons = {"clickgui", "styluswhite", "settingswhite", "movable"}, names = {"Mods", "Cosmetics", "Settings", "Move the HUD"};
        Page[] pages = {Page.MODS, Page.COSMETICS, Page.OPTIONS, Page.EDIT};
        for (int i = 0; i < 4; i++) {
            boolean isMenu = page == Page.OPTIONS && module == Reka.mods.menu, isHere = i == 0 ? page == Page.MODS || page == Page.OPTIONS && !isMenu : i == 2 ? isMenu : page == pages[i];
            float top = y + (112 + i * 58) * u, left = x + 16 * u, wide = side - 32 * u, high = 48 * u, light = ui.light("side " + i, isHere), over = ui.light("over " + i, ui.hovers(left, top, wide, high));
            canvas.round(left, top, wide, high, 14 * u, Colors.mix(Colors.fade(colors.chip.get(), 0.9f * over), colors.accent.get(), light));
            canvas.icon(icons[i], left + 14 * u, top + 13 * u, 22 * u, Colors.mix(colors.cardText.get(), colors.text.get(), light));
            String name = ui.write(names[i]);
            ui.text(name, left + 48 * u, top + high / 2, Canvas.fit(name, wide - 58 * u, 19 * u, true), true, Colors.mix(colors.cardText.get(), colors.text.get(), light));
            if (!ui.clicks(left, top, wide, high)) continue;
            if (i == 2) showOptions(Reka.mods.menu);
            else go(pages[i]);
        }
        int count = 0;
        for (Module each : Reka.mods.all()) if (each.isOn()) count++;
        ui.text(count == 1 ? ui.write("1 mod enabled") : Words.of("{} mods enabled", count), x + 26 * u, y + height - 58 * u, 16 * u, false, colors.subtext.get());
        ui.text("Minecraft " + Reka.game.version(), x + 26 * u, y + height - 32 * u, 14 * u, false, Colors.fade(colors.subtext.get(), 0.7f));

        float left = x + side + 28 * u, room = width - side - 56 * u, top = y + 26 * u, inside = height - 26 * u - 74 * u;
        if (page == Page.MODS) mods(left, top, room, inside);
        else if (page == Page.OPTIONS) settings(left, top, room, inside);
        else wardrobe.draw(left, top, room, height - 26 * u);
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
        float u = ui.u, left = x;
        for (int i = 0; i < FILTERS.length; i++) {
            String name = ui.write(FILTERS[i]);
            float wide = Canvas.textWidth(name, 18 * u, true) + 34 * u, light = ui.light("filter " + i, filter == i && search.isEmpty());
            canvas.round(left, y, wide, 46 * u, 14 * u, Colors.mix(colors.chip.get(), colors.accent.get(), light));
            canvas.text(name, left + wide / 2, y + 23 * u, 18 * u, true, Colors.mix(colors.cardText.get(), colors.text.get(), light), Canvas.CENTER);
            if (ui.clicks(left, y, wide, 46 * u)) {
                filter = i;
                search = "";
                modScroll.reset();
            }
            left += wide + 10 * u;
        }
        String next = ui.field(SEARCH, search, ui.write("Search..."), x + width - 300 * u, y, 300 * u, 46 * u, 18 * u, "search");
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
        float u = ui.u, corner = 18 * u, bottom = 40 * u, middle = 34 * u, top = height - bottom - middle;
        boolean hovers = ui.hovers(x, y, width, height);
        float light = ui.light(each, hovers), on = ui.light(each.name + " on", each.isOn());
        canvas.round(x, y, width, top + 1, corner, corner, 0, 0, Colors.mix(colors.cardTop.get(), colors.cardIcon.get(), 0.35f * light));
        canvas.round(x + width / 2 - 30 * u, y + 16 * u, 60 * u, 60 * u, 18 * u, colors.cardIcon.get());
        canvas.icon(each.icon, x + width / 2 - 17 * u, y + 29 * u, 34 * u, colors.icon.get());
        String name = ui.write(each.name);
        canvas.text(name, x + width / 2, y + 98 * u, Canvas.fit(name, width - 20 * u, 19 * u, true), true, colors.cardText.get(), Canvas.CENTER);

        float starX = x + width - 34 * u, starY = y + 10 * u, star = ui.light(each.name + " star", each.isFavorite);
        if (star > 0 || light > 0) star(starX + 12 * u, starY + 12 * u, 10 * u, Colors.mix(Colors.fade(colors.subtext.get(), light * 0.7f), 0xffffc83d, star));
        if (ui.clicks(starX - 6 * u, starY - 6 * u, 36 * u, 36 * u)) each.isFavorite = !each.isFavorite;

        float optionsY = y + top, stateY = optionsY + middle;
        float over = ui.light(each.name + " options", ui.hovers(x, optionsY, width, middle)), overState = ui.light(each.name + " state", ui.hovers(x, stateY, width, bottom));
        canvas.rect(x, optionsY, width, middle, Colors.mix(colors.cardIcon.get(), colors.inactive.get(), over));
        canvas.text(ui.write("OPTIONS"), x + width / 2, optionsY + middle / 2, 15 * u, true, colors.text.get(), Canvas.CENTER);
        int state = Colors.mix(colors.disabled.get(), colors.enabled.get(), on);
        canvas.round(x, stateY, width, bottom, 0, 0, corner, corner, Colors.mix(state, 0xffffffff, 0.12f * overState));
        canvas.text(ui.write(each.isOn() ? "ENABLED" : "DISABLED"), x + width / 2, stateY + bottom / 2 - u, 16 * u, true, colors.text.get(), Canvas.CENTER);
        if (ui.clicks(x, optionsY, width, middle) || ui.clicks(Ui.RIGHT, x, y, width, height)) showOptions(each);
        else if (ui.clicks(x, stateY, width, bottom) || ui.clicks(x, y, width, top)) each.turn(!each.isOn());
    }

    private void star(float x, float y, float radius, int color) {
        float lastX = 0, lastY = 0;
        for (int i = 0; i <= 5; i++) {
            double angle = Math.PI * 2 * (i * 2 % 5) / 5 - Math.PI / 2;
            float nextX = x + (float) Math.cos(angle) * radius, nextY = y + (float) Math.sin(angle) * radius;
            if (i > 0) ui.canvas.line(lastX, lastY, nextX, nextY, radius * 0.22f, color);
            lastX = nextX;
            lastY = nextY;
        }
        ui.canvas.circle(x, y, radius * 0.42f, color);
    }
}
