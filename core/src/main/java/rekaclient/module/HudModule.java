package rekaclient.module;

import java.util.List;
import rekaclient.cosmetics.Colors;
import rekaclient.draw.Canvas;

/** A mod that shows something on the screen, at a place that the player chooses. */
public abstract class HudModule extends Module {
    /** Where it is, from 0 to 1 in the room that is left: it stays whole on the screen, whatever the size of the window is. */
    public float placeX, placeY;
    private final float usualX, usualY;
    public Option.Slider scale;

    /** Where it was drawn last, in pixels. */
    public float x, y, width, height;

    protected HudModule(String name, String description, String icon, float placeX, float placeY) {
        super(name, description, icon);
        this.placeX = usualX = placeX;
        this.placeY = usualY = placeY;
    }

    /** Size in pixels, or null when there is nothing to show. While the player moves the mods, there is always something. */
    protected abstract float[] measure(boolean isEditing);
    protected abstract void drawAt(Canvas canvas, float x, float y, float width, float height, boolean isEditing, double time);

    /** True when it is on the screen. */
    public final boolean drawHud(Canvas canvas, boolean isEditing, double time) {
        screenHeight = canvas.height();
        float[] size = measure(isEditing);
        if (size == null) {
            width = height = 0;
            return false;
        }
        width = size[0];
        height = size[1];
        x = Math.round(placeX * (canvas.width() - width));
        y = Math.round(placeY * (canvas.height() - height));
        drawAt(canvas, x, y, width, height, isEditing, time);
        return true;
    }

    public void moveTo(float x, float y, Canvas canvas) {
        placeX = share(x, canvas.width() - width);
        placeY = share(y, canvas.height() - height);
    }

    private static float share(float at, float room) { return room <= 0 ? 0 : Math.max(0, Math.min(1, at / room)); }

    private int screenHeight = 1080;

    /** Part of the height of the window. */
    protected final float unit(float share) { return share * screenHeight; }

    @Override protected void write(Settings.Section section) {
        section.put("x", String.valueOf(placeX));
        section.put("y", String.valueOf(placeY));
        super.write(section);
    }

    @Override protected void read(Settings.Section section) {
        try {
            placeX = Float.parseFloat(section.get("x", String.valueOf(usualX)));
            placeY = Float.parseFloat(section.get("y", String.valueOf(usualY)));
        } catch (NumberFormatException e) {
            placeX = usualX;
            placeY = usualY;
        }
        super.read(section);
    }

    @Override public void reset() {
        placeX = usualX;
        placeY = usualY;
        super.reset();
    }

    // ---------- The rectangle behind most of them

    public Option.Slider rounding, shadowOffset, borderWidth, glowAmount;
    public Option.Toggle hasBackground, hasShadow, hasBorder, glows;
    public Option.Color background, shadow, border, glow;

    protected final void scaleOption(float usual) { scale = slider("UI Scale", "", usual, 0.1f, 3); }

    protected final void boxOptions(float usualRounding) {
        rounding = slider("Rounding", "Rounding of the rectangle", usualRounding, 0, 100);
        hasBackground = toggle("Background", "", true);
        hasShadow = toggle("Background Shadow", "Displays a shadow under the background", false);
        hasShadow.when(() -> hasBackground.isOn);
        shadowOffset = slider("Shadow Offset", "How far the shadow will be.", 0.003f, 0.001f, 0.02f);
        shadowOffset.when(() -> hasBackground.isOn && hasShadow.isOn);
        hasBorder = toggle("Border", "", false);
        borderWidth = slider("Border Thickness", "", 1, 0.1f, 4);
        borderWidth.when(() -> hasBorder.isOn);
        glows = toggle("Glow", "", false);
        glowAmount = slider("Glow Amount", "", 30, 0, 100);
        glowAmount.when(() -> glows.isOn);
    }

    protected final void boxColors() {
        background = color("Background Color", "", 0x000000, 0.55f);
        background.when(() -> hasBackground.isOn);
        shadow = color("Background Shadow Color", "", 0x000000, 0.55f);
        shadow.when(() -> hasBackground.isOn && hasShadow.isOn);
        border = color("Border Color", "", 0x000000, 1);
        border.when(() -> hasBorder.isOn);
        glow = color("Glow Color", "", 0xf0f0f0, 1);
        glow.when(() -> glows.isOn);
    }

    protected final float corner(float height) { return Math.min(height / 2, unit(rounding.value * scale.value / 1000)); }

    protected final void box(Canvas canvas, float x, float y, float width, float height) { box(canvas, x, y, width, height, background.get()); }

