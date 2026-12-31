package rekaclient.mods;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import rekaclient.Reka;
import rekaclient.cosmetics.Colors;
import rekaclient.cosmetics.Motion;
import rekaclient.draw.Canvas;
import rekaclient.game.Game;
import rekaclient.game.Key;
import rekaclient.module.HudModule;
import rekaclient.module.Module;
import rekaclient.module.Option;

/** The mods that draw something else than a text. */
public final class Displays {
    private Displays() {}

    private static Game game() { return Reka.game; }
    private static float ease(float t) { return t * t * (3 - 2 * t); }

    public static final class Keystrokes extends HudModule {
        private static final Game.Control[] KEYS = {Game.Control.FORWARD, Game.Control.LEFT, Game.Control.BACK, Game.Control.RIGHT, Game.Control.JUMP, Game.Control.ATTACK, Game.Control.USE};
        private final Option.Slider spacing, spaceHeight, speed, textScale;
        private final Option.Toggle hasMouse, hasSpace, hasCps, isKeyboard;
        private final Option.Color pressed, text, textPressed, wave;
        private final Option.Text left, right;
        private final float[] light = new float[KEYS.length], sunk = new float[KEYS.length]; // The second one is how far it was when it was released
        private final double[] pressedAt = new double[KEYS.length], releasedAt = new double[KEYS.length];
        private final boolean[] wasDown = new boolean[KEYS.length];
        private double last;

        Keystrokes() {
            super("Keystrokes", "Displays real-time information about your WASD and mouse inputs.", "keystrokes", 0.99f, 0.82f);
            title("Main");
            scaleOption(1);
            boxOptions(11);
            title("Keys");
            spacing = slider("Key Spacing", "", 1.63f, 0, 10);
            hasSpace = toggle("Spacebar", "", true);
            spaceHeight = slider("Spacebar Height", "", 0.55f, 0.2f, 1);
            spaceHeight.when(() -> hasSpace.isOn);
            speed = slider("Highlight Speed", "", 1, 0.1f, 10);
            title("Text");
            textScale = slider("Text Scale", "", 1, 0.1f, 2);
            isKeyboard = toggle("Real Names", "The letters of your own keyboard, such as ZQSD.", true);
            hasMouse = toggle("Show Mouse Buttons", "LMB & RMB", true);
            hasCps = toggle("Show CPS", "", true);
            hasCps.when(() -> hasMouse.isOn);
            left = text("LMB Text", "", "LMB");
            right = text("RMB Text", "", "RMB");
            when(here() - 2, () -> hasMouse.isOn);
            title("Colors");
            boxColors();
            pressed = color("Background Enabled", "", 0xfafafa, 0.55f);
            text = color("Text Disabled", "", 0xfafafa, 1);
            textPressed = color("Text Enabled", "", 0x201a30, 1);
            wave = color("Wave Color", "Of the keys that are pressed, with the mod Reka Animations.", 0x7c4dff, 0.95f);
            java.util.Arrays.fill(pressedAt, -9);
            java.util.Arrays.fill(releasedAt, -9);
        }

        private float key() { return unit(0.052f * scale.value); }
        private float gap() { return unit(spacing.value * scale.value / 700); }

        @Override protected float[] measure(boolean isEditing) {
            float key = key(), gap = gap(), height = 2 * key + gap;
            if (hasMouse.isOn) height += key + gap;
            if (hasSpace.isOn) height += key * spaceHeight.value + gap;
            return new float[]{Math.round(3 * key + 2 * gap), Math.round(height)};
        }

        @Override protected void drawAt(Canvas canvas, float x, float y, float width, float height, boolean isEditing, double time) {
            float step = (float) Math.min(0.1, Math.max(0, time - last));
            last = time;
            for (int i = 0; i < KEYS.length; i++) {
                boolean isDown = game().isDown(KEYS[i]);
                float wanted = isDown ? 1 : 0, move = step * 9 * speed.value;
                light[i] += Math.max(-move, Math.min(move, wanted - light[i]));
                if (isDown && !wasDown[i]) {
                    pressedAt[i] = time;
                } else if (!isDown && wasDown[i]) {
                    sunk[i] = Math.max(0.6f, Motion.out((float) (time - pressedAt[i]) / 0.07f)); // Even a very short press is seen
                    releasedAt[i] = time;
                }
                wasDown[i] = isDown;
            }
            isLively = Reka.mods.animations.hasKeys();
            now = time;
            float key = key(), gap = gap(), half = (width - gap) / 2;
            draw(canvas, 0, x + key + gap, y, key, key, "W", null);
            draw(canvas, 1, x, y + key + gap, key, key, "A", null);
            draw(canvas, 2, x + key + gap, y + key + gap, key, key, "S", null);
            draw(canvas, 3, x + 2 * (key + gap), y + key + gap, key, key, "D", null);
            y += 2 * (key + gap);
            if (hasMouse.isOn) {
                draw(canvas, 5, x, y, half, key, left.value, Counters.LEFT);
                draw(canvas, 6, x + half + gap, y, half, key, right.value, Counters.RIGHT);
                y += key + gap;
            }
            if (hasSpace.isOn) draw(canvas, 4, x, y, width, key * spaceHeight.value, null, null);
        }

        private boolean isLively;
        private double now;

        private void draw(Canvas canvas, int index, float x, float y, float width, float height, String name, Counters.Clicks clicks) {
            if (isLively) {
                float in = Motion.out((float) (now - pressedAt[index]) / 0.07f), sinks = wasDown[index] ? in : sunk[index] * (1 - Motion.spring((float) (now - releasedAt[index])));
                canvas.zoom(1 - 0.09f * sinks, x + width / 2, y + height / 2);
            }
            float shown = isLively ? 0 : ease(light[index]);
            box(canvas, x, y, width, height, Colors.mix(background.get(), pressed.get(), shown));
            if (isLively) wave(canvas, index, x, y, width, height);
            int color = Colors.mix(text.get(), textPressed.get(), shown);
            float middle = x + width / 2, size = key() * 0.38f * textScale.value;
            if (name == null) {
                float line = Math.max(1, key() * 0.05f);
                canvas.round(middle - width * 0.16f, y + height / 2 - line / 2, width * 0.32f, line, line / 2, color);
            } else if (clicks != null && hasCps.isOn) {
                canvas.text(name, middle, y + height * 0.36f, size * 0.95f, false, color, Canvas.CENTER);
                canvas.text(clicks.perSecond() + " CPS", middle, y + height * 0.72f, size * 0.62f, false, color, Canvas.CENTER);
            } else {
                String shownName = clicks == null && isKeyboard.isOn ? game().label(game().keyOf(KEYS[index])) : name;
                canvas.text(shownName, middle, y + height / 2, Canvas.fit(shownName, width * 0.8f, size, false), false, color, Canvas.CENTER);
            }
            if (isLively) canvas.zoom(1, 0, 0);
        }

