package rekaclient.fabric;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The player on the screen, seen from the front. */
final class Doll {
    private Doll() {}

    static void draw(GuiGraphicsExtractor graphics, float x, float y, float width, float height) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;
        float ticks = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true);
        EntityRenderState state = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player).createRenderState(player, ticks);
        state.shadowPieces.clear();
        state.outlineColor = 0;
        state.nameTag = null;
        state.scoreText = null;
        if (state instanceof LivingEntityRenderState living) {
            living.bodyRot = 180 + 20; // A little from the side
            living.boundingBoxHeight /= living.scale;
            living.scale = 1;
        }
        float size = height / 2.3f;
        graphics.entity(state, size, new Vector3f(0, state.boundingBoxHeight / 2, 0), new Quaternionf().rotateZ((float) Math.PI), new Quaternionf(),
            (int) Math.floor(x), (int) Math.floor(y), (int) Math.ceil(x + width), (int) Math.ceil(y + height));
    }
}
