package rekaclient.fabric;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.gizmos.DrawableGizmoPrimitives;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.UvMapping;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import rekaclient.game.Body;
import rekaclient.game.Game;

/** The shape of something alive: the game gives what it would draw, and we look at the boxes that it uses. */
public final class Bodies {
    private static final Minecraft MINECRAFT = Minecraft.getInstance();
    private static final double DEEPEST = 6; // Blocks under the feet
    private static boolean isReading;

    private Bodies() {}

    static Game.Living living(int id) {
        if (MINECRAFT.level == null || !(MINECRAFT.level.getEntity(id) instanceof LivingEntity living) || living == MINECRAFT.player) return null;
        return new Game.Living(id, living instanceof Player, living.getBbWidth()) {
            @Override public boolean isDead() { return living.isDeadOrDying(); }
            @Override public boolean isGone() { return MINECRAFT.level == null || MINECRAFT.level.getEntity(id) != living; }
            @Override public Body body() { return read(living); }
        };
    }

    /** True while the game draws for us only. */
    static boolean isReading() { return isReading; }

    private static Body read(LivingEntity entity) {
        var dispatcher = MINECRAFT.getEntityRenderDispatcher();
        Body body = new Body();
        body.x = entity.getX();
        body.y = entity.getY();
        body.z = entity.getZ();
        body.height = entity.getBbHeight();
        var ground = entity.level().clip(new ClipContext(entity.position().add(0, 0.2, 0), entity.position().add(0, -DEEPEST, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity));
        if (ground.getType() == HitResult.Type.BLOCK) body.ground = (float) (entity.getY() - ground.getLocation().y);
        isReading = true;
        try {
            EntityRenderState state = dispatcher.extractEntity(entity, 1);
            if (state.isInvisible) return null;
            if (state instanceof LivingEntityRenderState living) { // It still stands
                living.deathTime = 0;
                living.hasRedOverlay = false;
            }
            body.light = state.lightCoords;
            dispatcher.getRenderer(state).submit(state, new PoseStack(), new Reader(body), MINECRAFT.gameRenderer.gameRenderState().levelRenderState.cameraRenderState);
        } catch (RuntimeException e) {
            System.err.println("[RekaClient] Cannot read the shape of " + entity + ": " + e);
        } finally {
            isReading = false;
        }
        return body;
    }

    /** Takes the models, and nothing else. */
    private record Reader(Body body) implements SubmitNodeCollector {
        @Override public OrderedSubmitNodeCollector order(int order) { return this; }

        @Override public <S> void submitModel(Model<? super S> model, S state, PoseStack place, RenderType type, int light, int overlay, int color, UvMapping uv, int outline) {
            var picture = type.state.textures.get("Sampler0");
            if (picture == null || type.isOutline()) return;
            model.setupAnim(state);
            read(model.root(), place, body.skin(picture.location(), color | 0xff000000), uv);
        }

        private static void read(ModelPart part, PoseStack place, Body.Skin skin, UvMapping uv) {
            if (!part.visible) return;
            place.pushPose();
            part.translateAndRotate(place);
            var pose = place.last().pose();
            Vector3f at = new Vector3f();
            if (!part.skipDraw) for (ModelPart.Cube cube : part.cubes) {
                for (var side : cube.polygons) for (var corner : side.vertices()) {
                    pose.transformPosition(corner.worldX(), corner.worldY(), corner.worldZ(), at);
                    skin.add(at.x, at.y, at.z, uv == null ? corner.u() : uv.getU(corner.u()), uv == null ? corner.v() : uv.getV(corner.v()));
                }
                skin.boxEnds();
            }
            for (ModelPart child : part.children.values()) read(child, place, skin, uv);
            place.popPose();
        }

        @Override public void submitShadow(PoseStack place, float radius, List<EntityRenderState.ShadowPiece> pieces) {}
        @Override public void submitNameTag(PoseStack place, Vec3 at, int offset, Component name, boolean isSeenThrough, int light, CameraRenderState camera) {}
        @Override public void submitText(PoseStack place, float x, float y, FormattedCharSequence text, boolean hasShadow, Font.DisplayMode mode, int light, int color, int background, int outline) {}
        @Override public void submitTextBackground(PoseStack place, float x0, float y0, float x1, float y1, int color, Font.DisplayMode mode, int light) {}
        @Override public void submitFlame(PoseStack place, EntityRenderState state, Quaternionf turn) {}
        @Override public void submitLeash(PoseStack place, EntityRenderState.LeashState leash) {}
        @Override public <S> void submitCrumblingOverlay(Model<? super S> model, S state, PoseStack place, RenderType type, int light, int overlay, int color, ModelFeatureRenderer.CrumblingOverlay crumbling) {}
        @Override public void submitMovingBlock(PoseStack place, MovingBlockRenderState block, int outline) {}
        @Override public void submitBlockModel(PoseStack place, RenderType type, List<BlockStateModelPart> parts, int[] colors, int light, int overlay, int outline) {}
        @Override public void submitBreakingBlockModel(PoseStack place, List<BlockStateModelPart> parts, int progress, boolean isTranslucent) {}
        @Override public void submitShapeOutline(PoseStack place, VoxelShape shape, RenderType type, int color, float width, boolean isAfterTerrain) {}
        @Override public void submitItem(PoseStack place, ItemDisplayContext context, int light, int overlay, int outline, int[] colors, ItemQuads quads, ItemStackRenderState.FoilType foil) {}
        @Override public void submitCustomGeometry(PoseStack place, RenderType type, SubmitNodeCollector.CustomGeometryRenderer shape) {}
        @Override public void submitQuadParticleGroup(QuadParticleRenderState particles) {}
        @Override public void submitGizmoPrimitives(DrawableGizmoPrimitives.Group group, CameraRenderState camera, boolean isOnTop) {}
    }
}
