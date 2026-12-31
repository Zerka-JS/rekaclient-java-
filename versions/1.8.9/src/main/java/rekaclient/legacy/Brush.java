package rekaclient.legacy;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import rekaclient.Reka;
import rekaclient.cosmetics.Colors;
import rekaclient.cosmetics.Painter;
import rekaclient.cosmetics.Texture;

/** Draws the cosmetics where the game draws its entities. One unit is a sixteenth of a block. */
final class Brush implements Painter {
    private static final Identifier GLINT = new Identifier("textures/misc/enchanted_item_glint.png");

    private final int skin;
    private final boolean isKnife, isEnchanted;

    private Brush(int skin, boolean isKnife, boolean isEnchanted) {
        this.skin = skin;
        this.isKnife = isKnife;
        this.isEnchanted = isEnchanted;
    }

    private static int number(Identifier picture) {
        MinecraftClient.getInstance().getTextureManager().bindTextureInner(picture);
        return GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
    }

    /** What is worn has the shadows of the game. */
    static Brush worn() { return new Brush(0, false, false); }

    /** The shadows of the knives are painted on them. The skin is the one of the arms, in front of the camera, or null. */
    static Brush knife(Identifier skin, boolean isEnchanted) { return new Brush(skin == null ? 0 : number(skin), true, isEnchanted); }

    @Override public void draw(Texture texture, boolean glows, boolean canGlint, Shape shape) {
        boolean isSkin = texture == Texture.SKIN;
        int picture = isSkin ? skin : Pictures.ALL.get(texture), glint = isEnchanted && canGlint ? number(GLINT) : 0;
        Gl.begin();
        GL11.glPushMatrix();
        GL11.glScalef(1 / 16f, 1 / 16f, 1 / 16f);
        GL11.glDisable(GL11.GL_CULL_FACE); // A shape can be on the left hand, or turned around: its corners go the other way
        GL11.glEnable(GL11.GL_ALPHA_TEST);
        GL11.glAlphaFunc(GL11.GL_GREATER, 0.1f);
        GL11.glEnable(GL11.GL_BLEND);
        GL14.glBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glDepthMask(true);
        if (glows || isKnife && !isSkin) GL11.glDisable(GL11.GL_LIGHTING);
        else {
            GL11.glEnable(GL11.GL_LIGHTING);
            GL11.glEnable(GL11.GL_NORMALIZE);
        }
        boolean shines = isKnife && !isSkin && Reka.mods.mood.glow() > 0;
        if (glows || shines) Gl.setLightPicture(false); // The darkness of the world does not reach it
        GL11.glColor4f(1, 1, 1, 1);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, picture);
        send(shape);
        if (glint != 0) shine(shape, glint);
        if (shines) Glow.add(shape);
        GL11.glPopMatrix();
        Gl.end();
    }

    @Override public void paint(Object picture, boolean isSolid, Paint shape) {
        Gl.begin();
        Gl.flat();
        GL11.glPushMatrix();
        GL11.glScalef(1 / 16f, 1 / 16f, 1 / 16f);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glDepthMask(isSolid);
        Gl.setLightPicture(picture != null);
        if (picture != null) {
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, (Integer) picture);
            GL11.glEnable(GL11.GL_ALPHA_TEST);
            GL11.glAlphaFunc(GL11.GL_GREATER, 0.1f);
        } else {
            GL11.glDisable(GL11.GL_TEXTURE_2D);
        }
        BufferBuilder out = Tessellator.getInstance().getBuffer();
        out.begin(GL11.GL_QUADS, picture != null ? VertexFormats.POSITION_TEXTURE_COLOR : VertexFormats.POSITION_COLOR);
        shape.emit((x, y, z, u, v, color) -> {
            out.vertex(x, y, z);
            if (picture != null) out.texture(u, v);
            out.color(color >> 16 & 255, color >> 8 & 255, color & 255, color >>> 24).next();
        });
        Tessellator.getInstance().draw();
        GL11.glPopMatrix();
        Gl.end();
    }

    /** The game keeps ((int) side * 127) & 255, where any side that is not straight becomes 0. As 127 * 127 & 255 is 1, this gives it the right byte. */
    private static float side(float side) { return Math.round(side * 127) * 127; }

    static void send(Shape shape) {
        BufferBuilder out = Tessellator.getInstance().getBuffer();
        out.begin(GL11.GL_QUADS, VertexFormats.POSITION_UV_NORMAL);
        shape.emit((x, y, z, u, v, normalX, normalY, normalZ) -> out.vertex(x, y, z).texture(u, v).normal(side(normalX), side(normalY), side(normalZ)).next());
        Tessellator.getInstance().draw();
    }

    /** The light of the enchantments, twice and in two directions as the game does. */
    private static void shine(Shape shape, int picture) {
        int color = Interface.glint(0xff8040cc);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glDepthMask(false);
        GL11.glDepthFunc(GL11.GL_EQUAL);
        GL11.glBlendFunc(GL11.GL_SRC_COLOR, GL11.GL_ONE);
        GL13.glMultiTexCoord2f(GL13.GL_TEXTURE1, 240, 240);
        GL11.glColor4f(Colors.red(color) / 255f, Colors.green(color) / 255f, Colors.blue(color) / 255f, 1);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, picture);
        long time = System.currentTimeMillis();
        for (int i = 0; i < 2; i++) {
            GL11.glMatrixMode(GL11.GL_TEXTURE);
            GL11.glPushMatrix();
            GL11.glTranslatef(i == 0 ? time % 3000 / 3000f : -(time % 4873) / 4873f, 0, 0);
            GL11.glRotatef(i == 0 ? -50 : 10, 0, 0, 1);
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            send(shape);
            GL11.glMatrixMode(GL11.GL_TEXTURE);
            GL11.glPopMatrix();
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
        }
    }
}
