package rekaclient.draw;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import rekaclient.cosmetics.Colors;
import rekaclient.cosmetics.Texture;

/** Draws flat shapes, letters and pictures. The unit is one real pixel of the window, and the edges are smooth without any help from the graphics card. */
public final class Canvas {
    /** What the part that knows the version of the game must be able to do. */
    public interface Surface {
        /** Shapes with four corners: x, y, u, v for each corner, and its color. The count is the one of the corners. Both arrays are used again afterwards. */
        void draw(Texture texture, float[] corners, int[] colors, int count);

        /** Something of the game, such as an ItemStack, in a square. */
        void item(Object item, float x, float y, float size, boolean hasCount);

        /** The player, seen from the front, in the middle of this rectangle. */
        void player(float x, float y, float width, float height);

        /** Makes everything that is already on the screen less sharp: by about this many pixels. */
        default void blur(float pixels) {}
    }

    public static final float LEFT = 0, CENTER = 0.5f, RIGHT = 1;
    private static final float CAPITALS = 0.7f; // Height of the capital letters
    private static final String CODES = "0123456789abcdef";
    private static final int[] CODE_COLORS = {0x000000, 0x0000aa, 0x00aa00, 0x00aaaa, 0xaa0000, 0xaa00aa, 0xffaa00, 0xaaaaaa,
        0x555555, 0x5555ff, 0x55ff55, 0x55ffff, 0xff5555, 0xff55ff, 0xffff55, 0xffffff};

    private Surface surface;
    private int width, height;
    private float[] corners = new float[4 * 4 * 256];
    private int[] colors = new int[4 * 256];
    private int count;
    private Texture texture;

    private final Deque<float[]> clips = new ArrayDeque<>();
    private float left, top, right, bottom; // The part that is drawn
    private float turnSin, turnCos = 1, turnX, turnY, opacity = 1;
    private float zoom = 1, zoomX, zoomY;
    private float[] cut = new float[2 * 7 * 12], other = new float[2 * 7 * 12]; // Work space: x, y, u, v and the color

    public void begin(Surface surface, int width, int height) {
        this.surface = surface;
        this.width = width;
        this.height = height;
        count = 0;
        texture = null;
        clips.clear();
        left = top = 0;
        right = width;
        bottom = height;
        turnSin = 0;
        turnCos = opacity = zoom = 1;
    }

    public void end() { flush(); }

    public int width() { return width; }
    public int height() { return height; }

    private void flush() {
        if (count > 0) surface.draw(texture, corners, colors, count);
        count = 0;
    }

    /** Everything that follows is only drawn inside of this rectangle, until unclip(). */
    public void clip(float x, float y, float width, float height) {
        clips.push(new float[]{left, top, right, bottom});
        left = Math.max(left, x);
        top = Math.max(top, y);
        right = Math.max(left, Math.min(right, x + width));
        bottom = Math.max(top, Math.min(bottom, y + height));
    }

    public void unclip() {
        float[] last = clips.pop();
        left = last[0];
        top = last[1];
        right = last[2];
        bottom = last[3];
    }

    public boolean isVisible(float x, float y, float width, float height) { return x < right && y < bottom && x + width > left && y + height > top; }

    /** Is this point in the part that is drawn? */
    public boolean contains(float x, float y) { return x >= left && x < right && y >= top && y < bottom; }

    /** Everything that follows turns around this point. Zero stops it. */
    public void turn(float degrees, float x, float y) {
        double angle = Math.toRadians(degrees);
        turnSin = (float) Math.sin(angle);
        turnCos = (float) Math.cos(angle);
        turnX = x;
        turnY = y;
    }

    /** For things that appear and go away. */
    public void setOpacity(float opacity) { this.opacity = opacity; }
    public float opacity() { return opacity; }

    /** Everything that follows is larger or smaller around this point, until zoom(1, 0, 0). Only for what is moving: the mouse does not know it. */
    public void zoom(float zoom, float x, float y) {
        this.zoom = zoom;
        zoomX = x;
        zoomY = y;
    }

    public void blur(float pixels) {
        if (pixels < 0.1f) return;
        flush();
        surface.blur(pixels);
    }

    // ---------- Corners

    private void use(Texture next) {
        if (texture == next) return;
        flush();
        texture = next;
    }

