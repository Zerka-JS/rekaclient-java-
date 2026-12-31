package rekaclient.fabric;

import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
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
import rekaclient.Reka;
import rekaclient.cosmetics.Image;
import rekaclient.cosmetics.Painter;
import rekaclient.cosmetics.Texture;

/** Draws the cosmetics with the entities of the game, where one unit is a sixteenth of a block. */
final class Brush implements Painter {
    private static final int FULL_LIGHT = 0xf000f0;

    // The entities of the game have shadows that depend on the order of the corners. Ours only depend on the side that a face looks at.
    private static final Function<Identifier, RenderType> SHADED = type("shaded", EntityRenderPipelineVariant.Lighting.DEFAULT, false, false);
    private static final Function<Identifier, RenderType> FLAT = type("flat", EntityRenderPipelineVariant.Lighting.NONE, false, false);
    private static final Function<Identifier, RenderType> ENCHANTED = type("enchanted", EntityRenderPipelineVariant.Lighting.NONE, true, false);
    // The darkness of the world does not reach these ones
    private static final Function<Identifier, RenderType> BRIGHT = type("bright", EntityRenderPipelineVariant.Lighting.NONE, false, true);
    private static final Function<Identifier, RenderType> BRIGHT_ENCHANTED = type("bright_enchanted", EntityRenderPipelineVariant.Lighting.NONE, true, true);
    /** Only its color, for the light around the knives, which are there already. */
    private static final Function<Identifier, RenderType> PLAIN = type("plain", new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false, 1, 4), EntityRenderPipelineVariant.Lighting.NONE, false, true);
    /** Colors that let see what is behind them. The solid ones hide what comes after them. */
    private static final Function<Identifier, RenderType> LIGHT = light("light", false), SOLID_LIGHT = light("solid_light", true);
    private static final Texture WHITE = new Texture(white(), false);

    private static Image white() {
        Image white = new Image(1, 1);
        white.pixels[0] = -1;
        return white;
    }

    private static Function<Identifier, RenderType> type(String name, EntityRenderPipelineVariant.Lighting lighting, boolean hasGlint, boolean isBright) {
        return type(name, DepthStencilState.DEFAULT, lighting, hasGlint, isBright);
    }

    private static Function<Identifier, RenderType> light(String name, boolean isSolid) {
        return type(name, new ColorTargetState(BlendFunction.TRANSLUCENT), new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, isSolid), EntityRenderPipelineVariant.Lighting.NONE, false, true);
    }

    private static Function<Identifier, RenderType> type(String name, DepthStencilState depth, EntityRenderPipelineVariant.Lighting lighting, boolean hasGlint, boolean isBright) {
        return type(name, ColorTargetState.DEFAULT, depth, lighting, hasGlint, isBright);
    }

    private static Function<Identifier, RenderType> type(String name, ColorTargetState colors, DepthStencilState depth, EntityRenderPipelineVariant.Lighting lighting, boolean hasGlint, boolean isBright) {
        boolean isOpaque = colors == ColorTargetState.DEFAULT;
        var variant = new EntityRenderPipelineVariant("rekaclient_" + name, colors, depth, lighting, false, true, isOpaque, false, hasGlint, isBright, false, false, false);
        return Util.memoize(texture -> {
            var setup = RenderSetup.nonOitBuilder(RenderPipelines.entity(new RenderPipelines.EntityParameters(variant, null))).withTexture("Sampler0", texture).useOverlay();
            if (!isBright) setup.useLightmap();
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
        boolean shines = isKnife && !isSkin && Reka.mods.mood.glow() > 0, isBright = glows || shines, hasGlint = isEnchanted && canGlint;
        int shown = isBright ? FULL_LIGHT : light;
        var type = isBright ? hasGlint ? BRIGHT_ENCHANTED : BRIGHT : hasGlint ? ENCHANTED : isKnife && !isSkin ? FLAT : SHADED;
        place.pushPose();
        place.scale(1 / 16f, 1 / 16f, 1 / 16f);
        out.submitCustomGeometry(place, type.apply(picture), (pose, corners) -> emit(shape, pose, corners, -1, shown));
        if (shines) {
            int color = Reka.mods.mood.glowColor();
            Glow.add(place, PLAIN.apply(Pictures.ALL.get(WHITE).id()), (pose, corners) -> emit(shape, pose, corners, color, FULL_LIGHT));
        }
        place.popPose();
    }

    @Override public void paint(Object picture, boolean isSolid, Paint shape) {
        var type = picture != null ? FLAT.apply((Identifier) picture) : (isSolid ? SOLID_LIGHT : LIGHT).apply(Pictures.ALL.get(WHITE).id());
        int shown = picture != null ? light : FULL_LIGHT;
        place.pushPose();
        place.scale(1 / 16f, 1 / 16f, 1 / 16f);
        out.submitCustomGeometry(place, type, (pose, corners) -> {
            Vector3f at = new Vector3f();
            shape.emit((x, y, z, u, v, color) -> {
                pose.pose().transformPosition(x, y, z, at);
                corners.addVertex(at.x, at.y, at.z, color, u, v, OverlayTexture.NO_OVERLAY, shown, 0, 1, 0);
            });
        });
        place.popPose();
    }

    private static void emit(Shape shape, PoseStack.Pose pose, VertexConsumer corners, int color, int light) {
        Vector3f at = new Vector3f(), side = new Vector3f();
        shape.emit((x, y, z, u, v, nx, ny, nz) -> {
            pose.pose().transformPosition(x, y, z, at);
            pose.transformNormal(nx, ny, nz, side);
            corners.addVertex(at.x, at.y, at.z, color, u, v, OverlayTexture.NO_OVERLAY, light, side.x, side.y, side.z);
        });
    }
}
