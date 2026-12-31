package rekaclient.mods;

import java.util.List;
import java.util.Locale;
import rekaclient.Reka;
import rekaclient.game.Key;
import rekaclient.module.Module;
import rekaclient.module.Option;

/** The settings of the menu itself. It is always on. */
public final class ClickGui extends Module {
    public final Option.Bind open, edit;
    public final Option.Toggle hasHome, isStill, hasLines, enabledFirst, keepsPlace, isCentered;
    public Option.Choice config;
    public final Option.Slider blur;
    private final Option.Choice language;
    private final Option.Slider rainbowSpeed, rainbowSaturation, rainbowValue;
    private final int configPlace;

    public final Option.Color primary, knob, inactive, cardTop, cardIcon, icon, enabled, disabled, panel, sidebar, control, chip, text, subtext, cardText, logo;

    ClickGui() {
        super("ClickGUI", "What do you think it is?", "clickgui");
        title("Keys");
        open = bind("Open Menu Bind", "", Key.K);
        edit = bind("Edit Menu Bind", "Opens the page that moves the mods.", Key.NONE);
        title("Configs");
        configPlace = options.size();
        config = choice("Selected Config", "Several sets of mods and settings, for example one for each server.", "default", "default");
        action("Add a new config", "A copy of the one that you use now.", "Add", Reka::addConfig);
        action("Remove selected config", "DELETES YOUR CURRENT CONFIG", "Delete", Reka::removeConfig);
        title("Menu");
        language = choice("Language", "The language of this menu.", "Automatic", "Automatic", "Français", "English");
        hasHome = toggle("Home Screen", "Shows the large buttons first. Turn it off to go straight to the mods.", true);
        enabledFirst = toggle("Enabled Modules on Top", "", false);
        keepsPlace = toggle("Save Scroll Position", "", true);
        isStill = toggle("Disable Animations", "", false);
        blur = slider("UI Blur Intensity", "", 2, 0, 5);
        hasLines = toggle("Snapping Lines", "Y'know, those pink lines in edit mode.", true);
        isCentered = toggle("Clear Search When Opened", "", true);
        title("Chroma");
        rainbowSpeed = slider("Chroma / RGB Speed", "", 1, 0, 10);
        rainbowSaturation = slider("Chroma / RGB Saturation", "", 1, 0, 1);
        rainbowValue = slider("Chroma / RGB Value", "", 1, 0, 1);
        title("Colors");
        action("Original Colors", "", "Reset", this::resetColors);
        primary = color("Primary 1", "Active elements, main color of sliders, bg color of enabled toggles", 0x7c4dff, 1);
        knob = color("Primary 2", "Minor color of toggles and sliders, text Indicator color", 0xffffff, 1);
        inactive = color("Primary 3", "Color of inactive elements, unfilled slider bar color, background color of disabled toggles", 0x594b70, 1);
        panel = color("Secondary 3", "Background color of base Click GUI rectangle", 0x0f0e12, 1);
        sidebar = color("Secondary 4", "Background color of the navigation bar and of the search bar", 0x18161c, 1);
        control = color("Secondary 1", "Background color of settings", 0x322a3f, 1);
        chip = color("Secondary 8", "Navigation bar background deactivated Color", 0x2a2730, 1);
        cardTop = color("Modcard 1", "Color of top rounded rectangle", 0x1c1a20, 1);
        cardIcon = color("Modcard 3", "Background color of module icons, outer color of module settings icon", 0x322a3f, 1);
        icon = color("Modcard Icon", "Color of the mod's icon", 0xa07cff, 1);
        enabled = color("Enabled", "", 0x2a9d62, 1);
        disabled = color("Disabled", "", 0x8f2935, 1);
        text = color("Text Color", "", 0xffffff, 1);
        subtext = color("Settings Subtext", "", 0x8f88a3, 1);
        cardText = color("Module Name Text Color", "", 0xb4adc4, 1);
        logo = color("Logo Color", "", 0xa874ff, 1);
    }

    private void resetColors() { for (Option option : options) if (option instanceof Option.Color) option.reset(); }

    /** When nothing is chosen: the language of the game, or the one of the computer. */
    public boolean isFrench() { return language.index == 0 ? Reka.game.isFrench() || Locale.getDefault().getLanguage().equals("fr") : language.index == 1; }

    /** The names of the configs that exist. */
    public void setConfigs(List<String> names, String selected) {
        options.remove(configPlace);
        config = choice("Selected Config", "Several sets of mods and settings, for example one for each server.", selected, names.toArray(new String[0]));
        options.remove(options.size() - 1);
        options.add(configPlace, config);
    }

    public void apply() {
        Option.Color.rainbowSpeed = rainbowSpeed.value;
        Option.Color.rainbowSaturation = rainbowSaturation.value;
        Option.Color.rainbowValue = rainbowValue.value;
    }
}
