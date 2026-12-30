package rekaclient.mods;

import rekaclient.Reka;
import rekaclient.draw.Canvas;
import rekaclient.game.Game;
import rekaclient.game.Key;
import rekaclient.module.Module;
import rekaclient.module.Option;

/** The mods that change what the player sees and how the mouse turns the head. */
public final class Camera {
    private Camera() {}

    private static Game game() { return Reka.game; }

    /** Black bars above and below, like at the cinema. */
    private static final class Bars {
        final Option.Toggle isOn;
        final Option.Slider height;
        final Option.Color color;

        Bars(Option.Toggle isOn, Option.Slider height, Option.Color color) {
            this.isOn = isOn;
            this.height = height;
            this.color = color;
            height.when(() -> isOn.isOn);
            color.when(() -> isOn.isOn);
        }

        void draw(Canvas canvas, float shown) {
            if (!isOn.isOn || shown <= 0) return;
            float high = canvas.height() * height.value / 2 * shown;
            canvas.rect(0, 0, canvas.width(), high, color.get());
            canvas.rect(0, canvas.height() - high, canvas.width(), high, color.get());
        }
    }

    public static final class Zoom extends Module {
        private static final float USUAL = 30;
        private final Option.Bind key;
        private final Option.Toggle scrolls, isToggled, isInstant, keepsLevel, hidesHand, hidesModules, isSlow, isSmooth;
        private final Option.Slider step, speed, slowness, smoothness;
        private final Bars bars;
        private boolean isZooming;
        private float level = USUAL, shown; // The field of view that is wanted, and how much of it is there
        private float field = USUAL;

        Zoom() {
            super("Zoom", "Allows you to see distant places.", "magnify");
            title("Main");
            key = bind("Keybind", "", Key.C);
            scrolls = toggle("Use Scroll", "Allows to adjust zoom with scroll wheel.", true);
            step = slider("Modifier", "How much to Zoom each time you scroll.", 10, 1, 30);
            step.when(() -> scrolls.isOn);
            keepsLevel = toggle("Save Modifier", "Saves the last zoom amount.", true);
            keepsLevel.when(() -> scrolls.isOn);
            isToggled = toggle("Toggle Zoom", "No need to hold the keybind to zoom.", false);
            isInstant = toggle("Disable Animation", "The animation when you zoom", false);
            speed = slider("Animation Speed", "", 0.2f, 0.02f, 0.4f);
            speed.when(() -> !isInstant.isOn);
            title("Screen");
            hidesHand = toggle("Hide Hand", "Hide hand when zooming.", true);
            hidesModules = toggle("Hide Modules", "Hides other modules when zooming.", false);
            bars = new Bars(toggle("Cinematic Bars", "", false), slider("Cinematic Bar Height", "", 0.2f, 0, 0.8f), color("Cinematic Bar Color", "", 0x000000, 1));
            title("Mouse");
            isSlow = toggle("Low Sensitivity", "Lower sensitivity when in zoom.", true);
            slowness = slider("Low Sensitivity Strength", "", 1, 0, 1);
            slowness.when(() -> isSlow.isOn);
            isSmooth = toggle("Enable Cinematic Camera", "Whether to use cinematic camera on zoom or not", false);
            smoothness = slider("Smoothing", "", 8, 0.5f, 10);
            smoothness.when(() -> isSmooth.isOn);
        }

        @Override protected void stop() {
            isZooming = false;
            shown = 0;
        }

        @Override public void key(Key pressed, boolean isDown) {
            if (!key.is(pressed) || isToggled.isOn && !isDown) return;
            isZooming = isToggled.isOn ? !isZooming : isDown;
            if (isZooming && !keepsLevel.isOn) level = USUAL;
        }

        @Override public void frame(double time, float step) {
            if (isZooming && !isToggled.isOn && !game().isDown(key.key)) isZooming = false; // It was released in a menu
            float by = isInstant.isOn ? 1 : 1 - (float) Math.exp(-step * 60 * speed.value);
            shown += ((isZooming ? 1 : 0) - shown) * by;
            if (Math.abs((isZooming ? 1 : 0) - shown) < 0.001f) shown = isZooming ? 1 : 0;
            field += (level - field) * by;
        }

