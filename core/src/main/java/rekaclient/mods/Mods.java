package rekaclient.mods;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import rekaclient.game.Game;
import rekaclient.game.Game.Control;
import rekaclient.module.HudModule;
import rekaclient.module.Module;
import rekaclient.module.Settings;

/** All the mods, in the order of the menu. */
public final class Mods {
    private final List<Module> list = new ArrayList<>();

    public final Counters.Combo combo;
    public final Counters.HitPing hitPing;
    public final Counters.OpponentReach opponentReach;
    public final Displays.Potions potions;
    public final Displays.Captions captions;
    public final Displays.Players players;
    public final Displays.Crosshair crosshair;
    public final Camera.Zoom zoom;
    public final Camera.Fov fov;
    public final Camera.DynamicFov dynamicFov;
    public final Camera.UpsideDown upsideDown;
    public final Camera.FreeLook freeLook;
    public final Camera.Cinematic cinematic;
    public final Camera.BowSensitivity bow;
    public final Camera.Sensitivity sensitivity;
    public final Camera.CalmBobbing calmBobbing;
    public final Camera.CalmHurt calmHurt;
    public final Scenery.Fullbright fullbright;
    public final Mood mood;
    public final Animations animations;
    public final Scenery.Time time;
    public final Scenery.Weather weather;
    public final Scenery.Tint fog, hurt, glint;
    public final Scenery.Nametag nametag;
    public final Scenery.BlockOutline blockOutline;
    public final Scenery.Hitbox hitbox;
    public final Scenery.ChunkBorder chunkBorder;
    public final Scenery.TntTimer tntTimer;
    public final Scenery.Rendering rendering;
    public final Scenery.ItemPhysics itemPhysics;
    public final Scenery.ViewModel viewModel;
    public final Scenery.Swing swing;
    public final Scenery.BlockHit blockHit;
    public final Scenery.Blur blur;
    public final Scenery.Saturation saturation;
    public final Scenery.Deepfry deepfry;
    public final Scenery.Depth depth;
    public final Controls.ClickLimit clickLimit;
    public final Controls.Wheel wheel;
    public final Controls.Lock lock;
    public final Controls.Hotbar hotbar;
    public final Social.AutoGg autoGg;
    public final Social.CompactChat compactChat;
    public final Social.Logger logger;
    public final Social.Nick nick;
    public final Social.GuiScale guiScale;
    public final Social.Background background;
    public final Waypoints waypoints;
    public final Part scoreboard, chat, hotbarPart, bossBar, title;
    public final Module clearChat, clearScoreboard;
    public final ClickGui menu;

    /** Only on or off. */
    private static final class Plain extends Module {
        Plain(String name, String description, String icon) { super(name, description, icon); }
    }

