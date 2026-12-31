package rekaclient.legacy;

import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import rekaclient.Reka;
import rekaclient.cosmetics.Colors;
import rekaclient.cosmetics.Painter;

/** The light around the knives. They are drawn once more, alone, and Filters makes a halo with that. */
final class Glow {
    private static final class Shown {
        final Painter.Shape shape;
        final FloatBuffer lens = matrix(GL11.GL_PROJECTION_MATRIX), place = matrix(GL11.GL_MODELVIEW_MATRIX);
        Shown(Painter.Shape shape) { this.shape = shape; }
    }

    private static final List<Shown> ALL = new ArrayList<>();
    private static boolean isInWorld;

    private Glow() {}

    private static FloatBuffer matrix(int name) {
        FloatBuffer matrix = BufferUtils.createFloatBuffer(16);
        GL11.glGetFloat(name, matrix);
        return matrix;
    }

    /** What the interface draws has no halo: its pictures of the player come after the world. */
    static void begin(boolean isInWorld) {
        ALL.clear();
        Glow.isInWorld = isInWorld;
    }

    /** Where the graphics card would draw it now. */
    static void add(Painter.Shape shape) { if (isInWorld) ALL.add(new Shown(shape)); }

    /** While the depth of what was drawn with them is still there. */
    static void draw() {
        if (ALL.isEmpty()) return;
        Filters.glow(Glow::drawShapes, Reka.mods.mood.glow(), Reka.mods.mood.solid());
        ALL.clear();
    }

    private static void drawShapes() {
        int color = Reka.mods.mood.glowColor();
        GL11.glPushAttrib(GL11.GL_POLYGON_BIT);
        Gl.flat();
        Gl.setLightPicture(false);
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glDepthFunc(GL11.GL_LEQUAL);
        GL11.glEnable(GL11.GL_POLYGON_OFFSET_FILL);
        GL11.glPolygonOffset(-1, -4); // The knives themselves are there already
        GL11.glColor4f(Colors.red(color) / 255f, Colors.green(color) / 255f, Colors.blue(color) / 255f, 1);
        for (Shown shown : ALL) {
            GL11.glMatrixMode(GL11.GL_PROJECTION);
            GL11.glPushMatrix();
            GL11.glLoadMatrix(shown.lens);
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            GL11.glPushMatrix();
            GL11.glLoadMatrix(shown.place);
            Brush.send(shown.shape);
            GL11.glPopMatrix();
            GL11.glMatrixMode(GL11.GL_PROJECTION);
            GL11.glPopMatrix();
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
        }
        GL11.glPopAttrib();
    }
}