        /** It starts in the middle of the key and fills it. A part of it stays while the key is down. */
        private void wave(Canvas canvas, int index, float x, float y, float width, float height) {
            float age = (float) (now - pressedAt[index]), kept = 0.45f * (wasDown[index] ? 1 : 1 - Motion.ease((float) (now - releasedAt[index]) / 0.25f));
            float light = Math.max(kept, age < 0.55f ? 1 - Motion.ease(age / 0.55f) : 0);
            if (light <= 0.004f) return;
            float reach = Motion.out(age / 0.5f) * width * 1.05f, wide = Math.min(width, reach), high = Math.min(height, reach);
            float corner = Motion.mix(Math.min(reach, height) / 2, corner(height), Motion.clamp((reach / height - 1) / 0.6f)), left = x + (width - wide) / 2, top = y + (height - high) / 2;
            canvas.round(left, top, wide, high, corner, Colors.fade(wave.get(), light));
            float edge = Math.max(1.5f, unit(0.003f) * scale.value);
            if (age < 0.5f && high > 3 * edge) canvas.border(left, top, wide, high, corner, edge, Colors.fade(0xffe1d2ff, 0.9f * (1 - Motion.ease(age / 0.5f))));
        }
    }

    public static final class Mousestrokes extends HudModule {
        private final Option.Color cursor;
        private float lastYaw, lastPitch, moveX, moveY;

        Mousestrokes() {
            super("Mouse Strokes", "Visualizes your camera/mouse movement.", "cursor", 0.87f, 0.82f);
            title("Main");
            scaleOption(1);
            boxOptions(11);
            title("Colors");
            boxColors();
            cursor = color("Cursor Color", "", 0xffffff, 1);
        }

        @Override public void frame(double time, float step) {
            float yaw = (game().yaw - lastYaw) % 360, pitch = game().pitch - lastPitch, rest = (float) Math.exp(-step * 9);
            lastYaw = game().yaw;
            lastPitch = game().pitch;
            if (Math.abs(yaw) < 90) moveX = (moveX + yaw * 0.04f) * rest;
            moveY = (moveY + pitch * 0.04f) * rest;
        }

        @Override protected float[] measure(boolean isEditing) {
            float size = Math.round(unit(0.11f * scale.value));
            return new float[]{size, size};
        }

        @Override protected void drawAt(Canvas canvas, float x, float y, float width, float height, boolean isEditing, double time) {
            box(canvas, x, y, width, height);
            float length = Math.max(1, (float) Math.sqrt(moveX * moveX + moveY * moveY)), radius = width * 0.09f, room = width / 2 - radius * 1.5f;
            canvas.circle(x + width / 2 + moveX / length * room, y + height / 2 + moveY / length * room, radius, cursor.get());
        }
    }

    public static final class Direction extends HudModule {
        private static final String[] NAMES = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
        private final Option.Slider width, pixels, textScale;
        private final Option.Toggle hasScales, hasDegrees, hasWaypoints, hidesWithList, hasShadows;
        private final Option.Color cardinal, ordinal, degreesColor;

        Direction() {
            super("DirectionHUD", "Shows a compass showing your direction", "compass", 0.5f, 0.01f);
            title("Main");
            scaleOption(1);
            width = slider("Width", "", 0.4f, 0.1f, 1);
            pixels = slider("Pixels Per Degree", "", 3, 0.5f, 20);
            hidesWithList = toggle("Hide on TabList enable", "", true);
            hasScales = toggle("Show Scales", "Lines indicating N, E, S, W", true);
            hasShadows = toggle("Text Shadow", "", true);
            textScale = slider("Text Scale", "", 1, 0.3f, 3);
            hasDegrees = toggle("Show Degrees", "Display the exact angle (0-360)", true);
            hasWaypoints = toggle("Show Waypoints", "", true);
            title("Colors");
            cardinal = color("Cardinal Text Color", "", 0xfafafa, 1);
            ordinal = color("Ordinal Text Color", "", 0xb8b8b8, 1);
            degreesColor = color("Degrees Text Color", "", 0xffffff, 1);
        }

        @Override protected float[] measure(boolean isEditing) {
            if (hidesWithList.isOn && game().isPlayerListShown && !isEditing) return null;
            return new float[]{Math.round(width.value * game().width), Math.round(unit(0.075f * scale.value))};
        }

        private static float angle(float degrees) { return ((degrees % 360) + 540) % 360 - 180; }

        @Override protected void drawAt(Canvas canvas, float x, float y, float width, float height, boolean isEditing, double time) {
            float middle = x + width / 2, by = pixels.value * scale.value * game().height / 1080f, size = height * 0.3f * textScale.value;
            for (int degrees = 0; degrees < 360; degrees += 15) {
                float at = angle(degrees - game().yaw) * by, share = Math.abs(at) / (width / 2);
                if (share >= 1) continue;
                boolean isCardinal = degrees % 90 == 0, isNamed = degrees % 45 == 0;
                int color = Colors.fade((isCardinal ? cardinal : ordinal).get(), Math.min(1, (1 - share) * 2.5f));
                if (hasScales.isOn) canvas.rect(Math.round(middle + at), y, Math.max(1, Math.round(height * (isCardinal ? 0.035f : 0.02f))), height * (isNamed ? 0.2f : 0.12f), color);
                if (isNamed) write(canvas, NAMES[degrees / 45], middle + at, y + height * 0.42f, size * (isCardinal ? 1.15f : 0.8f), color);
            }
            if (hasWaypoints.isOn) for (Waypoints.Point point : Reka.mods.waypoints.visible()) {
                float at = angle((float) Math.toDegrees(Math.atan2(-(point.x + 0.5 - game().x), point.z + 0.5 - game().z)) - game().yaw) * by;
                if (Math.abs(at) < width / 2) canvas.circle(middle + at, y + height * 0.1f, height * 0.07f, 0xff000000 | point.color.rgb());
            }
            if (hasDegrees.isOn) write(canvas, String.valueOf(Math.round(((game().yaw + 180) % 360 + 360) % 360) % 360), middle, y + height * 0.84f, size, degreesColor.get());
        }

