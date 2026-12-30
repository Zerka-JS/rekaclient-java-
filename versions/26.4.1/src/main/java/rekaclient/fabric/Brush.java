package rekaclient.fabric;

import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.function.Function;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.pipeline.variant.EntityRenderPipelineVariant;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.TextureTransform;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.joml.Vector3f;
import rekaclient.cosmetics.Painter;
import rekaclient.cosmetics.Texture;

/** Draws the cosmetics with the entities of the game, where one unit is a sixteenth of a block. */
final class Brush implements Painter {
    private static final int FULL_LIGHT = 0xf000f0;

    // The entities of the game have shadows that depend on the order of the corners. Ours only depend on the side that a face looks at.
    private static final Function<Identifier, RenderType> SHADED = type("shaded", EntityRenderPipelineVariant.Lighting.DEFAULT, false);
    private static final Function<Identifier, RenderType> FLAT = type("flat", EntityRenderPipelineVariant.Lighting.NONE, false);
    private static final Function<Identifier, RenderType> ENCHANTED = type("enchanted", EntityRenderPipelineVariant.Lighting.NONE, true);

    private static Function<Identifier, RenderType> type(String name, EntityRenderPipelineVariant.Lighting lighting, boolean hasGlint) {
        var variant = new EntityRenderPipelineVariant("rekaclient_" + name, ColorTargetState.DEFAULT, DepthStencilState.DEFAULT, lighting, false, true, true, false, hasGlint, false, false, false, false);
        return Util.memoize(texture -> {
            var setup = RenderSetup.nonOitBuilder(RenderPipelines.entity(new RenderPipelines.EntityParameters(variant, null))).withTexture("Sampler0", texture).useLightmap().useOverlay();
            if (hasGlint) setup.withTexture("GlintSampler", ItemFeatureRenderer.ENCHANTED_GLINT_ITEM).setTextureTransform(TextureTransform.ENTITY_GLINT_TEXTURING);
            return RenderType.create("rekaclient_" + name, setup.createRenderSetup());
        });
    }

    private final PoseStack place;
    private final SubmitNodeCollector out;
    private final int light;
    private final Identifier skin;
    private final boolean isKnife, isEnchanted;

    private Brush(PoseStack place, SubmitNodeCollector out, int light, Identifier skin, boolean isKnife, boolean isEnchanted) {
        this.place = place;
        this.out = out;
        this.light = light;
        this.skin = skin;
        this.isKnife = isKnife;
        this.isEnchanted = isEnchanted;
    }

    /** What is worn has the shadows of the game. */
    static Brush worn(PoseStack place, SubmitNodeCollector out, int light) { return new Brush(place, out, light, null, false, false); }

    /** The shadows of the knives are painted on them. The skin is the one of the arms, in front of the camera. */
    static Brush knife(PoseStack place, SubmitNodeCollector out, int light, Identifier skin, boolean isEnchanted) { return new Brush(place, out, light, skin, true, isEnchanted); }

    @Override public void draw(Texture texture, boolean glows, boolean canGlint, Shape shape) {
        boolean isSkin = texture == Texture.SKIN;
        Identifier picture = isSkin ? skin : Pictures.ALL.get(texture).id();
        int shown = glows ? FULL_LIGHT : light;
        var type = isEnchanted && canGlint ? ENCHANTED : glows || isKnife && !isSkin ? FLAT : SHADED;
        place.pushPose();
        place.scale(1 / 16f, 1 / 16f, 1 / 16f);
        out.submitCustomGeometry(place, type.apply(picture), (pose, corners) -> emit(shape, pose, corners, shown));
        place.popPose();
    }

    private static void emit(Shape shape, PoseStack.Pose pose, VertexConsumer corners, int light) {
        Vector3f at = new Vector3f(), side = new Vector3f();
        shape.emit((x, y, z, u, v, nx, ny, nz) -> {
            pose.pose().transformPosition(x, y, z, at);
            pose.transformNormal(nx, ny, nz, side);
            corners.addVertex(at.x, at.y, at.z, -1, u, v, OverlayTexture.NO_OVERLAY, light, side.x, side.y, side.z);
        });
    }
}
