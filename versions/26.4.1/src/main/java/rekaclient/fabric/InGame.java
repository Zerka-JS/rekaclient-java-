package rekaclient.fabric;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.gizmos.DrawableGizmoPrimitives;
import net.minecraft.world.phys.Vec3;
import rekaclient.Reka;
import rekaclient.draw.Ribbons;
import rekaclient.game.Key;

/** What the game calls, see the mixins. */
public final class InGame {
    private static final Minecraft MINECRAFT = Minecraft.getInstance();
    private static JavaGame game;

    private InGame() {}

    /** Null while the game starts. */
    public static JavaGame game() { return game; }

    public static void start() { Reka.start(game = new JavaGame()); }

    // ---------- Time

    public static void tick(boolean isPaused) {
        if (MINECRAFT.player == null || MINECRAFT.level == null || isPaused) return;
        game.readTick();
        Reka.tick();
    }

    /** Before each picture. */
    public static void frame(DeltaTracker clock) {
        Pictures.ALL.begin(Reka.time());
        game.readFrame(clock);
        if (game.isInWorld) Reka.frame();
        FirstPerson.update(MINECRAFT.player, clock.getGameTimeDeltaPartialTick(true), MINECRAFT.isPaused());
    }

    /** Once the game knows where the camera is and what the player looks at. */
    public static void look() { game.readCamera(); }

    // ---------- Pictures

    public static void drawHud(GuiGraphicsExtractor graphics) {
        graphics.nextStratum();
        Reka.drawHud(new Flat(graphics), game.width, game.height);
    }

    /** Shapes in the world: some are hidden by the blocks, some are not. */
    private static final class Shapes extends Ribbons {
        private final DrawableGizmoPrimitives behind, onTop;

        Shapes(DrawableGizmoPrimitives behind, DrawableGizmoPrimitives onTop) {
            this.behind = behind;
            this.onTop = onTop;
            lookFrom(game.eyeX, game.eyeY, game.eyeZ);
        }

        @Override public void quad(double x0, double y0, double z0, double x1, double y1, double z1, double x2, double y2, double z2, double x3, double y3, double z3, int color, boolean isSeenThrough) {
            (isSeenThrough ? onTop : behind).addQuad(new Vec3(x0, y0, z0), new Vec3(x1, y1, z1), new Vec3(x2, y2, z2), new Vec3(x3, y3, z3), color);
        }
    }

    public static void drawWorld(DrawableGizmoPrimitives behind, DrawableGizmoPrimitives onTop) {
        if (game.isInWorld && !game.isHudHidden) Reka.drawWorld(new Shapes(behind, onTop));
    }

    // ---------- Keys

    /** Only while the player plays: the menus of the game keep their keys. */
    private static boolean isPlaying() { return MINECRAFT.player != null && MINECRAFT.gui.screen() == null && MINECRAFT.gui.overlay() == null; }

    /** True when the game must not see it. */
    public static boolean key(int code, boolean isDown) {
        Key key = Keys.of(code);
        return key != Key.NONE && isPlaying() && Reka.key(key, isDown);
    }

    public static boolean button(int button, boolean isDown) {
        Key key = Keys.ofButton(button);
        game.button(key, isDown);
        return isPlaying() && MINECRAFT.mouseHandler.isMouseGrabbed() && Reka.key(key, isDown);
    }

    public static boolean scroll(double by) { return isPlaying() && Reka.scroll(by); }
}