        public boolean isShown() { return shown > 0.01f; }
        public boolean hidesHand() { return isOn() && isShown() && hidesHand.isOn; }
        public boolean hidesModules() { return isOn() && isShown() && hidesModules.isOn; }
        public boolean isSmooth() { return isOn() && isZooming && isSmooth.isOn; }
        public float smoothness() { return smoothness.value; }

        /** True when the wheel does nothing else. */
        public boolean scroll(double by) {
            if (!isOn() || !isZooming || !scrolls.isOn) return false;
            level = Math.max(1, Math.min(110, level - (float) Math.signum(by) * Math.min(step.value, level > step.value || by < 0 ? step.value : level / 2)));
            return true;
        }

        float fov(float usual) { return isOn() ? usual + (Math.min(field, usual) - usual) * shown : usual; }

        float slow(float usual) { return !isOn() || !isSlow.isOn ? 1 : 1 + (Math.min(field, usual) / usual - 1) * shown * slowness.value; }

        @Override public void draw(Canvas canvas, double time) { bars.draw(canvas, shown); }
    }

    public static final class Fov extends Module {
        private final Option.Slider fov;
        private final Option.Toggle changesHand;

        Fov() {
            super("FOV Changer", "Change your FOV beyond Minecraft's limits.", "field-of-view");
            title("Main");
            fov = slider("FOV Value", "", 90, 1, 170);
            changesHand = toggle("Affect Hand Size", "Keep normal hand size or not.", false);
        }

        float fov(float usual) { return isOn() ? fov.value : usual; }
        public float hand(float usual) { return isOn() && changesHand.isOn ? fov.value : usual; }
    }

    public static final class DynamicFov extends Module {
        private final Option.Slider target, speed;
        private float shown;

        DynamicFov() {
            super("Java Dynamic FOV", "Chooses how the FOV changes while you run.", "magnify");
            title("Main");
            target = slider("Altered FOV target", "Target FOV when sprinting.", 100, 1, 170);
            speed = slider("Animation Speed", "Speed of FOV change.", 0.4f, 0.02f, 0.6f);
        }

        @Override public void frame(double time, float step) { shown += ((game().isSprinting ? 1 : 0) - shown) * (1 - (float) Math.exp(-step * 20 * speed.value)); }

        float fov(float usual) { return usual + (target.value - usual) * shown; }
    }

    public static final class UpsideDown extends Module {
        UpsideDown() { super("Upside Down", "No need to flip your monitor!!", "upside-down"); }
    }

    /** Looks behind for as long as the key is down. */
    public static final class SnapLook extends Module {
        private final Option.Bind key;
        private final Option.Toggle isToggled;
        private final Option.Choice mode;
        private int before = -1;

        SnapLook() {
            super("SnapLook", "Quickly look behind you.", "eye");
            title("Main");
            key = bind("Keybind", "", Key.V);
            isToggled = toggle("Togglable", "", false);
            mode = choice("Mode", "", "3rd Person front", PERSPECTIVES);
        }

        @Override protected void stop() { end(); }

        private void end() {
            if (before >= 0) game().setPerspective(before);
            before = -1;
        }

        @Override public void key(Key pressed, boolean isDown) {
            if (!key.is(pressed) || isToggled.isOn && !isDown) return;
            if (isDown && before < 0) {
                before = game().perspective;
                game().setPerspective(mode.index);
            } else {
                end();
            }
        }

        @Override public void tick() { if (before >= 0 && !isToggled.isOn && !game().isDown(key.key)) end(); }
    }

    /** The camera turns around the player, who still looks at the same place. */
    public static final class FreeLook extends Module {
        private final Option.Bind key;
        private final Option.Toggle isToggled;
        private final Option.Choice mode;
        private boolean isLooking;
        private int before;
        private float yaw, pitch;