    private void corner(float x, float y, float u, float v, int color) {
        if (count == colors.length) {
            corners = java.util.Arrays.copyOf(corners, corners.length * 2);
            colors = java.util.Arrays.copyOf(colors, colors.length * 2);
        }
        int i = count * 4;
        if (turnSin != 0 || turnCos != 1) {
            float dx = x - turnX, dy = y - turnY;
            x = turnX + dx * turnCos - dy * turnSin;
            y = turnY + dx * turnSin + dy * turnCos;
        }
        if (zoom != 1) {
            x = zoomX + (x - zoomX) * zoom;
            y = zoomY + (y - zoomY) * zoom;
        }
        corners[i] = x;
        corners[i + 1] = y;
        corners[i + 2] = u;
        corners[i + 3] = v;
        colors[count++] = opacity == 1 ? color : Colors.fade(color, opacity);
    }

    private void quad(float x0, float y0, float u0, float v0, int c0, float x1, float y1, float u1, float v1, int c1,
                      float x2, float y2, float u2, float v2, int c2, float x3, float y3, float u3, float v3, int c3) {
        float minX = Math.min(Math.min(x0, x1), Math.min(x2, x3)), maxX = Math.max(Math.max(x0, x1), Math.max(x2, x3));
        float minY = Math.min(Math.min(y0, y1), Math.min(y2, y3)), maxY = Math.max(Math.max(y0, y1), Math.max(y2, y3));
        boolean isTurned = turnSin != 0 || turnCos != 1;
        if (!isTurned && (minX >= right || maxX <= left || minY >= bottom || maxY <= top)) return;
        if (isTurned || minX >= left && maxX <= right && minY >= top && maxY <= bottom) {
            corner(x0, y0, u0, v0, c0);
            corner(x1, y1, u1, v1, c1);
            corner(x2, y2, u2, v2, c2);
            corner(x3, y3, u3, v3, c3);
            return;
        }

        store(0, x0, y0, u0, v0, c0);
        store(1, x1, y1, u1, v1, c1);
        store(2, x2, y2, u2, v2, c2);
        store(3, x3, y3, u3, v3, c3);
        int points = cut(4, 0, left, 1);
        points = cut(points, 0, right, -1);
        points = cut(points, 1, top, 1);
        points = cut(points, 1, bottom, -1);
        for (int i = 1; i + 1 < points; i += 2) {
            restore(0);
            restore(i);
            restore(i + 1);
            restore(Math.min(i + 2, points - 1));
        }
    }

    private void store(int index, float x, float y, float u, float v, int color) {
        int i = index * 8;
        cut[i] = x;
        cut[i + 1] = y;
        cut[i + 2] = u;
        cut[i + 3] = v;
        cut[i + 4] = Colors.alpha(color);
        cut[i + 5] = Colors.red(color);
        cut[i + 6] = Colors.green(color);
        cut[i + 7] = Colors.blue(color);
    }

    private void restore(int index) {
        int i = index * 8;
        corner(cut[i], cut[i + 1], cut[i + 2], cut[i + 3], Colors.of(Math.round(cut[i + 4]), Math.round(cut[i + 5]), Math.round(cut[i + 6]), Math.round(cut[i + 7])));
    }

    /** Keeps one side of a line. */
    private int cut(int points, int axis, float at, int sign) {
        int kept = 0;
        for (int i = 0; i < points; i++) {
            int a = i * 8, b = (i + 1) % points * 8;
            float inA = (cut[a + axis] - at) * sign, inB = (cut[b + axis] - at) * sign;
            if (inA >= 0) System.arraycopy(cut, a, other, kept++ * 8, 8);
            if (inA >= 0 != inB >= 0) {
                float t = inA / (inA - inB);
                for (int j = 0; j < 8; j++) other[kept * 8 + j] = cut[a + j] + (cut[b + j] - cut[a + j]) * t;
                kept++;
            }
        }
        float[] swap = cut;
        cut = other;
        other = swap;
        return kept;
    }

    // ---------- Shapes in one color

    private void plain(float x0, float y0, int c0, float x1, float y1, int c1, float x2, float y2, int c2, float x3, float y3, int c3) {
        Atlas atlas = Atlas.get();
        use(atlas.texture);
        float u = 1.5f / atlas.texture.image().width, v = 1.5f / atlas.texture.image().height;
        quad(x0, y0, u, v, c0, x1, y1, u, v, c1, x2, y2, u, v, c2, x3, y3, u, v, c3);
    }

    /** Without smooth edges: for rectangles on whole pixels. */
    public void rect(float x, float y, float width, float height, int color) { gradient(x, y, width, height, color, color, false); }