        private void write(Canvas canvas, String text, float x, float y, float size, int color) {
            float offset = Math.max(1, size * 0.07f);
            if (hasShadows.isOn) canvas.text(text, x + offset, y + offset, size, true, color & 0xff000000, Canvas.CENTER);
            canvas.text(text, x, y, size, true, color, Canvas.CENTER);
        }
    }

    public static final class Potions extends HudModule {
        private static final String[] ROMAN = {"", "", " II", " III", " IV", " V", " VI", " VII", " VIII", " IX", " X"};
        private final Option.Slider textScale, spacing;
        private final Option.Toggle isUpwards, hasText, hasName, isRoman, isTextLeft, hasTextShadow, hidesGame;
        private final Option.Color main, low;

        Potions() {
            super("PotionHUD", "Displays your potion effects", "potion", 0.01f, 0.55f);
            title("Main");
            scaleOption(1);
            isUpwards = toggle("Bottom Up Mode", "New effects appear ontop instead", false);
            spacing = slider("Spacing", "", 1, 0, 10);
            hidesGame = toggle("Hide the Icons of the Game", "In the corner of the screen.", true);
            title("Text");
            hasText = toggle("Show Text", "", true);
            int since = here();
            hasName = toggle("Show Effect Name", "Display the effect name alongside the icon", true);
            isRoman = toggle("Use roman numerals", "", true);
            textScale = slider("Text Size", "", 1, 0.3f, 3);
            isTextLeft = toggle("Text to the left", "", false);
            hasTextShadow = toggle("Text Shadow", "Displays a shadow under the text", true);
            when(since, () -> hasText.isOn);
            title("Colors");
            main = color("Main Color", "", 0xffffff, 1);
            low = color("Effect About to Expire", "", 0xff0000, 1);
        }

        public boolean hidesGame() { return isOn() && hidesGame.isOn; }

        private List<Game.Effect> effects(boolean isEditing) {
            List<Game.Effect> effects = game().effects;
            if (!effects.isEmpty() || !isEditing) return effects;
            Game.Effect example = new Game.Effect();
            example.id = "speed";
            example.name = "Speed";
            example.level = 2;
            example.ticks = 1234;
            return java.util.Collections.singletonList(example);
        }

        private String first(Game.Effect effect) {
            String level = effect.level <= 1 ? "" : isRoman.isOn && effect.level < ROMAN.length ? ROMAN[effect.level] : " " + effect.level;
            return hasName.isOn ? effect.name + level : level.trim();
        }

        private static String left(Game.Effect effect) {
            if (effect.ticks < 0) return "**:**";
            int seconds = effect.ticks / 20;
            return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
        }

        private float icon() { return unit(0.042f * scale.value); }
        private float gap() { return unit(0.008f * scale.value * spacing.value); }
        private float textSize() { return icon() * 0.42f * textScale.value; }

        @Override protected float[] measure(boolean isEditing) {
            List<Game.Effect> effects = effects(isEditing);
            if (effects.isEmpty()) return null;
            float widest = 0;
            if (hasText.isOn) for (Game.Effect effect : effects)
                widest = Math.max(widest, icon() * 0.25f + Math.max(Canvas.textWidth(first(effect), textSize(), true), Canvas.textWidth(left(effect), textSize(), false)));
            return new float[]{Math.round(icon() + widest), Math.round(effects.size() * (icon() + gap()) - gap())};
        }

        @Override protected void drawAt(Canvas canvas, float x, float y, float width, float height, boolean isEditing, double time) {
            float icon = icon(), row = icon + gap(), at = isUpwards.isOn ? y + height - icon : y;
            for (Game.Effect effect : effects(isEditing)) {
                float iconX = isTextLeft.isOn ? x + width - icon : x;
                if (effect.picture != null) canvas.item(effect.picture, iconX, at, icon, false);
                else canvas.icon("potion", iconX, at, icon, main.get());
                if (hasText.isOn) {
                    float textX = isTextLeft.isOn ? iconX - icon * 0.25f : iconX + icon * 1.25f, align = isTextLeft.isOn ? 1 : 0;
                    boolean isLow = effect.ticks >= 0 && effect.ticks < 200, isDark = isLow && effect.ticks / 5 % 2 == 1;
                    String first = first(effect);
                    if (!first.isEmpty()) write(canvas, first, textX, at + icon * 0.28f, true, main.get(), align);
                    write(canvas, left(effect), textX, at + icon * (first.isEmpty() ? 0.5f : 0.75f), false, isLow ? Colors.fade(low.get(), isDark ? 0.5f : 1) : Colors.fade(main.get(), 0.8f), align);
                }
                at += isUpwards.isOn ? -row : row;
            }
        }

        private void write(Canvas canvas, String text, float x, float y, boolean isBold, int color, float align) {
            float offset = Math.max(1, textSize() * 0.07f);
            if (hasTextShadow.isOn) canvas.text(text, x + offset, y + offset, textSize(), isBold, Colors.fade(0xff000000, 0.55f), align);
            canvas.text(text, x, y, textSize(), isBold, color, align);
        }
    }

    /** Counts the items that the player chooses. */
    public static final class Items extends HudModule {
        private final Option.Text names;
        private final Option.Toggle isVertical, hidesEmpty;
        private final Option.Slider spacing;
        private final Option.Color textColor;

        Items() {
            super("Item Counter", "Counts the items that you choose.", "multiplier", 0.4f, 0.85f);
            title("Items");
            names = text("Item Names", "Separated by commas: golden_apple, ender_pearl...", "golden_apple, ender_pearl, cobblestone");
            hidesEmpty = toggle("Hide When Zero", "Hides the counter when the item count is 0.", false);
            title("Main");
            scaleOption(1);
            isVertical = toggle("Vertical Group", "Switch between vertical and horizontal grouped layout.", false);
            spacing = slider("Group Spacing", "Spacing multiplier between grouped entries.", 1, 0, 5);
            title("Colors");
            textColor = color("Text Color", "", 0xfafafa, 1);
        }

