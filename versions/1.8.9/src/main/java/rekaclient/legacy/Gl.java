package rekaclient.legacy;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;

/**
 * The game remembers what it asked to the graphics card, so as not to ask it twice. What we change between begin() and end() comes back
 * as it was, without the game knowing.
 */
final class Gl {
    private Gl() {}

    static void begin() {
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_TEXTURE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT | GL11.GL_LIGHTING_BIT | GL11.GL_TRANSFORM_BIT | GL11.GL_LINE_BIT);
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
    }

    static void end() { GL11.glPopAttrib(); }

    /** For flat shapes with colors, which have their own lights. */
    static void flat() {
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glDisable(GL11.GL_FOG);
        GL11.glEnable(GL11.GL_BLEND);
        org.lwjgl.opengl.GL14.glBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        GL11.glShadeModel(GL11.GL_SMOOTH);
        GL11.glDepthMask(false);
    }

    /** The light of the world, which the game gives with a second picture. */
    static void setLightPicture(boolean isOn) {
        GL13.glActiveTexture(GL13.GL_TEXTURE1);
        if (isOn) GL11.glEnable(GL11.GL_TEXTURE_2D);
        else GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
    }
}
