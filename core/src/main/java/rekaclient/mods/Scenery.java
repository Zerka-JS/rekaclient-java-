package rekaclient.mods;

import rekaclient.Reka;
import rekaclient.cosmetics.Colors;
import rekaclient.draw.Canvas;
import rekaclient.draw.WorldCanvas;
import rekaclient.game.Game;
import rekaclient.game.Key;
import rekaclient.module.Module;
import rekaclient.module.Option;

/** The mods that change how the world looks. */
public final class Scenery {
    private Scenery() {}

    private static Game game() { return Reka.game; }

    /** Draws in the world. */
    public interface InWorld {
        void draw(WorldCanvas canvas, double time);
    }

    public static final class Fullbright extends Module {
        public final Option.Slider brightness;

        Fullbright() {
            super("Fullbright", "No need for torches! Provides consistent and constant illumination. Effectively removing darkness and shadows.", "fullbright");
            title("Main");
            brightness = slider("Brightness", "", 100, 0, 100);
        }

        @Override protected void start() { game().reloadWorld(); }
        @Override protected void stop() { game().reloadWorld(); }

        /** From 0, as usual, to 1, everything is bright. */
        public float share() { return isOn() ? brightness.value / 100 : 0; }
    }

    public static final class Time extends Module {
        private final Option.Slider hour;

        Time() {
            super("Time Changer", "Changes the ingame time.", "time");
            title("Main");
            hour = slider("Time Slider", "The hour, from 0 to 24.", 12, 0, 24);
        }

        public long ticks() { return (Math.round(hour.value * 1000) + 18000) % 24000; }
    }

    public static final class Weather extends Module {
        public final Option.Slider rain, thunder;
        public final Option.Toggle isSnow;

        Weather() {
            super("Weather Changer", "Changes the weather ingame.", "cloudy");
            title("Main");
            rain = slider("Rain Intensity", "", 1, 0, 1);
            thunder = slider("Lightning Intensity", "", 0, 0, 1);
            isSnow = toggle("Snow", "", false);
            isSnow.when(() -> rain.value > 0);
        }
    }

    /** A mod with only one color. */
    public static final class Tint extends Module {
        public final Option.Color color;

        Tint(String name, String description, String icon, String option, int rgb, float opacity) {
            super(name, description, icon);
            title("Main");
            color = color(option, "", rgb, opacity);
        }
    }

    /** The marks of the damage and the color of the glint do not need more than a color. The fog can also be nearer. */
    public static final class Nametag extends Module {
        public final Option.Toggle showsOwn;
        public final Option.Color text, background;

        Nametag() {
            super("Nametag", "Shows your nametag for you while in 3rd person mode.", "nametag");
            title("Main");
            showsOwn = toggle("Show Your Own Nametag", "", true);
            text = color("Text Color", "", 0xffffff, 1);
            background = color("Background Color", "", 0x000000, 0.25f);
        }
    }

    public static final class BlockOutline extends Module implements InWorld {
        private final Option.Toggle hasLines, isLineSeen, hasFill, isFillSeen;
        private final Option.Color line, fill;
        private final Option.Slider width;

        BlockOutline() {
            super("Block Outline", "Changes the block outline color", "block");
            title("Outline");
            hasLines = toggle("Enabled", "", true);
            line = color("Color", "", 0xffffff, 1);
            width = slider("Width", "Thickness of the outline", 0.01f, 0.002f, 0.1f);
            isLineSeen = toggle("3D Outline", "Shows the outline through blocks", true);
            when(here() - 3, () -> hasLines.isOn);
            title("Overlay");
            hasFill = toggle("Enabled", "", true);
            fill = color("Color", "", 0xffffff, 0.2f);
            isFillSeen = toggle("3D Overlay", "Overlays the full block", false);
            when(here() - 2, () -> hasFill.isOn);
        }

        @Override public void draw(WorldCanvas canvas, double time) {
            for (double[] box : game().targetBoxes) {
                double more = 0.002;
                double[] b = {box[0] - more, box[1] - more, box[2] - more, box[3] + more, box[4] + more, box[5] + more};
                if (hasFill.isOn) fill(canvas, b, fill.get(), isFillSeen.isOn);
                if (hasLines.isOn) edges(canvas, b, width.value, line.get(), isLineSeen.isOn);
            }
        }
    }

