package rekaclient.fabric;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.BlendFactor;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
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
import org.joml.Vector4f;
import rekaclient.Reka;
import rekaclient.mods.Scenery;

/** Changes the picture of the world, before the interface is drawn over it. */
public final class Filters {
    private static final class Filter {
        private final RenderPipeline pipeline;
        private final String[] pictures;
        private MappableRingBuffer numbers;

        /** Each filter has eight numbers of its own. */
        Filter(String name, String... pictures) { this(ColorTargetState.DEFAULT, name, name, pictures); }

        Filter(ColorTargetState target, String name, String shader, String... pictures) {
            this.pictures = pictures;
            var layout = BindGroupLayout.builder();
            for (String picture : pictures) layout.withUniform(picture, UniformType.COMBINED_IMAGE_SAMPLER);
            pipeline = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET).withLocation(id("pipeline/" + name)).withVertexShader("core/screentriangle").withFragmentShader(id("post/" + shader))
                .withPrimitiveTopology(PrimitiveTopology.TRIANGLES).withColorTargetState(target).withBindGroupLayout(layout.withUniform("Numbers", UniformType.UNIFORM_BUFFER).build()).build();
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

    private static final Filter COLORS = new Filter("colors", "World"), TRAILS = new Filter("trails", "World", "Last"), DEPTH = new Filter("depth", "World", "Depth"),
        ACROSS = new Filter("soft", "World"), DOWN = new Filter("soft", "World"), SMALLER = new Filter("soft", "World"), MIX = new Filter("mix", "World", "Soft");
    private static final ColorTargetState ADDED = new ColorTargetState(new BlendFunction(BlendFactor.ONE, BlendFactor.ONE_MINUS_SRC_COLOR, BlendFactor.ZERO, BlendFactor.ONE));
    // The numbers of a filter change once for each time that it is used
    private static final Filter THIN = new Filter(ADDED, "glow_thin", "glow", "World", "Soft"), WIDE = new Filter(ADDED, "glow_wide", "glow", "World", "Soft");
    private static TextureTarget copy, last, soft, softer, mask, wide;
    private static float softness; // For this picture only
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

    private static TextureTarget likeWorld(TextureTarget target, String name, RenderTarget world) { return likeWorld(target, name, world, 1); }

    private static TextureTarget likeWorld(TextureTarget target, String name, RenderTarget world, int smaller) {
        int width = Math.max(1, world.width / smaller), height = Math.max(1, world.height / smaller);
        if (target != null && target.width == width && target.height == height) return target;
        if (target != null) target.destroyBuffers();
        return new TextureTarget(name, width, height, world.getColorTexture().getFormat(), null);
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

    // ---------- Around the knives

    /** Where they are drawn alone. */
    static RenderTarget mask(RenderTarget world) {
        mask = likeWorld(mask, "rekaclient shapes", world);
        RenderSystem.getDevice().createCommandEncoder().clearColorTexture(mask.getColorTexture(), new Vector4f(0, 0, 0, 1));
        return mask;
    }

    /** A halo around what is in the mask: a thin one, and a wide one. */
    static void glow(RenderTarget world, float strength, float solid) {
        soft = likeWorld(soft, "rekaclient soft picture", world, 4);
        softer = likeWorld(softer, "rekaclient softer picture", world, 4);
        wide = likeWorld(wide, "rekaclient wide picture", world, 4);
        GpuTextureView shapes = mask.getColorTextureView();
        float thinStep = soft.height * Scenery.THIN_GLOW, wideStep = soft.height * Scenery.WIDE_GLOW;
        SMALLER.draw(soft, new GpuTextureView[]{shapes});
        ACROSS.draw(softer, new GpuTextureView[]{soft.getColorTextureView()}, thinStep, 0);
        DOWN.draw(soft, new GpuTextureView[]{softer.getColorTextureView()}, 0, thinStep);
        ACROSS.draw(softer, new GpuTextureView[]{soft.getColorTextureView()}, wideStep, 0);
        DOWN.draw(wide, new GpuTextureView[]{softer.getColorTextureView()}, 0, wideStep);
        WIDE.draw(world, new GpuTextureView[]{shapes, wide.getColorTextureView()}, strength * 1.8f, 0.6f, solid);
        THIN.draw(world, new GpuTextureView[]{shapes, soft.getColorTextureView()}, strength, 0.75f, 0);
    }

    // ---------- Under the menu

    static void beginPicture() { softness = 0; }
    /** The game does it later, once it has drawn what comes before. */
    static void soften(float pixels) { softness = pixels; }
    public static boolean softens() { return softness > 0; }

    /** Makes the whole screen less sharp, on a smaller picture. */
    public static void soften(RenderTarget world) {
        soft = likeWorld(soft, "rekaclient soft picture", world, 4);
        softer = likeWorld(softer, "rekaclient softer picture", world, 4);
        GpuTextureView sharp = copyOf(world);
        SMALLER.draw(soft, new GpuTextureView[]{sharp});
        ACROSS.draw(softer, new GpuTextureView[]{soft.getColorTextureView()}, softness / 4, 0);
        DOWN.draw(soft, new GpuTextureView[]{softer.getColorTextureView()}, 0, softness / 4);
        MIX.draw(world, new GpuTextureView[]{sharp, soft.getColorTextureView()}, Math.min(1, softness / 5)); // The small picture is already less sharp: it comes little by little
    }

    /** The next world has nothing to do with the last one. */
    static void forget() { hasLast = false; }
}
