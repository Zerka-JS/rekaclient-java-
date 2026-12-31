package rekaclient.fabric;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.joml.Matrix4f;
import rekaclient.Reka;

/** The light around the knives. They are drawn once more, alone, and Filters makes a halo with that. */
public final class Glow {
    private static final SubmitNodeStorage SHAPES = new SubmitNodeStorage();
    private static boolean isOpen, isEmpty = true;

    private Glow() {}

    /** What the interface draws has no halo: its pictures of the player come after the world. */
    public static void begin() { isOpen = true; }

    static void add(PoseStack place, RenderType type, SubmitNodeCollector.CustomGeometryRenderer shape) {
        if (!isOpen) return;
        SHAPES.submitCustomGeometry(place, type, shape);
        isEmpty = false;
    }

    /** With the lens and the depth of what was drawn with them. */
    public static void draw(FeatureRenderDispatcher dispatcher, RenderTarget world, GpuTextureView depth, Matrix4f view, boolean isLast) {
        if (isLast) isOpen = false;
        if (isEmpty) return;
        isEmpty = true;
        var place = RenderSystem.getModelViewStack();
        place.pushMatrix().mul(view);
        RenderTarget mask = Filters.mask(world);
        try (var frame = dispatcher.prepareFrame(SHAPES);
             var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "rekaclient shapes", RenderPassLayouts.COLOR_DEPTH, mask.getColorTextureView(), depth)) {
            RenderSystem.bindDefaultUniforms(pass);
            FeatureRenderDispatcher.renderAllFeatures(pass, frame);
        }
        place.popMatrix();
        Filters.glow(world, Reka.mods.mood.glow(), Reka.mods.mood.solid());
    }
}