        private Map<String, Integer> counts() {
            Map<String, Integer> counts = new LinkedHashMap<>();
            for (String part : names.value.split(",")) {
                String name = part.trim().toLowerCase(Locale.ROOT).replace("minecraft:", "").replace(' ', '_');
                int count = game().items.getOrDefault(name, 0);
                if (!name.isEmpty() && (count > 0 || !hidesEmpty.isOn)) counts.put(name, count);
            }
            return counts;
        }

        private float icon() { return unit(0.042f * scale.value); }
        private float cell() { return icon() * (1.9f + 0.3f * spacing.value); }
        private float row() { return icon() * (1 + 0.12f * spacing.value); }

        @Override protected float[] measure(boolean isEditing) {
            int count = counts().size();
            if (count == 0) return null;
            return isVertical.isOn ? new float[]{Math.round(icon() * 1.9f), Math.round(count * row())} : new float[]{Math.round(count * cell()), Math.round(icon())};
        }

        @Override protected void drawAt(Canvas canvas, float x, float y, float width, float height, boolean isEditing, double time) {
            float icon = icon();
            for (Map.Entry<String, Integer> entry : counts().entrySet()) {
                Object picture = game().pictures.get(entry.getKey());
                if (picture != null) canvas.item(picture, x, y, icon, false);
                else canvas.text(entry.getKey().substring(0, 1).toUpperCase(Locale.ROOT), x + icon / 2, y + icon / 2, icon * 0.6f, true, Colors.fade(textColor.get(), 0.5f), Canvas.CENTER);
                canvas.text(String.valueOf(entry.getValue()), x + icon * 1.1f, y + icon / 2, icon * 0.45f, true, textColor.get(), Canvas.LEFT);
                if (isVertical.isOn) y += row();
                else x += cell();
            }
        }
    }

    public static final class Doll extends HudModule {
        private final Option.Toggle always;
        private double last = -99;

        Doll() {
            super("Movable Paperdoll", "Shows your player on the screen.", "man", 0.01f, 0.01f);
            title("Main");
            scaleOption(1);
            always = toggle("Always Show", "Otherwise only while you run, sneak, swim or fly.", true);
        }

        @Override protected float[] measure(boolean isEditing) {
            Game game = game();
            if (game.isSprinting || game.isSneaking || game.isGliding || game.isSwimming || game.isFlying) last = Reka.time();
            if (!isEditing && (game.perspective != 0 || !always.isOn && Reka.time() - last > 1)) return null;
            return new float[]{Math.round(unit(0.11f * scale.value)), Math.round(unit(0.2f * scale.value))};
        }

        @Override protected void drawAt(Canvas canvas, float x, float y, float width, float height, boolean isEditing, double time) { canvas.player(x, y, width, height); }
    }

    /** What the player looks at. */
    public static final class Waila extends HudModule {
        private final Option.Toggle hasId;
        private final Option.Color textColor;

        Waila() {
            super("Waila", "Shows what you are looking at.", "waila", 0.5f, 0.11f);
            title("Main");
            scaleOption(1);
            hasId = toggle("Advanced Mode", "", false);
            boxOptions(14);
            title("Colors");
            textColor = color("Text Color", "", 0xfafafa, 1);
            boxColors();
        }

        private String name(boolean isEditing) { return game().targetName.isEmpty() && isEditing ? "Grass Block" : game().targetName; }
        private String id() { return game().targetId.isEmpty() ? "grass_block" : game().targetId; }

        @Override protected float[] measure(boolean isEditing) {
            String name = name(isEditing);
            if (name.isEmpty()) return null;
            float row = unit(0.055f * scale.value), text = Canvas.textWidth(name, row * 0.4f, true);
            if (hasId.isOn) text = Math.max(text, Canvas.textWidth(id(), row * 0.3f, false));
            return new float[]{Math.round(text + row * (game().targetPicture != null ? 1.4f : 0.6f)), Math.round(row)};
        }

        @Override protected void drawAt(Canvas canvas, float x, float y, float width, float height, boolean isEditing, double time) {
            box(canvas, x, y, width, height);
            float at = x + height * 0.3f;
            if (game().targetPicture != null) {
                canvas.item(game().targetPicture, x + height * 0.2f, y + height * 0.15f, height * 0.7f, false);
                at = x + height * 1.1f;
            }
            canvas.text(name(isEditing), at, y + height * (hasId.isOn ? 0.34f : 0.5f), height * 0.4f, true, textColor.get(), Canvas.LEFT);
            if (hasId.isOn) canvas.text(id(), at, y + height * 0.72f, height * 0.3f, false, Colors.fade(textColor.get(), 0.65f), Canvas.LEFT);
        }
    }

    public static final class Breaking extends HudModule {
        private final Option.Toggle isBar, onlyWhileBreaking;
        private final Option.Choice orientation;
        private final Option.Color fill, textColor;

        Breaking() {
            super("Break Progress", "Visual indicator to show the progress of breaking a block.", "block_break_indicator", 0.5f, 0.6f);
            title("Main");
            scaleOption(1);
            isBar = toggle("Progress Bar", "Whether to show a Progress Bar or text", true);
            orientation = choice("Orientation", "", "Horizontal", "Vertical", "Horizontal");
            orientation.when(() -> isBar.isOn);
            onlyWhileBreaking = toggle("Only show while breaking", "", true);
            boxOptions(20);
            title("Colors");
            fill = color("Color", "", 0xa874ff, 1);
            textColor = color("Text Color", "", 0xfafafa, 1);
            boxColors();
        }

        @Override protected float[] measure(boolean isEditing) {
            if (onlyWhileBreaking.isOn && game().breaking <= 0 && !isEditing) return null;
            float length = unit(0.12f * scale.value), thickness = unit((isBar.isOn ? 0.013f : 0.045f) * scale.value);
            return isBar.isOn && orientation.index == 0 ? new float[]{Math.round(thickness), Math.round(length)} : new float[]{Math.round(length), Math.round(thickness)};
        }