        FreeLook() {
            super("FreeLook", "Freely move your camera in 3rd person mode while keeping the player rotation the same. Some servers do not allow it: it is off on Hypixel.", "freelook");
            title("Main");
            key = bind("Freelook Keybind", "", Key.LEFT_ALT);
            isToggled = toggle("Toggleable Mode", "Click to toggle or Hold to keep enabled", false);
            mode = choice("Freelook View Mode", "", "3rd Person back", PERSPECTIVES);
        }

        /** The rules of these servers forbid it. */
        private static boolean isForbidden() { return game().server.toLowerCase(java.util.Locale.ROOT).contains("hypixel"); }

        @Override protected void stop() { end(); }

        private void end() {
            if (isLooking) game().setPerspective(before);
            isLooking = false;
        }

        @Override public void key(Key pressed, boolean isDown) {
            if (!key.is(pressed) || isToggled.isOn && !isDown) return;
            if (!isLooking && isDown) {
                if (isForbidden()) {
                    Reka.notify("FreeLook is not allowed on this server");
                    return;
                }
                isLooking = true;
                before = game().perspective;
                yaw = game().yaw;
                pitch = game().pitch;
                game().setPerspective(mode.index);
            } else {
                end();
            }
        }

        @Override public void tick() { if (isLooking && !isToggled.isOn && !game().isDown(key.key)) end(); }

        public boolean isLooking() { return isOn() && isLooking; }
        public float yaw() { return yaw; }
        public float pitch() { return pitch; }

        void turn(double dx, double dy) {
            yaw += (float) (dx * 0.15);
            pitch = (float) Math.max(-90, Math.min(90, pitch + dy * 0.15));
        }
    }

    public static final class AutoPerspective extends Module {
        private final Option.Toggle whileGliding, whileSwimming, whileRiding;
        private final Option.Choice gliding, swimming, riding;
        private int before = -1;

        AutoPerspective() {
            super("Auto Perspective", "Changes your perspective on specific events.", "perspective");
            title("Main");
            whileGliding = toggle("Elytra", "Toggle to change perspective while using elytra to fly.", true);
            gliding = choice("Elytra Perspective", "Your perspective while using elytra to fly", "3rd Person back", PERSPECTIVES);
            gliding.when(() -> whileGliding.isOn);
            whileSwimming = toggle("Swimming", "Toggle to change perspective while swimming.", false);
            swimming = choice("Swimming Perspective", "Your perspective while swimming.", "3rd Person back", PERSPECTIVES);
            swimming.when(() -> whileSwimming.isOn);
            whileRiding = toggle("Riding", "Toggle to change perspective while riding a mob.", false);
            riding = choice("Riding Perspective", "Your perspective while riding a mob", "3rd Person back", PERSPECTIVES);
            riding.when(() -> whileRiding.isOn);
        }

        @Override protected void stop() {
            if (before >= 0) game().setPerspective(before);
            before = -1;
        }

        @Override public void tick() {
            Game game = game();
            int wanted = game.isGliding && whileGliding.isOn ? gliding.index : game.isSwimming && whileSwimming.isOn ? swimming.index : game.isRiding && whileRiding.isOn ? riding.index : -1;
            if (wanted >= 0 && before < 0) {
                before = game.perspective;
                game.setPerspective(wanted);
            } else if (wanted < 0) {
                stop();
            }
        }
    }

    /** The head follows the mouse with a delay. */
    public static final class Cinematic extends Module {
        private final Option.Bind key;
        private final Option.Toggle isToggled;
        private final Option.Slider smoothness;
        private final Bars bars;
        private boolean isActive;

        Cinematic() {
            super("Cinematic Camera", "Smooth Cinema-like Camera Movement", "cinematiccamera");
            title("Main");
            key = bind("Keybind", "Without a key, it is always there.", Key.NONE);
            isToggled = toggle("Toggle", "Press once to start, once more to stop.", true);
            smoothness = slider("Smoothing", "", 8, 0.5f, 10);
            bars = new Bars(toggle("Cinematic Bars", "", false), slider("Cinematic Bar Height", "", 0.2f, 0, 0.8f), color("Cinematic Bar Color", "", 0x000000, 1));
        }

