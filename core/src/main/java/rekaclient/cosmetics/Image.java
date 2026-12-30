package rekaclient.cosmetics;

/** A picture in memory. */
public final class Image {
    public final int width, height;
    public final int[] pixels; // 0xAARRGGBB, line by line

    public Image(int width, int height) { this(width, height, new int[width * height]); }

    public Image(int width, int height, int[] pixels) {
        this.width = width;
        this.height = height;
        this.pixels = pixels;
    }

    /** Transparent outside of the picture. */
    public int get(int x, int y) { return x < 0 || y < 0 || x >= width || y >= height ? 0 : pixels[y * width + x]; }

    public void set(int x, int y, int color) { pixels[y * width + x] = color; }

    /** Copies a whole picture into this one. */
    public void put(Image other, int left, int top) {
        for (int y = 0; y < other.height; y++) System.arraycopy(other.pixels, y * other.width, pixels, (top + y) * width + left, other.width);
    }
}