        @Override protected void drawAt(Canvas canvas, float x, float y, float width, float height, boolean isEditing, double time) {
            float done = isEditing && game().breaking <= 0 ? 0.6f : Math.min(1, game().breaking);
            box(canvas, x, y, width, height);
            if (!isBar.isOn) {
                canvas.text(Math.round(done * 100) + "%", x + width / 2, y + height / 2, height * 0.5f, true, textColor.get(), Canvas.CENTER);
            } else {
                float in = Math.max(1, Math.min(width, height) * 0.2f), corner = Math.min(width, height) / 2 - in;
                if (orientation.index == 0) canvas.round(x + in, y + in + (height - 2 * in) * (1 - done), width - 2 * in, (height - 2 * in) * done, corner, fill.get());
                else canvas.round(x + in, y + in, (width - 2 * in) * done, height - 2 * in, corner, fill.get());
            }
        }
    }

    /** The time of each picture. */
    public static final class FpsGraph extends HudModule {
        private final Option.Slider top;
        private final Option.Color fast, slow;
        private final float[] frames = new float[120];
        private int next;

        FpsGraph() {
            super("FPS Graph", "Draws the time that each picture takes. A high bar is a stutter.", "fps", 0.99f, 0.18f);
            title("Main");
            scaleOption(1);
            top = slider("Height of the Graph", "The time of a picture that fills it, in milliseconds.", 40, 10, 100);
            boxOptions(14);
            title("Colors");
            fast = color("Fast Pictures", "", 0x5cff8a, 1);
            slow = color("Slow Pictures", "", 0xff4a5a, 1);
            boxColors();
        }

        @Override public String words() { return "frametime stutter"; }

        @Override public void frame(double time, float step) {
            frames[next] = step * 1000;
            next = (next + 1) % frames.length;
        }

        @Override protected float[] measure(boolean isEditing) { return new float[]{Math.round(unit(0.34f * scale.value)), Math.round(unit(0.1f * scale.value))}; }

        @Override protected void drawAt(Canvas canvas, float x, float y, float width, float height, boolean isEditing, double time) {
            box(canvas, x, y, width, height);
            float margin = height * 0.12f, step = (width - 2 * margin) / frames.length, bottom = y + height - margin;
            for (int i = 0; i < frames.length; i++) { // The oldest one first
                float share = Math.min(1, frames[(next + i) % frames.length] / top.value), high = (height - 2 * margin) * Math.max(share, 0.02f);
                canvas.rect(x + margin + step * i, bottom - high, Math.max(1, step * 0.8f), high, Colors.mix(fast.get(), slow.get(), share));
            }
        }
    }

    /** The sounds around the player, in words. */
    public static final class Captions extends HudModule {
        private static final class Sound {
            String name;
            double x, z;
            double since;
        }

        private final Option.Slider lifetime, most, textScale;
        private final Option.Toggle isRaw, fades, hasArrows;
        private final Option.Color textColor;
        private final List<Sound> sounds = new ArrayList<>();

        Captions() {
            super("Subtitles", "Adds Audio Subtitles.", "captions", 0.99f, 0.98f);
            title("Main");
            scaleOption(1);
            isRaw = toggle("Raw Mode", "For example, shows mob.panda.idle.worried instead of 'Panda whimpers'", false);
            lifetime = slider("Sound Lifetime", "", 1.5f, 0.3f, 5);
            most = whole("Max", "", 6, 1, 20);
            fades = toggle("Fade Out Effect", "", true);
            hasArrows = toggle("Show Where It Comes From", "", true);
            textScale = slider("Text Scale", "", 1, 0.3f, 2);
            boxOptions(14);
            title("Colors");
            textColor = color("Text Color", "", 0xfafafa, 1);
            boxColors();
        }

        /** The caption is empty when the game has none for this sound. */
        public synchronized void hear(String id, String caption, double x, double z) {
            String name = isRaw.isOn ? id : caption;
            if (!isOn() || name == null || name.isEmpty()) return;
            Sound sound = null;
            for (Sound known : sounds) if (known.name.equals(name)) sound = known;
            if (sound == null) sounds.add(sound = new Sound());
            sound.name = name;
            sound.x = x;
            sound.z = z;
            sound.since = Reka.time();
            while (sounds.size() > most.whole()) sounds.remove(0);
        }

        private synchronized List<Sound> heard(boolean isEditing) {
            sounds.removeIf(sound -> Reka.time() - sound.since > lifetime.value);
            if (!sounds.isEmpty() || !isEditing) return new ArrayList<>(sounds);
            Sound example = new Sound();
            example.name = "Panda whimpers";
            example.since = Reka.time();
            return java.util.Collections.singletonList(example);
        }

        private float row() { return unit(0.032f * scale.value); }

        @Override protected float[] measure(boolean isEditing) {
            float widest = 0, size = row() * 0.55f * textScale.value;
            List<Sound> heard = heard(isEditing);
            for (Sound sound : heard) widest = Math.max(widest, Canvas.textWidth(sound.name, size, false));
            return heard.isEmpty() ? null : new float[]{Math.round(widest + row() * 2.4f), Math.round((heard.size() + 0.4f) * row())};
        }

        @Override protected void drawAt(Canvas canvas, float x, float y, float width, float height, boolean isEditing, double time) {
            box(canvas, x, y, width, height);
            float row = row(), size = row * 0.55f * textScale.value;
            y += row * 0.7f;
            for (Sound sound : heard(isEditing)) {
                float share = (float) Math.max(0, 1 - (time - sound.since) / lifetime.value);
                int color = Colors.fade(textColor.get(), fades.isOn ? 0.25f + 0.75f * share : 1);
                canvas.text(sound.name, x + width / 2, y, size, false, color, Canvas.CENTER);
                double dx = sound.x - game().x, dz = sound.z - game().z, yaw = Math.toRadians(game().yaw);
                double right = -(dx * Math.cos(yaw) + dz * Math.sin(yaw)), front = -dx * Math.sin(yaw) + dz * Math.cos(yaw);
                if (hasArrows.isOn && Math.abs(right) > 1 && Math.abs(right) > Math.abs(front) * 0.4)
                    canvas.text(right > 0 ? ">" : "<", right > 0 ? x + width - row * 0.6f : x + row * 0.6f, y, size, true, color, Canvas.CENTER);
                y += row;
            }
        }
    }