    static void edges(WorldCanvas canvas, double[] b, float thickness, int color, boolean isSeenThrough) {
        for (int i = 0; i < 4; i++) {
            double x = b[(i & 1) * 3], y = b[1 + (i & 1) * 3], z = b[2 + (i >> 1) * 3], up = b[1 + (i >> 1) * 3];
            canvas.line(b[0], y, z, b[3], y, z, thickness, color, isSeenThrough);
            canvas.line(x, b[1], z, x, b[4], z, thickness, color, isSeenThrough);
            canvas.line(x, up, b[2], x, up, b[5], thickness, color, isSeenThrough);
        }
    }

    static void fill(WorldCanvas canvas, double[] b, int color, boolean isSeenThrough) {
        for (int i = 0; i < 2; i++) {
            double x = b[i * 3], y = b[1 + i * 3], z = b[2 + i * 3];
            canvas.quad(x, b[1], b[2], x, b[4], b[2], x, b[4], b[5], x, b[1], b[5], color, isSeenThrough);
            canvas.quad(b[0], y, b[2], b[3], y, b[2], b[3], y, b[5], b[0], y, b[5], color, isSeenThrough);
            canvas.quad(b[0], b[1], z, b[3], b[1], z, b[3], b[4], z, b[0], b[4], z, color, isSeenThrough);
        }
    }

    /** Shown for as long as the mod is on, or after a key. */
    private abstract static class Overlay extends Module implements InWorld {
        private Option.Bind key;
        private boolean isShown = true;

        Overlay(String name, String description, String icon) { super(name, description, icon); }

        final void keyOption() { key = bind("Keybind", "Shows it and hides it.", Key.NONE); }
        @Override public void key(Key pressed, boolean isDown) { if (isDown && key.is(pressed)) isShown = !isShown; }
        @Override protected void start() { isShown = true; }
        @Override public final void draw(WorldCanvas canvas, double time) { if (isShown) draw(canvas); }
        abstract void draw(WorldCanvas canvas);
    }

    public static final class Hitbox extends Overlay {
        private final Option.Toggle isFlat, hasEyes, hasLook, hasSelf, onlyPlayers;
        private final Option.Slider thickness, length;
        private final Option.Color box, eyes, look;

        Hitbox() {
            super("Hitbox", "Displays hitboxes of entities", "block");
            title("Main");
            keyOption();
            isFlat = toggle("2D Mode", "You get 2D rectangles instead of cuboids.", false);
            onlyPlayers = toggle("Players Only", "", false);
            thickness = slider("Thickness", "Pretty much self-explanatory.", 1.1f, 0.1f, 5);
            hasEyes = toggle("Eye Line", "Shows a rectangle at eye level", true);
            hasLook = toggle("Look Direction", "Shows a line indicating where the entity is looking", true);
            length = slider("Look Line Length", "How far the line of sight extends", 2, 0.5f, 10);
            length.when(() -> hasLook.isOn);
            hasSelf = toggle("Show Self", "Shows your own hitbox when in third person", true);
            title("Colors");
            box = color("Hitbox", "", 0xffffff, 1);
            eyes = color("Eye Line", "", 0xff0000, 1);
            look = color("Look Direction", "", 0x0000ff, 1);
        }

