package rekaclient.fabric;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.gizmos.DrawableGizmoPrimitives;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import rekaclient.Reka;
import rekaclient.cosmetics.Painter;
import rekaclient.cosmetics.Texture;
import rekaclient.draw.Ribbons;
import rekaclient.game.Key;

/** What the game calls, see the mixins. */
public final class InGame {
    private static final Minecraft MINECRAFT = Minecraft.getInstance();
    private static JavaGame game;
    private static boolean hears;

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
        Filters.beginPicture();
        game.readFrame(clock);
        if (game.isInWorld) Reka.frame();
        else Filters.forget();
        Tints.update();
        if (!hears) { // Not at the start: the game makes its sounds later
            hears = true;
            MINECRAFT.getSoundManager().addListener(InGame::hear);
        }
        FirstPerson.update(MINECRAFT.player, clock.getGameTimeDeltaPartialTick(true), MINECRAFT.isPaused());
    }

    private static void hear(SoundInstance sound, WeighedSoundEvents event, float range, boolean isLoaded) {
        String caption = event.getSubtitle() == null ? "" : event.getSubtitle().getString();
        Reka.mods.captions.hear(sound.getIdentifier().getPath(), caption, sound.isRelative() ? game.x : sound.getX(), sound.isRelative() ? game.z : sound.getZ());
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

    /** Those who were just eliminated, in the light of the place where they were. */
    public static void drawFallen(PoseStack place, Vec3 camera, SubmitNodeCollector out) {
        Reka.mods.animations.drawFallen(body -> new Painter() {
            @Override public void draw(Texture texture, boolean glows, boolean canGlint, Shape shape) {}

            @Override public void paint(Object picture, boolean isSolid, Paint shape) {
                place.pushPose();
                place.translate(body.x - camera.x, body.y - camera.y, body.z - camera.z);
                Brush.worn(place, out, body.light).paint(picture, isSolid, shape);
                place.popPose();
            }
        });
    }

    public static boolean showsOwnName(Entity entity) {
        return entity == MINECRAFT.player && Reka.mods.nametag.isOn() && Reka.mods.nametag.showsOwn.isOn && !MINECRAFT.options.getCameraType().isFirstPerson() && !MINECRAFT.gui.hud.isHidden() && MINECRAFT.gui.screen() == null;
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