    /** Our own list of the players. */
    public static final class Players extends HudModule {
        private final Option.Toggle hasFaces, hasCount, hasPing, hasServer, isSorted, highlights;
        private final Option.Slider rows;
        private final Option.Color textColor, highlight;
        private final Option.Text friends;

        Players() {
            super("Tab List", "Lists the current online players on the server.", "list", 0.5f, 0.03f);
            title("Main");
            scaleOption(1);
            rows = whole("Max Players per Column", "", 20, 5, 40);
            hasFaces = toggle("Show Player Heads", "", true);
            hasCount = toggle("Player Count", "", true);
            hasPing = toggle("Server Ping", "", true);
            hasServer = toggle("World Name", "", true);
            isSorted = toggle("Alphabetical Order", "", false);
            boxOptions(16);
            title("Highlights");
            highlights = toggle("Enable Highlights", "Highlight specific players with custom name colors", false);
            friends = text("Player Names", "Separated by commas.", "");
            highlight = color("Highlight Color", "", 0xffc83d, 1);
            when(here() - 2, () -> highlights.isOn);
            title("Colors");
            textColor = color("Text Color", "", 0xfafafa, 1);
            boxColors();
        }

        private List<Game.Person> people(boolean isEditing) {
            List<Game.Person> people = new ArrayList<>(game().people);
            for (int i = people.size(); isEditing && i < 6; i++) {
                Game.Person person = new Game.Person();
                person.name = person.shown = "Player " + (i + 1);
                person.ping = 20 + 37 * i;
                people.add(person);
            }
            if (isSorted.isOn) people.sort(Comparator.comparing(person -> person.name.toLowerCase(Locale.ROOT)));
            return people;
        }

        private float row() { return unit(0.027f * scale.value); }
        private float column;

        @Override protected float[] measure(boolean isEditing) {
            if (!isEditing && !game().isPlayerListShown) return null;
            List<Game.Person> people = people(isEditing);
            float row = row(), widest = row * 5;
            for (Game.Person person : people) widest = Math.max(widest, Canvas.textWidth(person.shown, row * 0.55f, false));
            column = widest + row * (0.6f + (hasFaces.isOn ? 1 : 0) + (hasPing.isOn ? 1.9f : 0));
            int columns = Math.max(1, (people.size() + rows.whole() - 1) / rows.whole());
            float head = hasServer.isOn || hasCount.isOn ? 1.5f : 0.3f;
            return new float[]{Math.round(columns * column + row * 0.6f), Math.round((Math.min(people.size(), rows.whole()) + head + 0.3f) * row)};
        }

        @Override protected void drawAt(Canvas canvas, float x, float y, float width, float height, boolean isEditing, double time) {
            box(canvas, x, y, width, height);
            List<Game.Person> people = people(isEditing);
            float row = row();
            if (hasServer.isOn || hasCount.isOn) {
                String place = game().server.isEmpty() ? game().world : game().server, count = people.size() + (people.size() == 1 ? " player" : " players");
                canvas.text(!hasServer.isOn || place.isEmpty() ? count : !hasCount.isOn ? place : place + "  -  " + count, x + width / 2, y + row * 0.75f, row * 0.6f, true, textColor.get(), Canvas.CENTER);
                y += row * 1.2f;
            }
            y += row * 0.3f;
            for (int i = 0; i < people.size(); i++) {
                Game.Person person = people.get(i);
                float left = x + row * 0.3f + i / rows.whole() * column, top = y + i % rows.whole() * row, at = left + row * 0.2f;
                canvas.round(left + 1, top + 1, column - 2, row - 2, row * 0.15f, 0x12ffffff);
                if (hasFaces.isOn) {
                    if (person.face != null) canvas.item(person.face, at, top + row * 0.12f, row * 0.76f, false);
                    at += row;
                }
                boolean isFriend = highlights.isOn && java.util.Arrays.stream(friends.value.split(",")).anyMatch(name -> name.trim().equalsIgnoreCase(person.name));
                canvas.text(isFriend ? person.name : person.shown, at, top + row / 2, row * 0.55f, isFriend, isFriend ? highlight.get() : textColor.get(), Canvas.LEFT);
                if (hasPing.isOn) canvas.text(String.valueOf(person.ping), left + column - row * 0.2f, top + row / 2, row * 0.45f, false, person.ping < 100 ? 0xff5cff8a : person.ping < 200 ? 0xffffd35c : 0xffff4a5a, Canvas.RIGHT);
            }
        }
    }

    // ---------- On the whole screen

    public static final class LowHealth extends Module {
        private final Option.Slider most, from;
        private final Option.Color color;

        LowHealth() {
            super("Low Health", "Warns you when you are at low health.", "heart");
            title("Main");
            most = slider("Maximum overlay opacity", "The maximum overlay opacity", 0.7f, 0, 1);
            from = slider("Health", "The health at which the overlay will be shown", 12, 1, 20);
            color = color("Color", "", 0xff0000, 1);
        }

        @Override public void draw(Canvas canvas, double time) {
            Game game = game();
            if (game.health >= from.value || game.isDead || game.isCreative) return;
            int shown = Colors.fade(color.get(), most.value * (1 - game.health / from.value) * (0.85f + 0.15f * (float) Math.sin(time * 4))), none = shown & 0xffffff;
            float width = canvas.width(), height = canvas.height(), side = height * 0.35f;
            canvas.gradient(0, 0, side, height, shown, none, false);
            canvas.gradient(width - side, 0, side, height, none, shown, false);
            canvas.gradient(0, 0, width, side, shown, none, true);
            canvas.gradient(0, height - side, width, side, none, shown, true);
        }
    }

    public static final class ScreenFilter extends Module {
        private final Option.Choice style;
        private final Option.Color custom;
        private final Option.Slider strength;
        private final Option.Toggle corners;

        ScreenFilter() {
            super("Screen Filter", "A light color over the game: warm for the evening, cold, dark, or with dark corners like in a film.", "like");
            title("Main");
            style = choice("Color", "Warm is easier on the eyes in the evening.", "Warm", "Warm", "Cold", "Dark", "Pink", "Custom", "None");
            custom = color("Custom Color", "", 0x7c4dff, 1);
            custom.when(() -> style.is("Custom"));
            strength = slider("Strength", "", 40, 1, 100);
            corners = toggle("Dark Corners", "Like in a film.", false);
        }

