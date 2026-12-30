package rekaclient.fabric;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.HitResult;
import org.joml.Matrix4f;
import rekaclient.Reka;
import rekaclient.mods.Scenery;

/** Changes the picture of the world, before the interface is drawn over it. */
public final class Filters {
    private static final class Filter {
        private final RenderPipeline pipeline;
        private final String[] pictures;
        private MappableRingBuffer numbers;

        /** Each filter has eight numbers of its own. */
        Filter(String name, String... pictures) {
            this.pictures = pictures;
            var layout = BindGroupLayout.builder();
            for (String picture : pictures) layout.withUniform(picture, UniformType.COMBINED_IMAGE_SAMPLER);
            pipeline = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET).withLocation(id("pipeline/" + name)).withVertexShader("core/screentriangle").withFragmentShader(id("post/" + name))
                .withPrimitiveTopology(PrimitiveTopology.TRIANGLES).withColorTargetState(ColorTargetState.DEFAULT).withBindGroupLayout(layout.withUniform("Numbers", UniformType.UNIFORM_BUFFER).build()).build();
        }

        void draw(RenderTarget to, GpuTextureView[] from, float... values) {
            if (numbers == null) numbers = new MappableRingBuffer(() -> pipeline.getLocation().toString(), 130, 32);
            try (var view = numbers.currentBuffer().map(false, true)) {
                var out = Std140Builder.intoBuffer(view.data());
                for (int i = 0; i < 8; i++) out.putFloat(i < values.length ? values[i] : 0);
            }
            try (var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> pipeline.getLocation().toString(), RenderPassLayouts.COLOR_ONLY, to.getColorTextureView())) {
                pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline, pass.activeSubpass()));
                RenderSystem.bindDefaultUniforms(pass);
                for (int i = 0; i < pictures.length; i++) pass.setUniform(pictures[i], from[i], RenderSystem.getSamplerCache().getClampToEdge(pictures[i].equals("Depth") ? FilterMode.NEAREST : FilterMode.LINEAR));
                pass.setUniform("Numbers", numbers.currentBuffer());
                pass.draw(3, 1, 0, 0);
            }
            numbers.rotate();
        }
    }

    private static final Filter COLORS = new Filter("colors", "World"), TRAILS = new Filter("trails", "World", "Last"), DEPTH = new Filter("depth", "World", "Depth");
    private static TextureTarget copy, last;
    private static boolean hasLast;
    private static double lastTime;
    private static float focus = 8;

    private Filters() {}

    private static Identifier id(String path) { return Identifier.fromNamespaceAndPath("rekaclient", path); }

    /** Our shaders are in the mod: the game does not know them. Null when it is not one of ours. */
    public static String shader(Identifier id) {
        if (!id.getNamespace().equals("rekaclient")) return null;
        try (var in = Filters.class.getResourceAsStream("/assets/rekaclient/shaders/" + id.getPath() + ".fsh")) {
            return in == null ? null : new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return null;
        }
    }

    private static TextureTarget likeWorld(TextureTarget target, String name, RenderTarget world) {
        if (target != null && target.width == world.width && target.height == world.height) return target;
        if (target != null) target.destroyBuffers();
        return new TextureTarget(name, world.width, world.height, world.getColorTexture().getFormat(), null);
    }

    private static GpuTextureView copyOf(RenderTarget world) {
        copy = likeWorld(copy, "rekaclient copy", world);
        copy.copyColorFrom(world);
        return copy.getColorTextureView();
    }

    /** Before the hand is drawn: it always stays sharp. */
    public static void afterWorld(RenderTarget world, Matrix4f projection) {
        var mod = Reka.mods.depth;
        if (!mod.isOn()) return;
        var minecraft = Minecraft.getInstance();
        float wanted = mod.focus.value;
        var entity = minecraft.getCameraEntity();
        if (mod.isAutomatic.isOn && entity != null) {
            var hit = minecraft.hitResult != null && minecraft.hitResult.getType() == HitResult.Type.ENTITY ? minecraft.hitResult : entity.pick(128, 1, false);
            wanted = (float) Math.max(1, hit.getLocation().distanceTo(minecraft.gameRenderer.mainCamera().position()));
        }
        focus += (wanted - focus) * (float) (1 - Math.exp(-step() * 8));
        DEPTH.draw(world, new GpuTextureView[]{copyOf(world), world.getDepthTextureView()}, projection.m22(), projection.m32(), focus, mod.strength.value, mod.range.value);
    }

    private static double step() { return Math.max(0, Math.min(0.1, Reka.time() - lastTime)); }

    /** When the world and the hand are drawn. */
    public static void afterHand(RenderTarget world) {
        float share = Reka.mods.blur.share((float) step());
        lastTime = Reka.time();
        if (share > 0) {
            boolean isKnown = hasLast && last != null && last.width == world.width && last.height == world.height;
            last = likeWorld(last, "rekaclient last picture", world);
            if (isKnown) TRAILS.draw(world, new GpuTextureView[]{copyOf(world), last.getColorTextureView()}, share);
            last.copyColorFrom(world);
        }
        hasLast = share > 0;
        float[] colors = Scenery.colorEffect();
        if (colors != null) COLORS.draw(world, new GpuTextureView[]{copyOf(world)}, colors);
    }

    /** The next world has nothing to do with the last one. */
    static void forget() { hasLast = false; }
}