    protected final void box(Canvas canvas, float x, float y, float width, float height, int color) {
        float corner = corner(height), offset = unit(shadowOffset.value) * scale.value;
        if (glows.isOn) canvas.glow(x, y, width, height, corner, unit(0.1f) * glowAmount.value / 100, Colors.fade(glow.get(), 0.6f));
        if (hasBackground.isOn && hasShadow.isOn) canvas.round(x + offset, y + offset, width, height, corner, shadow.get());
        if (hasBackground.isOn) canvas.round(x, y, width, height, corner, color);
        if (hasBorder.isOn) canvas.border(x, y, width, height, corner, Math.max(1, unit(borderWidth.value * scale.value / 200)), border.get());
    }

    // ---------- Text

    /** One or several lines of text in a rectangle: the look of most mods. */
    public abstract static class Text extends HudModule {
        public Option.Text format;
        public Option.Slider textScale, textShadowOffset, paddingX, paddingY, rectangleWidth, rectangleHeight, rotation;
        public Option.Choice alignment;
        public Option.Toggle hasTextShadow, isResponsive;
        public Option.Color textColor, textShadow;
        private List<String> lines;

        protected Text(String name, String description, String icon, float placeX, float placeY) { super(name, description, icon, placeX, placeY); }

        /** To call at the end of each constructor. */
        protected final void textOptions(String usualFormat, float usualTextScale) {
            title("Main");
            scaleOption(0.65f);
            boxOptions(32);
            title("Text");
            format = text("Format", "Use {value} where the value goes.", usualFormat);
            textScale = slider("Text Scale", "", usualTextScale, 0.1f, 2);
            alignment = choice("Text Alignment", "", "Center", "Left", "Center", "Right");
            hasTextShadow = toggle("Text Shadow", "Displays a shadow under the text", false);
            textShadowOffset = slider("Text Shadow Offset", "How far the shadow will be.", 0.003f, 0.001f, 0.02f);
            textShadowOffset.when(() -> hasTextShadow.isOn);
            title("Colors");
            textColor = color("Text Color", "", 0xfafafa, 1);
            textShadow = color("Text Shadow Color", "", 0x000000, 0.55f);
            textShadow.when(() -> hasTextShadow.isOn);
            boxColors();
            title("Misc Customizations");
            isResponsive = toggle("Responsive Rectangle", "Rectangle resizes with text", true);
            paddingX = slider("Padding X", "For Text Position", 0, -1, 1);
            paddingY = slider("Padding Y", "For Text Position", 0, -1, 1);
            rectangleWidth = slider("Rectangle Width", "", 1, 0.1f, 3);
            rectangleHeight = slider("Rectangle Height", "", 1, 0.1f, 3);
            rotation = slider("Rotation", "", 0, 0, 360);
        }

        /** Null when there is nothing to show. */
        protected abstract String value(boolean isEditing);

        /** The whole text, with the format of the player. */
        protected String fullText(boolean isEditing) {
            String value = value(isEditing);
            return value == null ? null : format.value.contains("{value}") ? format.value.replace("{value}", value) : format.value + value;
        }

        protected int textColor() { return textColor.get(); }

        private float rowHeight() { return unit(0.1f * scale.value); }
        private float textSize() { return rowHeight() * 0.38f * textScale.value; }

        @Override protected float[] measure(boolean isEditing) {
            String text = fullText(isEditing);
            if (text == null || text.isEmpty() && !isEditing) return null;
            lines = java.util.Arrays.asList(Colored.read(text).split("\n"));
            float size = textSize(), widest = 0;
            for (String line : lines) widest = Math.max(widest, Canvas.textWidth(line, size, false));
            float width = isResponsive.isOn ? widest + rowHeight() * 0.7f : unit(0.225f * scale.value);
            return new float[]{Math.round(width * rectangleWidth.value), Math.round(rowHeight() * rectangleHeight.value + (lines.size() - 1) * size * 1.35f)};
        }

        @Override protected void drawAt(Canvas canvas, float x, float y, float width, float height, boolean isEditing, double time) {
            if (rotation.value % 360 != 0) canvas.turn(rotation.value, x + width / 2, y + height / 2);
            box(canvas, x, y, width, height);
            float size = textSize(), align = alignment.index / 2f, margin = rowHeight() * 0.35f;
            float textX = x + margin + (width - 2 * margin) * align + paddingX.value * rowHeight(), textY = y + height / 2 - (lines.size() - 1) * size * 1.35f / 2 + paddingY.value * rowHeight();
            for (String line : lines) {
                if (hasTextShadow.isOn) canvas.text(Colored.plain(line), textX + unit(textShadowOffset.value) * scale.value, textY + unit(textShadowOffset.value) * scale.value, size, false, textShadow.get(), align);
                canvas.text(line, textX, textY, size, false, textColor(), align);
                textY += size * 1.35f;
            }
            canvas.turn(0, 0, 0);
        }
    }
}