        @Override public void key(Key pressed, boolean isDown) { if (key.is(pressed) && (isDown || !isToggled.isOn)) isActive = isToggled.isOn ? !isActive : isDown; }

        boolean isActive() { return isOn() && (key.key == Key.NONE || isActive); }
        float smoothness() { return smoothness.value; }
        @Override public void draw(Canvas canvas, double time) { bars.draw(canvas, isActive() ? 1 : 0); }
    }

    public static final class BowSensitivity extends Module {
        private final Option.Toggle isUniform;
        private final Option.Slider both, horizontal, vertical;

        BowSensitivity() {
            super("Bow Sensitivity", "Lowers sensitivity when aiming with a bow", "bow_sens");
            title("Main");
            isUniform = toggle("Lower Sensitivity Uniformly", "Decreases the sensitivity of the X and Y axes to the same extent.", true);
            both = slider("Percentage", "Lowers sensitivity by this much percentage.", 30, 1, 99);
            both.when(() -> isUniform.isOn);
            horizontal = slider("Percentage X", "Lowers X axis sensitivity by this much percentage.", 30, 1, 99);
            vertical = slider("Percentage Y", "Lowers Y axis sensitivity by this much percentage.", 30, 1, 99);
            when(here() - 2, () -> !isUniform.isOn);
        }

        float by(boolean isVertical) { return !isOn() || !game().isAiming ? 1 : 1 - (isUniform.isOn ? both : isVertical ? vertical : horizontal).value / 100; }
    }

    public static final class Sensitivity extends Module {
        private final Option.Slider by;

        Sensitivity() {
            super("Sens Multiplier", "Multiplies mouse sensitivity", "multiplier");
            title("Main");
            by = slider("Sensitivity Multiplier", "Multiplies your mouse sensitivity by this amount.", 1, 0.1f, 8);
        }

        float by() { return isOn() ? by.value : 1; }
    }

    public static final class CalmBobbing extends Module {
        CalmBobbing() { super("Minimal View Bobbing", "Prevent camera shake when view bobbing is on.", "eye"); }
    }

    public static final class CalmHurt extends Module {
        CalmHurt() { super("No Hurt Cam", "Disables hurt camera animation", "reach"); }
    }

    // ---------- What the game asks

    private static double restX, restY;

    /** The movement of the mouse since the last picture, in the units of the game. The result says how much the head turns. */
    public static double[] mouse(double dx, double dy, float step, float fov) {
        Mods mods = Reka.mods;
        float slow = mods.zoom.slow(fov) * mods.sensitivity.by();
        dx *= slow * mods.bow.by(false);
        dy *= slow * mods.bow.by(true);
        boolean isSmooth = mods.cinematic.isActive() || mods.zoom.isSmooth();
        if (isSmooth || restX != 0 || restY != 0) {
            restX += dx;
            restY += dy;
            float smoothness = mods.cinematic.isActive() ? mods.cinematic.smoothness() : mods.zoom.smoothness();
            double share = isSmooth ? 1 - Math.exp(-step * 30 / smoothness) : 1;
            dx = restX * share;
            dy = restY * share;
            restX -= dx;
            restY -= dy;
            if (Math.abs(restX) + Math.abs(restY) < 0.001) restX = restY = 0;
        }
        if (mods.freeLook.isLooking()) {
            mods.freeLook.turn(dx, dy);
            return new double[]{0, 0};
        }
        return new double[]{dx, dy};
    }

    /** The usual one comes from the options of the game, the other one also has its changes when the player runs or aims. */
    public static float fov(float usual, float changed) {
        Mods mods = Reka.mods;
        float share = usual <= 0 ? 1 : changed / usual, base = mods.fov.fov(usual);
        float fov = mods.dynamicFov.isOn() ? mods.dynamicFov.fov(base) : base * share;
        return Math.max(1, Math.min(179, mods.zoom.fov(fov)));
    }
}
