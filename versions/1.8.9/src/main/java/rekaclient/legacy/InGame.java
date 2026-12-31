package rekaclient.legacy;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.entity.Entity;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.util.vector.Matrix4f;
import rekaclient.Reka;
import rekaclient.cosmetics.Painter;
import rekaclient.cosmetics.Texture;
import rekaclient.draw.Ribbons;
import rekaclient.game.Key;

/** What the game calls, see the mixins. */
public final class InGame {
    private static final MinecraftClient MINECRAFT = MinecraftClient.getInstance();
    private static JavaGame game;

    private InGame() {}

    /** Null while the game starts. */
    public static JavaGame game() { return game; }

    public static void start() { Reka.start(game = new JavaGame()); }

    // ---------- Time

    public static void tick() {
        if (MINECRAFT.player == null || MINECRAFT.world == null || MINECRAFT.isPaused()) return;
        FirstPerson.hitWhileGuarding(MINECRAFT.player, MINECRAFT.options.attackKey.isPressed());
        game.readTick();
        Reka.tick();
    }

    /** Before each picture. */
    public static void frame(float ticks) {
        Pictures.ALL.begin(Reka.time());
        game.readFrame(ticks);
        if (game.isInWorld) Reka.frame();
        else Filters.forget();
        Glow.begin(game.isInWorld);
        FirstPerson.update(MINECRAFT.player, ticks, MINECRAFT.isPaused());
    }

    // ---------- Pictures

    public static void drawHud() {
        if (Reka.mods != null) Reka.drawHud(new Flat(), game.width, game.height);
    }

    /** Shapes in the world: some are hidden by the blocks, some are not. The game places the world around the feet of the camera. */
    private static final class Shapes extends Ribbons {
        private final BufferBuilder out = Tessellator.getInstance().getBuffer();
        private boolean isOpen, isSeenThrough;

        Shapes() { lookFrom(game.eyeX, game.eyeY, game.eyeZ); }

        private void add(double x, double y, double z, int color) {
            out.vertex(x - game.originX(), y - game.originY(), z - game.originZ()).color(color >> 16 & 255, color >> 8 & 255, color & 255, color >>> 24).next();
        }

        @Override public void quad(double x0, double y0, double z0, double x1, double y1, double z1, double x2, double y2, double z2, double x3, double y3, double z3, int color, boolean isSeenThrough) {
            if (isOpen && this.isSeenThrough != isSeenThrough) finish();
            if (!isOpen) out.begin(GL11.GL_QUADS, VertexFormats.POSITION_COLOR);
            isOpen = true;
            this.isSeenThrough = isSeenThrough;
            add(x0, y0, z0, color);
            add(x1, y1, z1, color);
            add(x2, y2, z2, color);
            add(x3, y3, z3, color);
        }

        void finish() {
            if (!isOpen) return;
            isOpen = false;
            if (isSeenThrough) GL11.glDisable(GL11.GL_DEPTH_TEST);
            else GL11.glEnable(GL11.GL_DEPTH_TEST);
            Tessellator.getInstance().draw();
        }
    }

    /** Once the world is there, before the hand. */
    public static void afterWorld(float ticks) {
        if (!game.isInWorld || MINECRAFT.getCameraEntity() == null) return;
        Matrix4f projection = game.readCamera(ticks);
        if (!game.isHudHidden) {
            Gl.begin();
            Gl.flat();
            Gl.setLightPicture(false);
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            Shapes shapes = new Shapes();
            Reka.drawWorld(shapes);
            shapes.finish();
            Gl.end();
        }
        drawFallen();
        Glow.draw();
        Filters.afterWorld(projection);
    }

    /** Those who were just eliminated, in the light of the place where they were. */
    private static void drawFallen() {
        Reka.mods.animations.drawFallen(body -> new Painter() {
            @Override public void draw(Texture texture, boolean glows, boolean canGlint, Shape shape) {}

            @Override public void paint(Object picture, boolean isSolid, Paint shape) {
                GL11.glPushMatrix();
                GL11.glTranslated(body.x - game.originX(), body.y - game.originY(), body.z - game.originZ());
                if (picture != null) {
                    MINECRAFT.gameRenderer.enableLightmap();
                    GL13.glMultiTexCoord2f(GL13.GL_TEXTURE1, body.light % 65536, body.light / 65536);
                }
                Brush.worn().paint(picture, isSolid, shape);
                if (picture != null) MINECRAFT.gameRenderer.disableLightmap();
                GL11.glPopMatrix();
            }
        });
    }

    public static boolean showsOwnName(Entity entity) {
        return entity == MINECRAFT.player && !Doll.isDrawing() && Reka.mods.nametag.isOn() && Reka.mods.nametag.showsOwn.isOn && MINECRAFT.options.perspective != 0 && !MINECRAFT.options.hudHidden && MINECRAFT.currentScreen == null;
    }

    // ---------- Keys

    /** Only while the player plays: the menus of the game keep their keys. */
    private static boolean isPlaying() { return MINECRAFT.player != null && MINECRAFT.currentScreen == null; }

    /** Goes to the next event of the keyboard that the game must see. */
    public static boolean nextKey(boolean isThere) {
        while (isThere && takesKey()) isThere = Keyboard.next();
        return isThere;
    }
    private static boolean takesKey() {
        Key key = Keys.of(Keyboard.getEventKey());
        return key != Key.NONE && !Keyboard.isRepeatEvent() && isPlaying() && Reka.key(key, Keyboard.getEventKeyState());
    }

    /** The same for the mouse. */
    public static boolean nextMouse(boolean isThere) {
        while (isThere && takesMouse()) isThere = Mouse.next();
        return isThere;
    }
    private static boolean takesMouse() {
        if (!isPlaying()) return false;
        int button = Mouse.getEventButton(), wheel = Mouse.getEventDWheel();
        if (button >= 0) {
            Key key = Key.mouse(button);
            return key != Key.NONE && MINECRAFT.field_0_2600 && Reka.key(key, Mouse.getEventButtonState());
        }
        return wheel != 0 && Reka.scroll(Integer.signum(wheel));
    }
}
