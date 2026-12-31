package rekaclient.legacy;

import net.minecraft.class_0_686;
import net.minecraft.client.GlStateManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.DiffuseLighting;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import org.lwjgl.opengl.GL11;
import rekaclient.cosmetics.Texture;
import rekaclient.draw.Canvas;

/** Draws our flat shapes with the interface of the game. */
final class Flat implements Canvas.Surface {
    private static final Identifier INVENTORY = new Identifier("textures/gui/container/inventory.png");

    private final MinecraftClient minecraft = MinecraftClient.getInstance();
    private final float scale = 1f / new class_0_686(minecraft).method_0_2463(); // From the real pixels to the ones of the interface

    @Override public void draw(Texture texture, float[] corners, int[] colors, int count) {
        if (count == 0) return;
        Gl.begin();
        Gl.flat();
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, Pictures.ALL.get(texture));
        BufferBuilder out = Tessellator.getInstance().getBuffer();
        out.begin(GL11.GL_QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
        for (int i = 0; i < count; i++) {
            int color = colors[i];
            out.vertex(corners[i * 4] * scale, corners[i * 4 + 1] * scale, 0).texture(corners[i * 4 + 2], corners[i * 4 + 3]).color(color >> 16 & 255, color >> 8 & 255, color & 255, color >>> 24).next();
        }
        Tessellator.getInstance().draw();
        Gl.end();
    }

    @Override public void blur(float pixels) { Filters.soften(pixels); }

    /** A part of a picture of the game, from u, v to u, v, on 16 pixels. */
    private void picture(Identifier picture, float left, float top, float right, float bottom) {
        minecraft.getTextureManager().bindTextureInner(picture);
        Gl.begin();
        Gl.flat();
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glColor4f(1, 1, 1, 1);
        BufferBuilder out = Tessellator.getInstance().getBuffer();
        out.begin(GL11.GL_QUADS, VertexFormats.POSITION_TEXTURE);
        out.vertex(0, 0, 0).texture(left, top).next();
        out.vertex(0, 16, 0).texture(left, bottom).next();
        out.vertex(16, 16, 0).texture(right, bottom).next();
        out.vertex(16, 0, 0).texture(right, top).next();
        Tessellator.getInstance().draw();
        Gl.end();
    }

    @Override public void item(Object item, float x, float y, float size, boolean hasCount) {
        GlStateManager.pushMatrix();
        GlStateManager.method_4348(x * scale, y * scale, 0);
        GlStateManager.method_4384(size * scale / 16, size * scale / 16, 1);
        if (item instanceof ItemStack) {
            ItemStack stack = (ItemStack) item;
            GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT); // Nothing of what is already there may hide a block
            GlStateManager.enableDepthTest();
            GlStateManager.method_4434();
            DiffuseLighting.enableForItems();
            minecraft.getItemRenderer().method_4026(stack, 0, 0);
            if (hasCount) minecraft.getItemRenderer().method_4025(minecraft.textRenderer, stack, 0, 0);
            DiffuseLighting.disable();
            GlStateManager.method_4351();
            GlStateManager.method_4406();
            GlStateManager.method_4456();
            GlStateManager.setShaderColor(1, 1, 1, 1);
        } else if (item instanceof Identifier) { // The skin of a player: the face, then what covers it
            picture((Identifier) item, 8 / 64f, 8 / 64f, 16 / 64f, 16 / 64f);
            picture((Identifier) item, 40 / 64f, 8 / 64f, 48 / 64f, 16 / 64f);
        } else if (item instanceof StatusEffect) {
            int icon = ((StatusEffect) item).method_5553(), left = icon % 8 * 18, top = 198 + icon / 8 * 18;
            picture(INVENTORY, left / 256f, top / 256f, (left + 18) / 256f, (top + 18) / 256f);
        }
        GlStateManager.popMatrix();
    }

    @Override public void player(float x, float y, float width, float height) { Doll.draw((x + width / 2) * scale, (y + height / 2) * scale, height * scale); }
}