        @Override public String words() { return "night light blue eyes vignette"; }

        @Override public void draw(Canvas canvas, double time) {
            int[] colors = {0x52ff8c1f, 0x4d338cff, 0xbf000000, 0x47ff4db3, Colors.fade(custom.get(), 0.4f), 0};
            float by = strength.value / 100, width = canvas.width(), height = canvas.height();
            canvas.rect(0, 0, width, height, Colors.fade(colors[style.index], by));
            if (!corners.isOn) return;
            int dark = Colors.fade(0xd2000000, by), clear = 0;
            canvas.gradient(0, 0, width * 0.3f, height, dark, clear, false);
            canvas.gradient(width * 0.7f, 0, width * 0.3f, height, clear, dark, false);
            canvas.gradient(0, 0, width, height * 0.32f, dark, clear, true);
            canvas.gradient(0, height * 0.68f, width, height * 0.32f, clear, dark, true);
        }
    }

    public static final class Crosshair extends Module {
        private final Option.Choice style;
        private final Option.Slider length, gap, thickness;
        private final Option.Toggle hasDot, hasOutline, hidesGame, inThirdPerson, seesEnemies;
        private final Option.Color color, enemy;

        Crosshair() {
            super("Custom Crosshair", "Draws a crosshair of your own. Cross, dot, circle, T or arrow, with any color.", "crosshair");
            title("Shape");
            style = choice("Style", "", "Cross", "Cross", "T", "X", "Circle", "Arrow", "Dot");
            length = slider("Length", "Or the size of the circle and of the dot.", 7, 1, 30);
            gap = slider("Gap", "The empty space in the middle.", 4, 0, 20);
            thickness = slider("Thickness", "", 2, 1, 8);
            hasDot = toggle("Dot in the Middle", "", false);
            hasOutline = toggle("Outline", "A dark border, to see it on a bright background.", true);
            hidesGame = toggle("Hide the Crosshair of the Game", "", true);
            inThirdPerson = toggle("Render in Third Person", "Whether or not to render in third person", false);
            title("Colors");
            color = color("Color", "", 0x3dff6a, 1);
            seesEnemies = toggle("Highlight on Entity", "Highlight when enemy in reach", true);
            enemy = color("Enemy Color", "When the enemy is in view.", 0xff0000, 1);
            enemy.when(() -> seesEnemies.isOn);
        }

        public boolean hidesGame() { return isOn() && hidesGame.isOn; }

        @Override public void draw(Canvas canvas, double time) {
            if (game().perspective != 0 && !inThirdPerson.isOn) return;
            int main = seesEnemies.isOn && game().isTargetAlive ? enemy.get() : color.get();
            float by = Math.max(0.5f, canvas.height() / 1080f);
            if (hasOutline.isOn) shape(canvas, by, Colors.fade(0xc8000000, Colors.alpha(main) / 255f), Math.max(2, 2 * Math.round(by)));
            shape(canvas, by, main, 0);
        }

        private void shape(Canvas canvas, float by, int color, float more) {
            float x = canvas.width() / 2f, y = canvas.height() / 2f, from = gap.value * by, to = from + length.value * by, thick = Math.max(1, Math.round(thickness.value * by));
            float[][] ways = {};
            switch (style.index) {
                case 0: ways = new float[][]{{-1, 0}, {1, 0}, {0, 1}, {0, -1}}; break;
                case 1: ways = new float[][]{{-1, 0}, {1, 0}, {0, 1}}; break;
                case 2: ways = new float[][]{{-0.707f, -0.707f}, {0.707f, -0.707f}, {-0.707f, 0.707f}, {0.707f, 0.707f}}; break;
                case 3: canvas.border(x - to - (thick + more) / 2, y - to - (thick + more) / 2, 2 * to + thick + more, 2 * to + thick + more, to + thick + more, thick + more, color); break;
                case 4:
                    ways = new float[][]{{-0.84f, 1.4f}, {0.84f, 1.4f}};
                    from = 0;
                    to = length.value * by;
                    break;
                default:
            }
            for (float[] way : ways) {
                if (way[0] == 0 || way[1] == 0) { // Exactly on the pixels
                    float ax = x + way[0] * from, ay = y + way[1] * from, bx = x + way[0] * to, sy = y + way[1] * to, half = (thick + more) / 2, end = more / 2;
                    boolean isFlat = way[1] == 0;
                    canvas.rect(Math.min(ax, bx) - (isFlat ? end : half), Math.min(ay, sy) - (isFlat ? half : end), Math.abs(bx - ax) + 2 * (isFlat ? end : half), Math.abs(sy - ay) + 2 * (isFlat ? half : end), color);
                } else {
                    float length = (float) Math.hypot(way[0], way[1]), end = more / 2 / length;
                    canvas.line(x + way[0] * (from - end), y + way[1] * (from - end), x + way[0] * (to + end), y + way[1] * (to + end), thick + more, color);
                }
            }
            if (hasDot.isOn || style.index == 5) canvas.circle(x, y, (style.index == 5 ? length.value * by / 2 : Math.max(1, thick * 0.75f)) + more / 2, color);
        }
    }

    /** The logo that goes from one side to the other. */
    public static final class Dvd extends Module {
        private static final int[] COLORS = {0xffffffff, 0xffbe00ff, 0xff00feff, 0xffff8300, 0xff0026ff, 0xfffffa01, 0xffff2600, 0xffff008b, 0xff25ff01};
        private final Option.Slider scale, speedX, speedY;
        private float x, y, wayX = 1, wayY = 1;
        private int color;
        private double last;

        Dvd() {
            super("DVD Screen", "Overlays the DVD Screensaver", "skull");
            title("Main");
            scale = slider("Scale", "", 1, 0.2f, 4);
            speedX = slider("X Velocity", "", 1, 0, 10);
            speedY = slider("Y Velocity", "", 0.69f, 0, 10);
        }