        @Override void draw(WorldCanvas canvas) {
            Game game = game();
            float line = thickness.value * 0.012f;
            for (Game.Entity entity : game.entities) {
                if (entity.isInvisible || entity.isSelf && (game.perspective == 0 || !hasSelf.isOn) || onlyPlayers.isOn && !entity.isPlayer) continue;
                double half = entity.width / 2, top = entity.y + entity.height, level = entity.y + entity.eyes;
                if (isFlat.isOn) {
                    double dx = entity.z - game.eyeZ, dz = game.eyeX - entity.x, size = Math.max(0.001, Math.hypot(dx, dz)); // Across what the player sees
                    dx *= half / size;
                    dz *= half / size;
                    double ax = entity.x - dx, az = entity.z - dz, bx = entity.x + dx, bz = entity.z + dz;
                    canvas.line(ax, entity.y, az, bx, entity.y, bz, line, box.get(), false);
                    canvas.line(ax, top, az, bx, top, bz, line, box.get(), false);
                    canvas.line(ax, entity.y, az, ax, top, az, line, box.get(), false);
                    canvas.line(bx, entity.y, bz, bx, top, bz, line, box.get(), false);
                } else {
                    edges(canvas, new double[]{entity.x - half, entity.y, entity.z - half, entity.x + half, top, entity.z + half}, line, box.get(), false);
                }
                if (!entity.isAlive) continue;
                if (hasEyes.isOn && !isFlat.isOn) {
                    double x0 = entity.x - half, x1 = entity.x + half, z0 = entity.z - half, z1 = entity.z + half;
                    canvas.line(x0, level, z0, x1, level, z0, line, eyes.get(), false);
                    canvas.line(x1, level, z0, x1, level, z1, line, eyes.get(), false);
                    canvas.line(x1, level, z1, x0, level, z1, line, eyes.get(), false);
                    canvas.line(x0, level, z1, x0, level, z0, line, eyes.get(), false);
                }
                if (hasLook.isOn) canvas.line(entity.x, level, entity.z, entity.x + entity.lookX * length.value, level + entity.lookY * length.value, entity.z + entity.lookZ * length.value, line, look.get(), false);
            }
        }
    }

    public static final class ChunkBorder extends Overlay {
        private final Option.Slider horizontal, vertical;
        private final Option.Color middle, near, corner;

        ChunkBorder() {
            super("Chunk Border", "Shows where the chunks end.", "chunkborder");
            title("Main");
            keyOption();
            horizontal = whole("Horizontal Line Spacing", "", 4, 1, 16);
            vertical = whole("Vertical Line Spacing", "", 4, 1, 20);
            title("Colors");
            middle = color("Main Line Color", "", 0xffff00, 1);
            near = color("Adjacent Chunks Line Color", "", 0xff0000, 1);
            corner = color("Corner Line Color", "", 0x0000ff, 1);
        }

        @Override void draw(WorldCanvas canvas) {
            Game game = game();
            double x = Math.floor(game.x / 16) * 16, z = Math.floor(game.z / 16) * 16, low = game.lowest, high = game.highest;
            float line = 0.02f;
            for (int i = -1; i <= 2; i++) for (int j = -1; j <= 2; j++)
                if (i < 0 || i > 1 || j < 0 || j > 1) canvas.line(x + i * 16, low, z + j * 16, x + i * 16, high, z + j * 16, line, near.get(), false);
            for (int i = 0; i < 16; i += horizontal.whole()) {
                int color = i == 0 ? corner.get() : middle.get();
                canvas.line(x + i, low, z, x + i, high, z, line, color, false);
                canvas.line(x + 16, low, z + i, x + 16, high, z + i, line, color, false);
                canvas.line(x + 16 - i, low, z + 16, x + 16 - i, high, z + 16, line, color, false);
                canvas.line(x, low, z + 16 - i, x, high, z + 16 - i, line, color, false);
            }
            double from = Math.max(low, Math.floor((game.y - 48) / 16) * 16);
            for (double y = from; y <= Math.min(high, game.y + 48); y += vertical.value) {
                int color = y % 16 == 0 ? corner.get() : middle.get();
                canvas.line(x, y, z, x + 16, y, z, line, color, false);
                canvas.line(x + 16, y, z, x + 16, y, z + 16, line, color, false);
                canvas.line(x + 16, y, z + 16, x, y, z + 16, line, color, false);
                canvas.line(x, y, z + 16, x, y, z, line, color, false);
            }
        }
    }

    /** The seconds that are left, above each lit TNT. */
    public static final class TntTimer extends Module {
        private final Option.Text format;
        private final Option.Slider decimals, high, middle;
        private final Option.Color highColor, middleColor, lowColor;

        TntTimer() {
            super("TNT Timer", "Shows a countdown until TNT explodes", "time");
            title("Main");
            format = text("Format", "Use {value} as placeholder for seconds.", "{value} s");
            decimals = whole("Decimal Places", "0 to 3 digits.", 2, 0, 3);
            high = slider("High Threshold (s)", ">= this seconds uses High color.", 2.5f, 0, 10);
            middle = slider("Mid Threshold (s)", ">= this and < High uses Mid color.", 1, 0, 10);
            title("Colors");
            highColor = color("High Color", "", 0x55ff55, 1);
            middleColor = color("Mid Color", "", 0xffaa00, 1);
            lowColor = color("Low Color", "", 0xff5555, 1);
        }