    public Mods() {
        java.util.function.Supplier<Game> game = Counters::game;

        // On the screen
        add(new Counters.Fps());
        add(new Counters.Cps());
        add(new Displays.Keystrokes());
        add(new Counters.Coordinates());
        add(new Counters.Ping());
        add(new Counters.Reach());
        combo = add(new Counters.Combo());
        potions = add(new Displays.Potions());
        add(new Displays.Direction());
        add(new Counters.Clock());
        add(new Displays.Items());
        add(new Counters.Arrows());
        add(new Counters.Totems());
        add(new Counters.Simple("Pot Counter", "Counts how much potions are in your inventory.", "potion", 0.55f, 0.98f, "{value} Pots", 0.7f, isEditing -> {
            int count = 0;
            for (String id : new String[]{"potion", "splash_potion", "lingering_potion"}) count += game.get().items.getOrDefault(id, 0);
            return String.valueOf(count);
        }));
        add(new Counters.Address());
        add(new Displays.Waila());
        add(new Displays.Players());
        add(new Displays.Doll());
        add(new Displays.Mousestrokes());
        add(new Displays.Breaking());
        add(new Counters.Simple("Speed Display", "Displays your current travel speed in blocks/second.", "speed", 0.01f, 0.58f, "{value} blocks/s", 0.8f,
            isEditing -> Counters.decimals(Math.sqrt(Math.pow(game.get().speedX, 2) + Math.pow(game.get().speedZ, 2)), 2)));
        add(new Counters.Pitch());
        add(new Counters.Experience());
        add(new Counters.Simple("Entity Counter", "Counts the entities in the surrounding area", "creeper", 0.01f, 0.74f, "Entities: {value}", 0.8f, isEditing -> String.valueOf(game.get().entityCount)));
        hitPing = add(new Counters.HitPing());
        opponentReach = add(new Counters.OpponentReach());
        add(new Counters.Simple("Memory", "Shows your current system RAM usage.", "memory", 0.99f, 0.42f, "MEM: {value}", 0.8f, isEditing -> Counters.memory()));
        add(new Counters.Simple("CPU Usage", "How busy your processor is, with everything that runs on your PC.", "memory", 0.99f, 0.5f, "CPU: {value}", 1, isEditing -> Counters.processor()));
        add(new Counters.Simple("Battery", "The battery of your laptop.", "fullbright", 0.99f, 0.68f, "Battery: {value}", 1, isEditing -> Displays.Battery.get()));
        add(new Counters.Date());
        add(new Counters.Stopwatch());
        add(new Counters.Countdown());
        add(new Counters.Session());
        add(new Counters.Record());
        add(new Counters.Notes());
        add(new Counters.FpsTest());
        add(new Displays.FpsGraph());
        captions = add(new Displays.Captions());

        // The view
        zoom = add(new Camera.Zoom());
        freeLook = add(new Camera.FreeLook());
        fov = add(new Camera.Fov());
        dynamicFov = add(new Camera.DynamicFov());
        add(new Camera.SnapLook());
        cinematic = add(new Camera.Cinematic());
        add(new Camera.AutoPerspective());
        upsideDown = add(new Camera.UpsideDown());
        calmBobbing = add(new Camera.CalmBobbing());
        calmHurt = add(new Camera.CalmHurt());
        bow = add(new Camera.BowSensitivity());
        sensitivity = add(new Camera.Sensitivity());

        // The world
        mood = add(new Mood());
        animations = add(new Animations());
        fullbright = add(new Scenery.Fullbright());
        time = add(new Scenery.Time());
        weather = add(new Scenery.Weather());
        fog = add(new Scenery.Tint("Fog Color", "Changes the color of the Minecraft fog.", "smoke", "Fog Color", 0x7c4dff, 0.6f));
        blockOutline = add(new Scenery.BlockOutline());
        hitbox = add(new Scenery.Hitbox());
        chunkBorder = add(new Scenery.ChunkBorder());
        waypoints = add(new Waypoints());
        tntTimer = add(new Scenery.TntTimer());
        nametag = add(new Scenery.Nametag());
        hurt = add(new Scenery.Tint("Hurt Color", "Change the color when you hit entities.", "hurt", "Color", 0x8a5cff, 0.65f));
        glint = add(new Scenery.Tint("Glint Color", "Change the glint color of enchanted items.", "sword", "Color", 0x8a5cff, 1));
        add(new Scenery.Particles());
        itemPhysics = add(new Scenery.ItemPhysics());
        rendering = add(new Scenery.Rendering());
        blur = add(new Scenery.Blur());
        saturation = add(new Scenery.Saturation());
        depth = add(new Scenery.Depth());
        add(new Displays.ScreenFilter());
        deepfry = add(new Scenery.Deepfry());

        // The hand and the fights
        viewModel = add(new Scenery.ViewModel());
        swing = add(new Scenery.Swing());
        blockHit = add(new Scenery.BlockHit());
        add(new Controls.InstantHurt());
        crosshair = add(new Displays.Crosshair());
        add(new Displays.LowHealth());
        add(new Displays.Hunger());
        add(new Displays.Durability());
        lock = add(new Controls.Lock());

        // The keys
        add(new Controls.Hold("Toggle Sprint", "Automatically sprints for you!!!", "auto_sprint", Control.SPRINT, "Sprinting", 0.985f));
        add(new Controls.Hold("Toggle Sneak", "No need to hold down your sneak key.", "slowly", Control.SNEAK, "Sneaking", 0.94f));
        add(new Controls.NullMovement());
        add(new Controls.Handling());
        clickLimit = add(new Controls.ClickLimit());
        wheel = add(new Controls.Wheel());
        add(new Controls.Hotkeys("Text Hotkey", "Send something in chat with a click of a button!", "GG", false));
        add(new Controls.Hotkeys("Command Hotkey", "Send command with a click of a button!", "/spawn", true));

        // The chat, the players and the interface of the game
        autoGg = add(new Social.AutoGg());
        compactChat = add(new Social.CompactChat());
        logger = add(new Social.Logger());
        add(new Social.Deaths());
        add(new Social.Notifier());
        nick = add(new Social.Nick());
        add(new Social.Skin());
        scoreboard = add(new Part("Movable Scoreboard", "Ability to move the scoreboard.", 0.88f, 0.35f, 0.12f, 0.3f));
        chat = add(new Part("Movable Chat", "Ability to move the chat.", 0, 0.7f, 0.33f, 0.2f));
        hotbarPart = add(new Part("Movable Hotbar", "Ability to move the hotbar.", 0.36f, 0.9f, 0.28f, 0.1f));
        bossBar = add(new Part("Movable Bossbar", "Ability to move the boss bar.", 0.4f, 0.01f, 0.2f, 0.04f));
        title = add(new Part("Movable Title", "Ability to move the titles.", 0.35f, 0.33f, 0.3f, 0.2f));
        clearChat = add(new Plain("Clear Chat", "Clears the chat's background", "clearbg"));
        clearScoreboard = add(new Plain("Clear Scoreboard", "Clears the scoreboard from the screen.", "clearbg"));
        hotbar = add(new Controls.Hotbar());
        guiScale = add(new Social.GuiScale());
        background = add(new Social.Background());

        // For fun
        add(new Controls.Twerk());
        add(new Displays.Dvd());
        add(new Displays.Meds());

        menu = new ClickGui();
        players = (Displays.Players) find("Tab List");
    }

