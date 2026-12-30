package rekaclient.legacy;

import net.minecraft.class_1009;
import net.minecraft.client.GlStateManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.DiffuseLighting;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import org.lwjgl.opengl.GL11;

/** The player on the screen, seen from the front. */
final class Doll {
    private static boolean isDrawing;

    private Doll() {}

    /** Its name is not shown. */
    static boolean isDrawing() { return isDrawing; }

    /** Around its middle. */
    static void draw(float x, float y, float height) {
        ClientPlayerEntity player = MinecraftClient.getInstance().player;
        if (player == null) return;
        float size = height / 2.3f, body = player.bodyYaw, bodyBefore = player.prevBodyYaw, yaw = player.yaw, yawBefore = player.prevYaw, pitch = player.pitch, pitchBefore = player.prevPitch;
        float head = player.headYaw, headBefore = player.prevHeadYaw;
        EntityRenderDispatcher dispatcher = MinecraftClient.getInstance().getEntityRenderDispatcher();
        float cameraYaw = dispatcher.cameraYaw;
        GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT);
        GlStateManager.enableDepthTest();
        GlStateManager.method_4359();
        GlStateManager.pushMatrix();
        GlStateManager.method_4348(x, y + player.field_6019 / 2 * size, 200);
        GlStateManager.method_4384(-size, size, size);
        GlStateManager.method_4445(180, 0, 0, 1);
        GlStateManager.method_4445(135, 0, 1, 0);
        DiffuseLighting.enable();
        GlStateManager.method_4445(-135, 0, 1, 0);
        float turn = 20 - body; // A little from the side, and the head keeps its angle
        player.bodyYaw = player.prevBodyYaw = 20;
        player.yaw = yaw + turn;
        player.prevYaw = yawBefore + turn;
        player.headYaw = head + turn;
        player.prevHeadYaw = headBefore + turn;
        dispatcher.method_3945(180);
        dispatcher.setRenderShadows(false);
        isDrawing = true;
        try {
            dispatcher.method_0_3882(player, 0, 0, 0, 0, 1);
        } finally {
            isDrawing = false;
            dispatcher.setRenderShadows(true);
            dispatcher.method_3945(cameraYaw);
            player.bodyYaw = body;
            player.prevBodyYaw = bodyBefore;
            player.yaw = yaw;
            player.prevYaw = yawBefore;
            player.pitch = pitch;
            player.prevPitch = pitchBefore;
            player.headYaw = head;
            player.prevHeadYaw = headBefore;
        }
        GlStateManager.popMatrix();
        DiffuseLighting.disable();
        GlStateManager.method_4351();
        GlStateManager.activeTexture(class_1009.field_4933);
        GlStateManager.method_4407();
        GlStateManager.activeTexture(class_1009.field_4977);
        GlStateManager.setShaderColor(1, 1, 1, 1);
    }
}
