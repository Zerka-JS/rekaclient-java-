package rekaclient.legacy;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import org.apache.logging.log4j.LogManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GLContext;
import org.lwjgl.util.vector.Matrix4f;
import rekaclient.Reka;

import rekaclient.mods.Scenery;

/** Changes the picture of the world, before the interface is drawn over it. */
public final class Filters {
    /** A picture as large as the window. */
    private static final class Picture {
        private int id, width, height;
        private final boolean isDepth;

        Picture(boolean isDepth) { this.isDepth = isDepth; }

        /** As large as the window. */
        void copy() { copy(minecraft().field_0_2581, minecraft().field_0_2582); }

        boolean isRight() { return id != 0 && width == minecraft().field_0_2581 && height == minecraft().field_0_2582; }

        /** What is on the screen now, from its lower left corner. */
        void copy(int wide, int high) {
            int before = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
            if (id == 0) id = GL11.glGenTextures();
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, id);
            if (width != wide || height != high) {
                width = wide;
                height = high;
                GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, isDepth ? org.lwjgl.opengl.GL14.GL_DEPTH_COMPONENT24 : GL11.GL_RGB8, width, height, 0, isDepth ? GL11.GL_DEPTH_COMPONENT : GL11.GL_RGB,
                    isDepth ? GL11.GL_FLOAT : GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
                int filter = isDepth ? GL11.GL_NEAREST : GL11.GL_LINEAR;
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, filter);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, filter);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            }
            GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, width, height);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, before);
        }
    }

    private static final class Filter {
        private final String name, second;
        private final String[] numbers;
        private int program; // -1 when the graphics card does not want it

        Filter(String name, String second, String... numbers) {
            this.name = name;
            this.second = second;
            this.numbers = numbers;
        }

        private static int compile(int kind, String name) throws IOException {
            int shader = GL20.glCreateShader(kind);
            GL20.glShaderSource(shader, read(name));
            GL20.glCompileShader(shader);
            if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) throw new IOException(name + ": " + GL20.glGetShaderInfoLog(shader, 1000));
            return shader;
        }

        private int prepare() {
            if (program != 0) return program;
            program = -1;
            if (!GLContext.getCapabilities().OpenGL20) return program;
            try {
                int made = GL20.glCreateProgram();
                GL20.glAttachShader(made, compile(GL20.GL_VERTEX_SHADER, "screen.vsh"));
                GL20.glAttachShader(made, compile(GL20.GL_FRAGMENT_SHADER, name + ".fsh"));
                GL20.glLinkProgram(made);
                if (GL20.glGetProgrami(made, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) throw new IOException(name + ": " + GL20.glGetProgramInfoLog(made, 1000));
                program = made;
            } catch (IOException e) {
                LogManager.getLogger("rekaclient").error("A filter does not work", e);
            }
            return program;
        }

        void draw(Picture other, float... values) {
            if (prepare() < 0) return;
            WORLD.copy();
            paint(WORLD, other, values);
        }

        /** From one picture to the screen, or to the part of it that glViewport() chose. */
        void paint(Picture world, Picture other, float... values) { paint(false, world, other, values); }

        /** The light can also be added to what is there. */
        void paint(boolean isAdded, Picture world, Picture other, float... values) {
            Gl.begin();
            if (isAdded) {
                GL11.glEnable(GL11.GL_BLEND);
                GL11.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_COLOR);
            } else GL11.glDisable(GL11.GL_BLEND);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDepthMask(false);
            GL20.glUseProgram(program);
            GL20.glUniform1i(GL20.glGetUniformLocation(program, "World"), 0);
            GL20.glUniform2f(GL20.glGetUniformLocation(program, "Size"), world.width, world.height);
            for (int i = 0; i < numbers.length; i++) GL20.glUniform1f(GL20.glGetUniformLocation(program, numbers[i]), values[i]);
            if (other != null) {
                GL20.glUniform1i(GL20.glGetUniformLocation(program, second), 1);
                GL13.glActiveTexture(GL13.GL_TEXTURE1);
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, other.id);
                GL13.glActiveTexture(GL13.GL_TEXTURE0);
            }
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, world.id);
            GL11.glBegin(GL11.GL_QUADS);
            GL11.glVertex2f(-1, -1);
            GL11.glVertex2f(1, -1);
            GL11.glVertex2f(1, 1);
            GL11.glVertex2f(-1, 1);
            GL11.glEnd();
            GL20.glUseProgram(0);
            Gl.end();
        }
    }

    private static final Picture WORLD = new Picture(false), LAST = new Picture(false), SOFT = new Picture(false), WIDE = new Picture(false), MASK = new Picture(false), FAR = new Picture(true);
    private static final Filter COLORS = new Filter("colors", "", "Saturation", "Contrast", "Steps"), TRAILS = new Filter("trails", "Last", "Share"),
        SOFTER = new Filter("soft", "", "StepX", "StepY"), MIX = new Filter("mix", "Soft", "Share"), GLOW = new Filter("glow", "Soft", "Strength", "Inside", "Solid"), DEPTH = new Filter("depth", "Depth", "ScaleZ", "MoveZ", "Focus", "Strength", "Range");
    private static boolean hasLast;
    private static double lastTime;
    private static float focus = 8;

    private Filters() {}

    private static MinecraftClient minecraft() { return MinecraftClient.getInstance(); }

    private static String read(String name) throws IOException {
        try (InputStream in = Filters.class.getResourceAsStream("/assets/rekaclient/shaders/" + name)) {
            if (in == null) throw new IOException("Missing: " + name);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] block = new byte[4096];
            for (int count = in.read(block); count > 0; count = in.read(block)) out.write(block, 0, count);
            return out.toString("UTF-8");
        }
    }

    /** Before the hand is drawn: it always stays sharp. */
    static void afterWorld(Matrix4f projection) {
        Scenery.Depth mod = Reka.mods.depth;
        if (!mod.isOn()) return;
        float wanted = mod.focus.value;
        Entity entity = minecraft().getCameraEntity();
        if (mod.isAutomatic.isOn && entity != null) {
            HitResult hit = minecraft().crosshairTarget != null && minecraft().crosshairTarget.type == HitResult.Type.field_1331 ? minecraft().crosshairTarget : entity.raycast(128, 1);
            wanted = hit == null || hit.pos == null ? 128 : (float) Math.max(1, hit.pos.distanceTo(new Vec3d(Reka.game.eyeX, Reka.game.eyeY, Reka.game.eyeZ)));
        }
        focus += (wanted - focus) * (float) (1 - Math.exp(-step() * 8));
        FAR.copy();
        DEPTH.draw(FAR, projection.m22, projection.m32, focus, mod.strength.value, mod.range.value);
    }

    private static double step() { return Math.max(0, Math.min(0.1, Reka.time() - lastTime)); }

    /** When the world and the hand are drawn. */
    public static void afterHand() {
        Glow.draw();
        Glow.begin(false);
        float share = Reka.mods.blur.share((float) step());
        lastTime = Reka.time();
        if (share > 0) {
            if (hasLast && LAST.isRight()) TRAILS.draw(LAST, share);
            LAST.copy();
        }
        hasLast = share > 0;
        float[] colors = Scenery.colorEffect();
        if (colors != null) COLORS.draw(null, colors);
    }

    /**
     * Makes the whole screen less sharp, for the menu. The work is done on a small picture in the corner of the screen, which is then
     * covered: so it needs nothing that an old graphics card does not have.
     */
    static void soften(float pixels) {
        if (SOFTER.prepare() < 0 || MIX.prepare() < 0) return;
        int width = minecraft().field_0_2581, height = minecraft().field_0_2582, wide = Math.max(1, width / 4), high = Math.max(1, height / 4);
        WORLD.copy();
        GL11.glPushAttrib(GL11.GL_VIEWPORT_BIT | GL11.GL_SCISSOR_BIT);
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
        GL11.glViewport(0, 0, wide, high);
        SOFTER.paint(WORLD, null, 0, 0);
        SOFT.copy(wide, high);
        SOFTER.paint(SOFT, null, pixels / 4, 0);
        SOFT.copy(wide, high);
        SOFTER.paint(SOFT, null, 0, pixels / 4);
        SOFT.copy(wide, high);
        GL11.glPopAttrib();
        MIX.paint(WORLD, SOFT, Math.min(1, pixels / 5)); // The small picture is already less sharp: it comes little by little
    }

    /** A halo around the shapes: a thin one, and a wide one. */
    static void glow(Runnable shapes, float strength, float solid) {
        if (strength <= 0 || SOFTER.prepare() < 0 || MIX.prepare() < 0 || GLOW.prepare() < 0) return;
        int width = minecraft().field_0_2581, height = minecraft().field_0_2582, wide = Math.max(1, width / 4), high = Math.max(1, height / 4);
        WORLD.copy();
        Gl.begin();
        GL11.glClearColor(0, 0, 0, 1);
        GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
        shapes.run();
        Gl.end();
        MASK.copy();
        GL11.glPushAttrib(GL11.GL_VIEWPORT_BIT | GL11.GL_SCISSOR_BIT);
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
        GL11.glViewport(0, 0, wide, high);
        SOFTER.paint(MASK, null, 0, 0);
        SOFT.copy(wide, high);
        soften(SOFT, SOFT, high * Scenery.THIN_GLOW);
        soften(SOFT, WIDE, high * Scenery.WIDE_GLOW);
        GL11.glPopAttrib();
        MIX.paint(WORLD, null, 0);
        GLOW.paint(true, MASK, WIDE, strength * 1.8f, 0.6f, solid);
        GLOW.paint(true, MASK, SOFT, strength, 0.75f, 0);
    }

    /** Sideways, then up and down. */
    private static void soften(Picture from, Picture to, float step) {
        SOFTER.paint(from, null, step, 0);
        to.copy(from.width, from.height);
        SOFTER.paint(to, null, 0, step);
        to.copy(from.width, from.height);
    }

    /** The next world has nothing to do with the last one. */
    static void forget() { hasLast = false; }
}