    private <T extends Module> T add(T module) {
        list.add(module);
        return module;
    }

    public List<Module> all() { return Collections.unmodifiableList(list); }

    public Module find(String name) {
        for (Module module : list) if (module.name.equals(name)) return module;
        return null;
    }

    /** What a new player sees: a few useful mods. */
    public void startWithUsual() {
        for (Module module : list) {
            module.turn(false);
            module.isFavorite = false;
            module.reset();
        }
        for (String name : new String[]{"FPS", "CPS", "Keystrokes", "Zoom", "FreeLook", "Toggle Sprint", "Modern Handling"}) find(name).turn(true);
        for (Module module : list) if (module.isUsual()) module.turn(true);
    }

    public Settings write() {
        Settings settings = new Settings();
        Module.Storage.write(menu, settings.section(menu.name));
        for (Module module : list) {
            Settings.Section section = settings.section(module.name);
            section.put("on", module.isOn() ? "1" : "0");
            if (module.isFavorite) section.put("favorite", "1");
            Module.Storage.write(module, section);
        }
        return settings;
    }

    public void read(Settings settings) {
        Module.Storage.read(menu, settings.section(menu.name));
        for (Module module : list) {
            Settings.Section section = settings.section(module.name);
            boolean isOn = section.get("on") == null ? module.isUsual() : section.is("on");
            if (!isOn) module.turn(false);
            Module.Storage.read(module, section);
            module.isFavorite = section.is("favorite");
            module.turn(isOn);
        }
    }

    public boolean isHud(Module module) { return module instanceof HudModule; }
}