    public void gradient(float x, float y, float width, float height, int first, int last, boolean isVertical) {
        int side = isVertical ? first : last, down = isVertical ? last : first;
        plain(x, y, first, x, y + height, down, x + width, y + height, last, x + width, y, side);
    }

    /** For the choice of a color: one color for each corner. */
    public void corners(float x, float y, float width, float height, int topLeft, int topRight, int bottomRight, int bottomLeft) {
        plain(x, y, topLeft, x, y + height, bottomLeft, x + width, y + height, bottomRight, x + width, y, topRight);
    }

    /** Any flat shape with four corners, without smooth edges. */
    public void shape(float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3, int color) { plain(x0, y0, color, x1, y1, color, x2, y2, color, x3, y3, color); }

    /** The outline of a rectangle with round corners: the points, and the way out of each one. */
    private static float[] outline(float x, float y, float width, float height, float r0, float r1, float r2, float r3) {
        float most = Math.min(width, height) / 2;
        float[] radius = {Math.min(r0, most), Math.min(r1, most), Math.min(r2, most), Math.min(r3, most)};
        int points = 0;
        int[] steps = new int[4];
        for (int i = 0; i < 4; i++) points += (steps[i] = radius[i] < 0.5f ? 1 : Math.min(16, 2 + (int) (Math.sqrt(radius[i]) * 1.6))) + 1;
        float[] result = new float[points * 4];
        int at = 0;
        for (int i = 0; i < 4; i++) {
            float r = Math.max(0, radius[i]);
            float cx = i == 0 || i == 3 ? x + r : x + width - r, cy = i < 2 ? y + r : y + height - r;
            for (int j = 0; j <= steps[i]; j++) {
                double angle = Math.PI / 2 * (i + 2 + j / (double) steps[i]);
                float dx = (float) Math.cos(angle), dy = (float) Math.sin(angle);
                result[at++] = cx + dx * r;
                result[at++] = cy + dy * r;
                result[at++] = dx;
                result[at++] = dy;
            }
        }
        return result;
    }

    private void ring(float[] outline, float from, int fromColor, float to, int toColor) {
        for (int i = 0; i < outline.length; i += 4) {
            int j = (i + 4) % outline.length;
            float ax = outline[i], ay = outline[i + 1], anx = outline[i + 2], any = outline[i + 3];
            float bx = outline[j], by = outline[j + 1], bnx = outline[j + 2], bny = outline[j + 3];
            plain(ax + anx * from, ay + any * from, fromColor, ax + anx * to, ay + any * to, toColor,
                bx + bnx * to, by + bny * to, toColor, bx + bnx * from, by + bny * from, fromColor);
        }
    }

    private void inside(float[] outline, float offset, int color) {
        int points = outline.length / 4;
        for (int i = 1; i + 1 < points; i += 2) {
            int a = i * 4, b = a + 4, c = Math.min(i + 2, points - 1) * 4;
            plain(outline[0] + outline[2] * offset, outline[1] + outline[3] * offset, color, outline[c] + outline[c + 2] * offset, outline[c + 1] + outline[c + 3] * offset, color,
                outline[b] + outline[b + 2] * offset, outline[b + 1] + outline[b + 3] * offset, color, outline[a] + outline[a + 2] * offset, outline[a + 1] + outline[a + 3] * offset, color);
        }
    }

    public void round(float x, float y, float width, float height, float radius, int color) { round(x, y, width, height, radius, radius, radius, radius, color); }

    /** One radius for each corner: top left, top right, bottom right, bottom left. */
    public void round(float x, float y, float width, float height, float topLeft, float topRight, float bottomRight, float bottomLeft, int color) {
        if (width <= 0 || height <= 0 || Colors.alpha(color) == 0 || !isVisible(x - 1, y - 1, width + 2, height + 2) && turnSin == 0) return;
        float[] outline = outline(x, y, width, height, topLeft, topRight, bottomRight, bottomLeft);
        inside(outline, -0.5f, color);
        ring(outline, -0.5f, color, 0.5f, color & 0xffffff);
    }

    /** A line around a rectangle, inside of its edge. */
    public void border(float x, float y, float width, float height, float radius, float thickness, int color) {
        float[] outline = outline(x, y, width, height, radius, radius, radius, radius);
        float inner = Math.max(-Math.min(width, height) / 2, -thickness);
        ring(outline, inner - 0.5f, color & 0xffffff, inner + 0.5f, color);
        if (thickness > 1) ring(outline, inner + 0.5f, color, -0.5f, color);
        ring(outline, -0.5f, color, 0.5f, color & 0xffffff);
    }

