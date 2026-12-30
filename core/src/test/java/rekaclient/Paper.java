package rekaclient;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import javax.imageio.ImageIO;
import rekaclient.cosmetics.Colors;
import rekaclient.cosmetics.Image;
import rekaclient.cosmetics.Texture;
import rekaclient.draw.Canvas;

/** Draws what a graphics card would draw, to look at the menu without the game. */
final class Paper implements Canvas.Surface {
    final int width, height;
    final int[] pixels;
    int quads, calls;

    Paper(int width, int height, int color) {
        this.width = width;
        this.height = height;
        Arrays.fill(pixels = new int[width * height], color);
    }

    @Override public void draw(Texture texture, float[] corners, int[] colors, int count) {
        calls++;
        quads += count / 4;
        for (int i = 0; i < count * 4; i++) if (Float.isNaN(corners[i]) || Float.isInfinite(corners[i])) throw new AssertionError("A corner is not a number");
        for (int i = 0; i < count; i += 4) {
            triangle(texture, corners, colors, i, i + 1, i + 2);
            triangle(texture, corners, colors, i, i + 2, i + 3);
        }
    }

    private void triangle(Texture texture, float[] p, int[] c, int i0, int i1, int i2) {
        float x0 = p[i0 * 4], y0 = p[i0 * 4 + 1], x1 = p[i1 * 4], y1 = p[i1 * 4 + 1], x2 = p[i2 * 4], y2 = p[i2 * 4 + 1];
        float area = (x1 - x0) * (y2 - y0) - (y1 - y0) * (x2 - x0);
        if (area == 0) return;
        int left = Math.max(0, (int) Math.floor(Math.min(x0, Math.min(x1, x2)))), right = Math.min(width - 1, (int) Math.ceil(Math.max(x0, Math.max(x1, x2))));
        int top = Math.max(0, (int) Math.floor(Math.min(y0, Math.min(y1, y2)))), bottom = Math.min(height - 1, (int) Math.ceil(Math.max(y0, Math.max(y1, y2))));
        for (int y = top; y <= bottom; y++) for (int x = left; x <= right; x++) {
            float px = x + 0.5f, py = y + 0.5f;
            float w0 = ((x1 - px) * (y2 - py) - (y1 - py) * (x2 - px)) / area, w1 = ((x2 - px) * (y0 - py) - (y2 - py) * (x0 - px)) / area, w2 = 1 - w0 - w1;
            if (!isInside(w0, x1, y1, x2, y2, area) || !isInside(w1, x2, y2, x0, y0, area) || !isInside(w2, x0, y0, x1, y1, area)) continue;
            float a = 0, r = 0, g = 0, b = 0;
            int[] corner = {c[i0], c[i1], c[i2]};
            float[] weight = {w0, w1, w2};
            for (int i = 0; i < 3; i++) {
                a += weight[i] * Colors.alpha(corner[i]);
                r += weight[i] * Colors.red(corner[i]);
                g += weight[i] * Colors.green(corner[i]);
                b += weight[i] * Colors.blue(corner[i]);
            }
            float[] t = sample(texture.image(), w0 * p[i0 * 4 + 2] + w1 * p[i1 * 4 + 2] + w2 * p[i2 * 4 + 2], w0 * p[i0 * 4 + 3] + w1 * p[i1 * 4 + 3] + w2 * p[i2 * 4 + 3]);
            a = a / 255 * t[0];
            int under = pixels[y * width + x];
            pixels[y * width + x] = 0xff000000 | mix(Colors.red(under), r * t[1], a) << 16 | mix(Colors.green(under), g * t[2], a) << 8 | mix(Colors.blue(under), b * t[3], a);
        }
    }

    /** Only one of two shapes gets the pixels on their common edge. */
    private static boolean isInside(float weight, float ax, float ay, float bx, float by, float area) {
        if (weight != 0) return weight > 0;
        float dx = area > 0 ? bx - ax : ax - bx, dy = area > 0 ? by - ay : ay - by;
        return dy < 0 || dy == 0 && dx > 0;
    }

    private static int mix(int under, float over, float a) { return Math.max(0, Math.min(255, Math.round(under + (over - under) * a))); }

    private static float[] sample(Image image, float u, float v) {
        float x = u * image.width - 0.5f, y = v * image.height - 0.5f;
        int left = (int) Math.floor(x), top = (int) Math.floor(y);
        float[] result = new float[4];
        for (int i = 0; i < 4; i++) {
            int color = image.get(Math.max(0, Math.min(image.width - 1, left + (i & 1))), Math.max(0, Math.min(image.height - 1, top + (i >> 1))));
            float weight = ((i & 1) == 0 ? 1 - (x - left) : x - left) * ((i >> 1) == 0 ? 1 - (y - top) : y - top) / 255;
            result[0] += weight * Colors.alpha(color);
            result[1] += weight * Colors.red(color);
            result[2] += weight * Colors.green(color);
            result[3] += weight * Colors.blue(color);
        }
        return result;
    }

    @Override public void item(Object item, float x, float y, float size, boolean hasCount) {}
    @Override public void player(float x, float y, float width, float height) {}

    void save(String name) throws IOException {
        String folder = System.getProperty("pictures");
        if (folder == null) return;
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        image.setRGB(0, 0, width, height, pixels, 0, width);
        new File(folder).mkdirs();
        ImageIO.write(image, "png", new File(folder, name + ".png"));
    }
}
