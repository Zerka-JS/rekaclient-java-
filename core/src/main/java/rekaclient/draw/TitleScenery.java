package rekaclient.draw;

import java.io.IOException;
import java.io.InputStream;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import javax.imageio.ImageIO;
import rekaclient.cosmetics.Image;
import rekaclient.cosmetics.Texture;

/** The title screen of Rekaclient: its name in front of a night landscape that turns slowly. The pictures are the ones of the Bedrock version. */
public final class TitleScenery {
    private static final int CELLS = 12; // On each side of the cube: a flat triangle cannot follow the perspective, small ones can
    private static final float NEAR = 0.04f;

    /** For each side: its middle, then where its right and its bottom go. The player looks towards +z, with +x on their right. */
    private static final float[][] SIDES = {
        {0, 0, 1, 1, 0, 0, 0, -1, 0}, {1, 0, 0, 0, 0, -1, 0, -1, 0}, {0, 0, -1, -1, 0, 0, 0, -1, 0},
        {-1, 0, 0, 0, 0, 1, 0, -1, 0}, {0, 1, 0, 1, 0, 0, 0, 0, 1}, {0, -1, 0, 1, 0, 0, 0, 0, -1},
    };

    private static TitleScenery instance;
    private final Texture[] sides = new Texture[6];
    private final Texture name = load("title", true);
    private final float[] corners = new float[CELLS * CELLS * 16];
    private final int[] colors = new int[CELLS * CELLS * 4];

    private TitleScenery() {
        for (int i = 0; i < sides.length; i++) sides[i] = load("panorama_" + i, false);
        Arrays.fill(colors, -1);
    }

    private static Texture load(String name, boolean isSmooth) {
        try (InputStream file = TitleScenery.class.getResourceAsStream("/assets/rekaclient/textures/title/" + name + ".png")) {
            BufferedImage picture = ImageIO.read(file);
            int width = picture.getWidth(), height = picture.getHeight();
            return new Texture(new Image(width, height, picture.getRGB(0, 0, width, height, null, 0, width)), isSmooth);
        } catch (IOException problem) {
            throw new IllegalStateException("A picture of the title screen cannot be read: " + name, problem);
        }
    }

    /** The name is in the middle of the given height, in real pixels like everything here. */
    public static void draw(Canvas.Surface surface, int width, int height, double time, float nameY, float nameHeight) {
        if (instance == null) instance = new TitleScenery();
        instance.drawAll(surface, width, height, time, nameY, nameHeight);
    }

    private void drawAll(Canvas.Surface surface, int width, int height, double time, float nameY, float nameHeight) {
        float yaw = (float) Math.toRadians(time * 1.6 % 360), sy = (float) Math.sin(yaw), cy = (float) Math.cos(yaw), zoom = height / 2f / (float) Math.tan(Math.toRadians(42.5));
        final float sp = (float) Math.sin(0.14), cp = (float) Math.cos(0.14); // A little upwards, where the stars are
        float[] x = new float[(CELLS + 1) * (CELLS + 1)], y = new float[x.length], depth = new float[x.length];
        for (int i = 0; i < sides.length; i++) {
            float[] side = SIDES[i];
            for (int row = 0; row <= CELLS; row++) for (int column = 0; column <= CELLS; column++) {
                float a = 2f * column / CELLS - 1, b = 2f * row / CELLS - 1;
                float px = side[0] + side[3] * a + side[6] * b, py = side[1] + side[4] * a + side[7] * b, pz = side[2] + side[5] * a + side[8] * b;
                float rx = px * cy - pz * sy, rz = px * sy + pz * cy, ry = py * cp - rz * sp;
                rz = py * sp + rz * cp;
                int at = row * (CELLS + 1) + column;
                depth[at] = rz;
                x[at] = width / 2f + rx / Math.max(rz, NEAR) * zoom;
                y[at] = height / 2f - ry / Math.max(rz, NEAR) * zoom;
            }
            int count = 0;
            for (int row = 0; row < CELLS; row++) for (int column = 0; column < CELLS; column++) {
                int at = row * (CELLS + 1) + column;
                int[] places = {at, at + CELLS + 1, at + CELLS + 2, at + 1};
                float left = Float.MAX_VALUE, right = -left, top = left, bottom = -left;
                boolean isBehind = false;
                for (int place : places) {
                    isBehind |= depth[place] <= NEAR;
                    left = Math.min(left, x[place]);
                    right = Math.max(right, x[place]);
                    top = Math.min(top, y[place]);
                    bottom = Math.max(bottom, y[place]);
                }
                if (isBehind || right < 0 || bottom < 0 || left > width || top > height) continue;
                for (int corner = 0; corner < 4; corner++) {
                    int out = count++ * 4;
                    corners[out] = x[places[corner]];
                    corners[out + 1] = y[places[corner]];
                    corners[out + 2] = (column + (corner >= 2 ? 1 : 0)) / (float) CELLS;
                    corners[out + 3] = (row + (corner == 1 || corner == 2 ? 1 : 0)) / (float) CELLS;
                }
            }
            surface.draw(sides[i], corners, colors, count);
        }
        float wide = nameHeight * name.image().width / name.image().height;
        if (wide > width * 0.9f) nameHeight *= width * 0.9f / wide;
        wide = nameHeight * name.image().width / name.image().height;
        float left = (width - wide) / 2, top = nameY - nameHeight / 2;
        surface.draw(name, new float[]{left, top, 0, 0, left, top + nameHeight, 0, 1, left + wide, top + nameHeight, 1, 1, left + wide, top, 1, 0}, new int[]{-1, -1, -1, -1}, 4);
    }
}