    /** Light or shade around a rectangle, that goes away softly. */
    public void glow(float x, float y, float width, float height, float radius, float size, int color) {
        if (size < 0.5f) return;
        float[] outline = outline(x, y, width, height, radius, radius, radius, radius);
        final int steps = 6;
        for (int i = 0; i < steps; i++) {
            float a = i / (float) steps, b = (i + 1) / (float) steps;
            ring(outline, a * size, Colors.fade(color, (1 - a) * (1 - a)), b * size, Colors.fade(color, (1 - b) * (1 - b)));
        }
    }

    public void circle(float x, float y, float radius, int color) { round(x - radius, y - radius, radius * 2, radius * 2, radius, color); }

    public void line(float x0, float y0, float x1, float y1, float thickness, int color) {
        float dx = x1 - x0, dy = y1 - y0, length = (float) Math.sqrt(dx * dx + dy * dy);
        if (length < 0.01f) return;
        float nx = -dy / length, ny = dx / length, in = Math.max(0, thickness / 2 - 0.5f), out = thickness / 2 + 0.5f;
        int none = color & 0xffffff;
        plain(x0 + nx * out, y0 + ny * out, none, x1 + nx * out, y1 + ny * out, none, x1 + nx * in, y1 + ny * in, color, x0 + nx * in, y0 + ny * in, color);
        plain(x0 + nx * in, y0 + ny * in, color, x1 + nx * in, y1 + ny * in, color, x1 - nx * in, y1 - ny * in, color, x0 - nx * in, y0 - ny * in, color);
        plain(x0 - nx * in, y0 - ny * in, color, x1 - nx * in, y1 - ny * in, color, x1 - nx * out, y1 - ny * out, none, x0 - nx * out, y0 - ny * out, none);
    }

    // ---------- Pictures

    public void image(Texture picture, float x, float y, float width, float height) { image(picture, x, y, width, height, 0, 0, 1, 1, -1); }

    public void image(Texture picture, float x, float y, float width, float height, float u0, float v0, float u1, float v1, int color) {
        use(picture);
        quad(x, y, u0, v0, color, x, y + height, u0, v1, color, x + width, y + height, u1, v1, color, x + width, y, u1, v0, color);
    }

    private void piece(Atlas atlas, Atlas.Piece piece, float x, float y, float width, float height, int color) {
        float w = atlas.texture.image().width, h = atlas.texture.image().height;
        image(atlas.texture, x, y, width, height, piece.x / w, piece.y / h, (piece.x + piece.width) / w, (piece.y + piece.height) / h, color);
    }

    public static boolean hasIcon(String name) { return Atlas.get().icons.containsKey(name); }

    /** In the middle of a square, with its own proportions. */
    public void icon(String name, float x, float y, float size, int color) {
        Atlas atlas = Atlas.get();
        Atlas.Piece piece = atlas.icons.get(name);
        if (piece == null) return;
        float scale = size / Math.max(piece.width, piece.height), w = piece.width * scale, h = piece.height * scale;
        piece(atlas, piece, x + (size - w) / 2, y + (size - h) / 2, w, h, color);
    }

    public void item(Object item, float x, float y, float size, boolean hasCount) {
        if (!isVisible(x, y, size, size) || opacity < 0.5f) return; // The game draws it: it cannot be half there
        flush();
        surface.item(item, zoomX + (x - zoomX) * zoom, zoomY + (y - zoomY) * zoom, size * zoom, hasCount);
    }

    public void player(float x, float y, float width, float height) {
        if (opacity < 0.5f) return;
        flush();
        surface.player(x, y, width, height);
    }

    // ---------- Letters

    /** A sign of the game that changes the color, such as §a. */
    private static boolean isCode(String text, int i) { return text.charAt(i) == '\u00a7' && i + 1 < text.length(); }

    /** The code of the color that looks the most like this one: the texts of the newest games have any color. */
    public static char code(int color) {
        int best = 0, least = Integer.MAX_VALUE;
        for (int i = 0; i < CODE_COLORS.length; i++) {
            int red = Colors.red(color) - Colors.red(CODE_COLORS[i]), green = Colors.green(color) - Colors.green(CODE_COLORS[i]), blue = Colors.blue(color) - Colors.blue(CODE_COLORS[i]);
            int far = red * red + green * green + blue * blue;
            if (far >= least) continue;
            least = far;
            best = i;
        }
        return CODES.charAt(best);
    }

