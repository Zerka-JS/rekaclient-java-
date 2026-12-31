package rekaclient.legacy;

import java.nio.FloatBuffer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.Box;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.Quad;
import net.minecraft.client.model.Vertex;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.vector.Matrix4f;
import org.lwjgl.util.vector.Vector4f;
import rekaclient.Reka;
import rekaclient.game.Body;
import rekaclient.game.Game;
import rekaclient.mixin.BoxAccess;

/** The shape of something alive: the game draws it once more, on nothing, and we look at the boxes that it uses. */
public final class Bodies {
    private static final MinecraftClient MINECRAFT = MinecraftClient.getInstance();
    private static final FloatBuffer NUMBERS = BufferUtils.createFloatBuffer(16);
    private static final double DEEPEST = 6; // Blocks under the feet
    private static Body reading;

    private Bodies() {}

    static Game.Living living(int id) {
        Entity entity = MINECRAFT.world == null ? null : MINECRAFT.world.getEntityById(id);
        if (!(entity instanceof LivingEntity) || entity == MINECRAFT.player) return null;
        LivingEntity living = (LivingEntity) entity;
        return new Game.Living(id, entity instanceof PlayerEntity, entity.width) {
            @Override public boolean isDead() { return living.deathTime > 0 || living.getHealth() <= 0; }
            @Override public boolean isGone() { return MINECRAFT.world == null || MINECRAFT.world.getEntityById(id) != living; }
            @Override public Body body() { return read(living); }
        };
    }

    /** True while the game draws for us only: nothing must be seen. */
    public static boolean isReading() { return reading != null; }

    private static Body read(LivingEntity entity) {
        EntityRenderer<Entity> renderer = MINECRAFT.getEntityRenderDispatcher().getRenderer(entity);
        if (renderer == null || entity.isInvisible()) return null;
        Body body = new Body();
        body.x = entity.x;
        body.y = entity.y;
        body.z = entity.z;
        body.height = entity.field_6019;
        body.light = entity.isOnFire() ? 0xf000f0 : entity.method_5635(1);
        Vec3d feet = new Vec3d(entity.x, entity.y + 0.2, entity.z);
        HitResult ground = entity.world.method_8418(feet, new Vec3d(entity.x, entity.y - DEEPEST, entity.z), false);
        if (ground != null && ground.type == HitResult.Type.field_1332) body.ground = (float) (entity.y - ground.pos.y);

        int mode = GL11.glGetInteger(GL11.GL_MATRIX_MODE), death = entity.deathTime, hurt = entity.hurtTime;
        entity.deathTime = entity.hurtTime = 0; // It still stands
        GL11.glMatrixMode(GL11.GL_PROJECTION);
        GL11.glPushMatrix();
        GL11.glScalef(0, 0, 0);
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();
        reading = body;
        try {
            renderer.render(entity, 0, 0, 0, entity.yaw, 1);
        } catch (RuntimeException e) {
            System.err.println("[RekaClient] Cannot read the shape of " + entity + ": " + e);
        } finally {
            reading = null;
            entity.deathTime = death;
            entity.hurtTime = hurt;
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            GL11.glPopMatrix();
            GL11.glMatrixMode(GL11.GL_PROJECTION);
            GL11.glPopMatrix();
            GL11.glMatrixMode(mode);
        }
        return body;
    }

    /** The game is about to draw this part, where the matrix is now. */
    public static void add(ModelPart part, float scale) {
        if (GL11.glGetInteger(GL11.GL_DEPTH_FUNC) == GL11.GL_EQUAL || GL11.glGetInteger(GL11.GL_MATRIX_MODE) != GL11.GL_MODELVIEW) return; // The light of the enchantments
        NUMBERS.clear();
        GL11.glGetFloat(GL11.GL_CURRENT_COLOR, NUMBERS);
        int color = 0xff000000 | Math.round(NUMBERS.get(0) * 255) << 16 | Math.round(NUMBERS.get(1) * 255) << 8 | Math.round(NUMBERS.get(2) * 255);
        NUMBERS.clear();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, NUMBERS);
        Matrix4f place = new Matrix4f();
        place.load(NUMBERS);
        Body.Skin skin = reading.skin(GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D), color);
        for (Box box : part.cuboids) {
            for (Quad quad : ((BoxAccess) box).reka$sides()) {
                for (Vertex corner : quad.vertices) {
                    Vector4f at = Matrix4f.transform(place, new Vector4f((float) corner.pos.x * scale, (float) corner.pos.y * scale, (float) corner.pos.z * scale, 1), null);
                    skin.add(at.x, at.y, at.z, corner.u, corner.v);
                }
            }
            skin.boxEnds();
        }
    }
}