        @Override public void draw(Canvas canvas, double time) {
            for (Game.Entity entity : game().entities) {
                if (entity.fuse < 0) continue;
                float[] place = game().project(entity.x, entity.y + entity.height + 0.5, entity.z);
                double distance = Math.sqrt(Math.pow(entity.x - game().eyeX, 2) + Math.pow(entity.y - game().eyeY, 2) + Math.pow(entity.z - game().eyeZ, 2));
                if (place == null || distance > 64) continue;
                float left = entity.fuse / 20f, size = (float) Math.max(canvas.height() * 0.012, Math.min(canvas.height() * 0.035, canvas.height() * 0.18 / distance));
                String text = format.value.replace("{value}", Counters.decimals(left, decimals.whole()));
                float width = Canvas.textWidth(text, size, true) + size;
                canvas.round(place[0] - width / 2, place[1] - size * 0.75f, width, size * 1.5f, size * 0.3f, 0x80000000);
                canvas.text(text, place[0], place[1], size, true, (left >= high.value ? highColor : left >= middle.value ? middleColor : lowColor).get(), Canvas.CENTER);
            }
        }
    }

    /** Parts of the game that can be left out. */
    public static final class Rendering extends Module {
        public final Option.Toggle sky, entities, blockEntities, particles, terrain, weather, hand, hud;

        Rendering() {
            super("Render Option", "Change the way how the game is rendered.", "renderoptions");
            title("Main");
            sky = toggle("Render Sky", "Look up and see the difference.", true);
            entities = toggle("Render Entities", "Animals, monsters, items and more.", true);
            blockEntities = toggle("Render Block Entities", "Chests, shulker boxes, etc.", true);
            particles = toggle("Render Particles", "", true);
            terrain = toggle("Render Terrain", "Not worth disabling.", true);
            weather = toggle("Render Weather", "", true);
            hand = toggle("Render Item In Hand", "", true);
            hud = toggle("Render HUD", "F1, but the mods stay.", true);
        }

        /** False when this part is left out. */
        public boolean shows(Option.Toggle part) { return !isOn() || part.isOn; }
    }

    public static final class Particles extends Module {
        private final Option.Slider intensity;
        private final Option.Toggle always;

        Particles() {
            super("Particle Multiplier", "Particles go brrrrr", "multiplier");
            title("Main");
            intensity = whole("Intensity", "How many times more stars when you hit something.", 3, 1, 20);
            always = toggle("Normal Hit Crit", "Multiply crit particles on normal hits too.", true);
        }

        @Override public void attack(Game.Hit hit) {
            Game game = game();
            boolean isCritical = !game.isOnGround && game.speedY < 0 && !game.isFlying && !game.isRiding && !game.isSprinting;
            if (hit.isAlive && (isCritical || always.isOn)) game.showCritical(hit.entity, intensity.whole());
        }
    }

    public static final class ItemPhysics extends Module {
        public final Option.Slider speed, offset;
        public final Option.Toggle keepsTurning;

        ItemPhysics() {
            super("Item Physics", "Changes rotation behavior of dropped items", "item-physics");
            title("Main");
            speed = slider("Speed", "How fast they turn while they fall.", 8, 1, 15);
            offset = slider("Item Y Offset", "Vertical offset", 0, -0.5f, 0.5f);
            keepsTurning = toggle("Smooth Rotations", "", true);
        }

        /** The turns of an item, in degrees: around the vertical, then to lie down. The age is in ticks. */
        public float[] turns(int id, float age, boolean isOnGround) {
            float start = id * 137.5f % 360, fall = isOnGround || !keepsTurning.isOn ? 0 : age * speed.value * 2;
            return new float[]{start, 90 + fall};
        }
    }

    /** The place of the item in the hand. */
    public static final class ViewModel extends Module {
        public final Option.Slider fov, moveX, moveY, moveZ, turnX, turnY, turnZ, scaleX, scaleY, scaleZ;

