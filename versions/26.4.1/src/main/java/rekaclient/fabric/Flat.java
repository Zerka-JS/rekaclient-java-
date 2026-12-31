package rekaclient.fabric;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2f;
import rekaclient.cosmetics.Texture;
import rekaclient.draw.Canvas;

/** Draws our flat shapes with the interface of the game. */
final class Flat implements Canvas.Surface {
    /** The shapes wait until the game draws its interface: they have their own copy of the corners. */
    private record Shapes(float[] corners, int[] colors, Matrix3x2f place, TextureSetup textureSetup, ScreenRectangle scissorArea, ScreenRectangle bounds) implements GuiElementRenderState {
        @Override public void buildVertices(VertexConsumer out) {
            for (int i = 0; i < colors.length; i++)
                out.addVertexWith2DPose(place, corners[i * 4], corners[i * 4 + 1]).setUv(corners[i * 4 + 2], corners[i * 4 + 3]).setColor(colors[i]);
        }

        @Override public GuiPipeline pipeline() { return GuiPipeline.TEXTURED; }
    }

    private final GuiGraphicsExtractor graphics;
    private final float scale; // From the real pixels to the ones of the interface

    Flat(GuiGraphicsExtractor graphics) {
        this.graphics = graphics;
        scale = 1f / Minecraft.getInstance().getWindow().getGuiScale();
    }

    @Override public void draw(Texture texture, float[] corners, int[] colors, int count) {
        if (count == 0) return;
        float[] places = java.util.Arrays.copyOf(corners, count * 4);
        float left = Float.MAX_VALUE, top = Float.MAX_VALUE, right = -Float.MAX_VALUE, bottom = -Float.MAX_VALUE;
        for (int i = 0; i < places.length; i += 4) {
            left = Math.min(left, places[i]);
            right = Math.max(right, places[i]);
            top = Math.min(top, places[i + 1]);
            bottom = Math.max(bottom, places[i + 1]);
        }
        int x = (int) Math.floor(left * scale), y = (int) Math.floor(top * scale);
        ScreenRectangle bounds = new ScreenRectangle(x, y, (int) Math.ceil(right * scale) - x + 1, (int) Math.ceil(bottom * scale) - y + 1);
        var picture = Pictures.ALL.get(texture).resources();
        ScreenRectangle area = graphics.scissorStack.peek(), seen = bounds.transformMaxBounds(graphics.pose());
        if (area != null) seen = seen.intersection(area);
        if (seen == null) return;
        Matrix3x2f place = new Matrix3x2f(graphics.pose()).scale(scale);
        graphics.guiRenderState.addGuiElement(new Shapes(places, java.util.Arrays.copyOf(colors, count), place, TextureSetup.singleTexture(picture.textureView(), picture.sampler()), area, seen));
    }

    @Override public void blur(float pixels) {
        if (Filters.softens()) return;
        graphics.nextStratum();
        graphics.blurBeforeThisStratum();
        Filters.soften(pixels);
    }

    @Override public void item(Object item, float x, float y, float size, boolean hasCount) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(x * scale, y * scale);
        graphics.pose().scale(size * scale / 16);
        if (item instanceof ItemStack stack) {
            graphics.item(stack, 0, 0);
            if (hasCount) graphics.itemDecorations(Minecraft.getInstance().font, stack, 0, 0);
        } else if (item instanceof PlayerSkin skin) {
            PlayerFaceExtractor.extractRenderState(graphics, skin, 0, 0, 16);
        } else if (item instanceof Identifier sprite) {
            graphics.blitSprite(GuiPipeline.TEXTURED, sprite, 0, 0, 16, 16);
        }
        graphics.pose().popMatrix();
    }

    @Override public void player(float x, float y, float width, float height) { Doll.draw(graphics, x * scale, y * scale, width * scale, height * scale); }
}