        @Override public void draw(Canvas canvas, double time) {
            float step = (float) Math.min(0.1, time - last), size = canvas.height() * 0.14f * scale.value, high = size * 83 / 187, by = canvas.height() * 0.15f * step;
            last = time;
            x += wayX * speedX.value * by;
            y += wayY * speedY.value * by;
            float mostX = Math.max(0, canvas.width() - size), mostY = Math.max(0, canvas.height() - high);
            if (x < 0 || x > mostX) {
                wayX = x < 0 ? 1 : -1;
                color++;
            }
            if (y < 0 || y > mostY) {
                wayY = y < 0 ? 1 : -1;
                color++;
            }
            x = Math.max(0, Math.min(mostX, x));
            y = Math.max(0, Math.min(mostY, y));
            canvas.icon("dvdlogo-01", x, y - (size - high) / 2, size, COLORS[color % COLORS.length]);
        }
    }

    /** Every twenty minutes, look at something far away for twenty seconds. */
    public static final class Meds extends Module {
        private double next, end;

        Meds() { super("Meds", "Implements the medical 20-20-20 rule into Minecraft: a pause for your eyes every 20 minutes.", "time"); }

        @Override protected void start() { next = Reka.time() + 1200; }

        @Override public void draw(Canvas canvas, double time) {
            if (time >= next) {
                end = time + 20;
                next = time + 1220;
                game().playWarning();
            }
            if (time >= end) return;
            float height = canvas.height(), middle = canvas.width() / 2f;
            canvas.text("Take a break! Look at something 20 feet (6 meters) away from you", middle, height * 0.2f, height * 0.032f, true, 0xffffffff, Canvas.CENTER);
            canvas.text((int) Math.ceil(end - time) + " s", middle, height * 0.26f, height * 0.04f, true, 0xffa874ff, Canvas.CENTER);
        }
    }

    /** What the food in the hand gives, and the saturation that the game does not show. */
    public static final class Hunger extends Module {
        private static final String[] SHAPE = { // The outline of one of the nine icons
            ".........", "...XXX...", "..X...X..", ".X.....X.", ".X.....X.", ".XX....X.", ".X.XXXX..", "X.X......", ".X......."};
        private final Option.Color color;
        private final Option.Toggle hasPreview;

        Hunger() {
            super("Better Hunger Bar", "Adds a hunger and saturation overlay similar to AppleSkin.", "betterhungerbar");
            title("Main");
            color = color("Saturation Color", "", 0xffbb00, 1);
            hasPreview = toggle("Preview", "Shows what the food in your hand would give.", true);
        }

        private void icons(Canvas canvas, float amount, int color, boolean isBar) {
            float pixel = game().guiScale, right = canvas.width() / 2f + 91 * pixel, top = canvas.height() - 39 * pixel;
            for (int i = 0; i < 10 && amount > i * 2; i++) {
                float left = right - (i * 8 + 9) * pixel, share = Math.min(1, (amount - i * 2) / 2);
                if (isBar) {
                    canvas.rect(left + (1 - share) * 8 * pixel, top + 9.5f * pixel, share * 8 * pixel, pixel, color);
                    continue;
                }
                for (int y = 0; y < 9; y++) for (int column = 0; column < 9; column++)
                    if (SHAPE[y].charAt(column) == 'X' && column >= (1 - share) * 9) canvas.rect(left + column * pixel, top + y * pixel, pixel, pixel, color);
            }
        }

        @Override public void draw(Canvas canvas, double time) {
            Game game = game();
            if (game.isCreative || game.isRiding || game.perspective < 0) return;
            icons(canvas, game.saturation, color.get(), false);
            Game.Stack food = game.hand.food > 0 ? game.hand : game.otherHand;
            if (!hasPreview.isOn || food.food <= 0) return;
            float light = 0.35f + 0.35f * (float) Math.sin(time * 5);
            icons(canvas, Math.min(20, game.food + food.food), Colors.fade(0xffffffff, light), true);
        }
    }

    public static final class Durability extends Module {
        private final Option.Slider threshold;
        private String last = "";

        Durability() {
            super("Durability Warning", "Notifies you when a tool reaches low durability.", "block_break_indicator");
            title("Main");
            threshold = whole("Durability Threshold", "Warn when remaining durability falls at or below this value.", 10, 1, 100);
        }

        @Override public void tick() {
            Game.Stack hand = game().hand;
            boolean isLow = hand.isWorn() && hand.left <= threshold.whole();
            if (isLow && !last.equals(hand.id)) {
                Reka.notify(hand.name + ": " + hand.left + " left");
                game().playWarning();
            }
            last = isLow ? hand.id : "";
        }
    }

    // ---------- The computer

    public static final class Battery {
        private static volatile String shown = "none";
        private static long next;

        private Battery() {}

        static String get() {
            long now = System.nanoTime();
            if (next == 0 || now > next) {
                next = now + 60_000_000_000L;
                Thread thread = new Thread(() -> shown = read(), "RekaClient battery");
                thread.setDaemon(true);
                thread.start();
            }
            return shown;
        }

        private static String read() {
            try {
                String system = System.getProperty("os.name").toLowerCase(Locale.ROOT);
                if (system.contains("win")) {
                    String text = run("powershell", "-NoProfile", "-Command", "$b=Get-CimInstance Win32_Battery; if($b){\"$($b.EstimatedChargeRemaining) $($b.BatteryStatus)\"}").trim();
                    if (text.isEmpty()) return "none";
                    String[] parts = text.split("\\s+");
                    return parts[0] + "%" + (parts.length > 1 && !parts[1].equals("1") ? " (plugged in)" : "");
                }
                if (system.contains("mac")) {
                    java.util.regex.Matcher found = java.util.regex.Pattern.compile("(\\d+%)").matcher(run("pmset", "-g", "batt"));
                    return found.find() ? found.group(1) : "none";
                }
                for (String name : new String[]{"BAT0", "BAT1"}) {
                    Path file = Paths.get("/sys/class/power_supply", name, "capacity");
                    if (Files.exists(file)) return new String(Files.readAllBytes(file)).trim() + "%";
                }
            } catch (Exception ignored) { /* This computer does not tell */ }
            return "none";
        }

        private static String run(String... command) throws java.io.IOException {
            Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
            process.getOutputStream().close();
            try (java.util.Scanner scanner = new java.util.Scanner(process.getInputStream()).useDelimiter("\\A")) { return scanner.hasNext() ? scanner.next() : ""; }
        }
    }
}