        ViewModel() {
            super("View Model", "Allows you to modify how item in hand looks.", "eye");
            title("Main");
            fov = slider("Item FOV", "Changes the FOV appearance of the item.", 70, 10, 170);
            title("Position");
            moveX = slider("Position X", "Moves the item left/right", 0, -4, 4);
            moveY = slider("Position Y", "Moves the item up/down", 0, -4, 4);
            moveZ = slider("Position Z", "Moves the item forward/backward", 0, -4, 4);
            title("Rotation");
            turnX = slider("Rotation X", "Rotates around the X axis (pitch)", 0, -180, 180);
            turnY = slider("Rotation Y", "Rotates around the Y axis (yaw)", 0, -180, 180);
            turnZ = slider("Rotation Z", "Rotates around the Z axis (roll)", 0, -180, 180);
            title("Scale");
            scaleX = slider("Scale X", "Changes the scale in the X axis", 1, 0.1f, 3);
            scaleY = slider("Scale Y", "Changes the scale in the Y axis", 1, 0.1f, 3);
            scaleZ = slider("Scale Z", "Changes the scale in the Z axis", 1, 0.1f, 3);
        }
    }

    public static final class Swing extends Module {
        private final Option.Slider speed;
        public final Option.Slider angle;
        public final Option.Toggle isFlux;

        Swing() {
            super("Swing Animations", "Customizable swing animations", "sword");
            title("Main");
            speed = slider("Swing Speed", "Controls the speed of swing animations", 1, 0.1f, 3);
            angle = slider("Swing Angle", "Adjusts the swing rotation angle in degrees", 80, -180, 180);
            isFlux = toggle("Flux Swing", "The item turns without moving away.", false);
        }

        /** How many ticks a swing takes. */
        public int ticks(int usual) { return isOn() ? Math.max(1, Math.round(usual / speed.value)) : usual; }
    }

    public static final class BlockHit extends Module {
        BlockHit() { super("Block Hit", "The sword goes up when you hold the right button, as in the old versions, and you can still see your hits (visual only)", "sword"); }
    }

    // ---------- After the picture is drawn

    /** How far the light of the knives goes, in parts of the height of the screen. */
    public static final float THIN_GLOW = 0.011f, WIDE_GLOW = 0.045f;

    public static final class Blur extends Module {
        private final Option.Slider intensity;

        Blur() {
            super("Motion Blur", "Make fast movements appear smoother and more realistic by blurring the image slightly in the direction of motion.", "blur");
            title("Main");
            intensity = slider("Intensity", "Length of the trails.", 6, 0, 30);
        }

        /** How much of the last pictures stays, whatever the number of pictures per second is. */
        public float share(float step) { return !isOn() || intensity.value <= 0 ? 0 : (float) Math.min(0.96, Math.exp(-step * 180 / intensity.value)); }
    }

    public static final class Saturation extends Module {
        public final Option.Slider intensity;

        Saturation() {
            super("Saturation", "A filter to saturate or desaturate Minecraft.", "fullbright");
            title("Main");
            intensity = slider("Saturation Intensity", "0 is black and white, 1 is as usual.", 1.4f, 0, 3);
        }
    }

    public static final class Deepfry extends Module {
        Deepfry() { super("Deepfry", "Theres only one way to find out.", "frying-pan"); }
    }

    public static final class Depth extends Module {
        public final Option.Slider strength, range, focus;
        public final Option.Toggle isAutomatic;

        Depth() {
            super("Depth Of Field", "What is far away becomes blurry.", "dof");
            title("Main");
            isAutomatic = toggle("Auto Focus", "Automatically focus on what you're looking at", true);
            focus = slider("Focus", "Adjust what distance is in focus, in blocks", 8, 1, 100);
            focus.when(() -> !isAutomatic.isOn);
            strength = slider("Strength", "How strong the effect is", 1, 0.1f, 3);
            range = slider("Range", "How wide the focused area is", 1, 0.1f, 5);
        }
    }

    /** All that the shader needs to change the colors: saturation, contrast, steps. */
    public static float[] colorEffect() {
        Mods mods = Reka.mods;
        if (!mods.saturation.isOn() && !mods.deepfry.isOn()) return null;
        float saturation = mods.saturation.isOn() ? mods.saturation.intensity.value : 1;
        return mods.deepfry.isOn() ? new float[]{saturation * 3, 2.4f, 7} : new float[]{saturation, 1, 0};
    }

    static int opaque(int color) { return Colors.alpha(color) == 0 ? color | 0xff000000 : color; }
}