    public static float textWidth(String text, float size, boolean isBold) {
        Atlas.Font font = Atlas.get().font(size, isBold);
        float width = 0;
        for (int i = 0; i < text.length(); i++) {
            if (isCode(text, i)) i++;
            else width += font.letter(text.charAt(i)).advance;
        }
        return width * size / font.size;
    }

    /** The y is the middle of the capital letters. The align goes from 0, x is on the left, to 1, x is on the right. */
    public void text(String text, float x, float y, float size, boolean isBold, int color, float align) {
        if (text.isEmpty() || size <= 0) return;
        Atlas atlas = Atlas.get();
        Atlas.Font font = atlas.font(size, isBold);
        float scale = size / font.size;
        if (align != 0) x -= textWidth(text, size, isBold) * align;
        y += CAPITALS / 2 * size - font.ascent * scale;
        if (turnSin == 0 && turnCos == 1) {
            x = Math.round(x);
            y = Math.round(y);
        }
        int now = color;
        for (int i = 0; i < text.length(); i++) {
            char letter = text.charAt(i);
            if (isCode(text, i)) {
                char code = Character.toLowerCase(text.charAt(++i));
                int index = CODES.indexOf(code);
                if (index >= 0) now = color & 0xff000000 | CODE_COLORS[index];
                else if (code == 'r') now = color;
                continue;
            }
            Atlas.Piece piece = font.letter(letter);
            if (piece.width > 0) piece(atlas, piece, x + piece.left * scale, y + piece.top * scale, piece.width * scale, piece.height * scale, now);
            x += piece.advance * scale;
        }
    }

    /** One letter of a text that is around x, exactly where text() puts it, but higher or lower by some pixels. */
    public void letter(String text, int index, float x, float y, float size, boolean isBold, int color, float lower) {
        Atlas atlas = Atlas.get();
        Atlas.Font font = atlas.font(size, isBold);
        float scale = size / font.size;
        x = Math.round(x - textWidth(text, size, isBold) / 2) + textWidth(text.substring(0, index), size, isBold);
        y = Math.round(y + CAPITALS / 2 * size - font.ascent * scale) + lower;
        Atlas.Piece piece = font.letter(text.charAt(index));
        piece(atlas, piece, x + piece.left * scale, y + piece.top * scale, piece.width * scale, piece.height * scale, color);
    }

    /** Where an icon has something, on a grid that covers its square: from 0 to 1, line by line. */
    public static float[] iconGrid(String name, int cells) {
        float[] grid = new float[cells * cells];
        Atlas atlas = Atlas.get();
        Atlas.Piece piece = atlas.icons.get(name);
        if (piece == null) return grid;
        float side = Math.max(piece.width, piece.height) / (float) cells, left = (piece.width - side * cells) / 2, top = (piece.height - side * cells) / 2;
        for (int i = 0; i < grid.length; i++) {
            int x0 = Math.round(left + i % cells * side), y0 = Math.round(top + i / cells * side), x1 = Math.round(left + (i % cells + 1) * side), y1 = Math.round(top + (i / cells + 1) * side), sum = 0;
            for (int y = Math.max(0, y0); y < Math.min(piece.height, y1); y++) for (int x = Math.max(0, x0); x < Math.min(piece.width, x1); x++) sum += Colors.alpha(atlas.texture.image().get(piece.x + x, piece.y + y));
            grid[i] = sum / 255f / Math.max(1, (x1 - x0) * (y1 - y0));
        }
        return grid;
    }

    /** Smaller when there is not enough room. */
    public static float fit(String text, float room, float size, boolean isBold) {
        float width = textWidth(text, size, isBold);
        return width <= room ? size : size * room / width;
    }

    /** Ends with three dots when there is not enough room. */
    public static String shorten(String text, float room, float size, boolean isBold) {
        if (textWidth(text, size, isBold) <= room) return text;
        int end = text.length();
        while (end > 0 && textWidth(text.substring(0, end) + "...", size, isBold) > room) end--;
        return text.substring(0, end) + "...";
    }

    public static List<String> lines(String text, float room, float size, boolean isBold) {
        List<String> lines = new ArrayList<>();
        for (String part : text.split("\n")) {
            String line = "";
            for (String word : part.split(" ")) {
                String longer = line.isEmpty() ? word : line + " " + word;
                if (!line.isEmpty() && textWidth(longer, size, isBold) > room) {
                    lines.add(line);
                    line = word;
                } else {
                    line = longer;
                }
            }
            lines.add(line);
        }
        return lines;
    }
}
