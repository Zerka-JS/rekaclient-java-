package rekaclient.fabric;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.numbers.StyledFormat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import org.joml.Matrix3x2f;
import rekaclient.Reka;
import rekaclient.cosmetics.Colors;
import rekaclient.cosmetics.Image;
import rekaclient.cosmetics.Item;
import rekaclient.cosmetics.Knives;
import rekaclient.cosmetics.Slot;
import rekaclient.cosmetics.Texture;
import rekaclient.cosmetics.Tier;
import rekaclient.draw.Canvas;
import rekaclient.draw.TitleScenery;
import rekaclient.mods.Part;

/** What changes in the interface of the game. */
public final class Interface {
    private Interface() {}

    /** The title screen of Rekaclient. Its name takes the place of the one of the game, above the first button. */
    public static void drawTitle(GuiGraphicsExtractor graphics) {
        var window = Minecraft.getInstance().getWindow();
        float buttons = (graphics.guiHeight() / 4f + 48) * window.getGuiScale();
        TitleScenery.draw(new Flat(graphics), window.getWidth(), window.getHeight(), Reka.time(), buttons * 0.52f, Math.min(buttons * 0.45f, window.getHeight() * 0.16f));
    }

    // ---------- The parts that can go somewhere else

    /** Moves what is drawn next. The place that the game wants is in its own pixels. */
    public static void move(Part part, Matrix3x2f pose, float x, float y, float width, float height) {
        var window = Minecraft.getInstance().getWindow();
        float scale = window.getGuiScale();
        float[] place = part.place(x * scale, y * scale, width * scale, height * scale, window.getWidth(), window.getHeight());
        if (place != null) pose.translate(place[0] / scale, place[1] / scale).scale(place[2]).translate(-x, -y);
    }

    /** The width of the texts of the scoreboard and the number of its lines, as in Hud.displayScoreboardSidebar(). */
    public static int[] sizeOf(Objective objective, Font font) {
        Scoreboard scoreboard = objective.getScoreboard();
        var format = objective.numberFormatOrDefault(StyledFormat.SIDEBAR_DEFAULT);
        int width = font.width(objective.getDisplayName()), lines = 0;
        for (var score : scoreboard.listPlayerScores(objective)) {
            if (score.isHidden()) continue;
            int number = font.width(score.formatValue(format));
            width = Math.max(width, font.width(PlayerTeam.formatNameForTeam(scoreboard.getPlayersTeam(score.owner()), score.ownerName())) + (number > 0 ? font.width(": ") + number : 0));
            lines++;
        }
        return new int[]{width, Math.min(15, lines)};
    }

    // ---------- The knives, instead of the pictures of the swords

    private static final class Icon {
        final Texture knife, shine;

        Icon(Image image) {
            Image white = new Image(image.width, image.height);
            for (int i = 0; i < image.pixels.length; i++) white.pixels[i] = image.pixels[i] >>> 24 == 0 ? 0xffffff : -1;
            knife = new Texture(image, true);
            shine = new Texture(white, true);
        }
    }

    private static final Icon[] ICONS = new Icon[Tier.values().length];
    private static Item knife, finish;
    private static int size;

    /** True when a knife took the place of the item. */
    public static boolean drawKnife(GuiGraphicsExtractor graphics, ItemStack item, int x, int y) {
        Item chosen = Reka.cosmetics.get(Slot.KNIFE);
        Tier tier = chosen == null ? null : Tier.ofSword(JavaGame.id(item));
        if (tier == null) return false;
        int scale = Minecraft.getInstance().getWindow().getGuiScale();
        if (chosen != knife || Reka.cosmetics.get(Slot.FINISH) != finish || size != 16 * scale) {
            java.util.Arrays.fill(ICONS, null);
            knife = chosen;
            finish = Reka.cosmetics.get(Slot.FINISH);
            size = 16 * scale; // One pixel of the picture is one of the screen
        }
        Icon icon = ICONS[tier.ordinal()];
        if (icon == null) icon = ICONS[tier.ordinal()] = new Icon(Knives.icon(knife, finish, tier, size));
        Flat flat = new Flat(graphics);
        float left = x * scale, top = y * scale;
        flat.draw(icon.knife, new float[]{left, top, 0, 0, left, top + size, 0, 1, left + size, top + size, 1, 1, left + size, top, 1, 0}, new int[]{-1, -1, -1, -1}, 4);
        if (item.hasFoil()) shine(flat, icon.shine, left, top);
        return true;
    }

    /** The light of the enchantments goes over the blade. */
    private static void shine(Flat flat, Texture picture, float left, float top) {
        int parts = 8, color = Reka.mods.glint.isOn() ? Reka.mods.glint.color.get() : 0xffa060ff;
        float[] corners = new float[parts * 16];
        int[] colors = new int[parts * 4];
        double time = Reka.time() * 0.4;
        for (int i = 0; i < parts; i++) for (int j = 0; j < 4; j++) {
            float u = (i + (j < 2 ? 0 : 1)) / (float) parts, v = j == 0 || j == 3 ? 0 : 1;
            int at = i * 4 + j;
            corners[at * 4] = left + u * size;
            corners[at * 4 + 1] = top + v * size;
            corners[at * 4 + 2] = u;
            corners[at * 4 + 3] = v;
            colors[at] = Colors.fade(color, (float) (0.12 + 0.4 * Math.pow(Math.sin(Math.PI * (u * 0.8 + v * 0.35 - time)), 4)));
        }
        flat.draw(picture, corners, colors, parts * 4);
    }

    // ---------- Our button in the menus of the game

    private static final class Logo extends Button {
        private final Canvas canvas = new Canvas();

        Logo(int x, int y, Screen parent) {
            super(x, y, 20, 20, Component.literal(Reka.NAME), button -> open(parent), DEFAULT_NARRATION);
            setTooltip(Tooltip.create(Component.literal(Reka.NAME)));
        }

        private static void open(Screen parent) {
            Reka.menu.openCosmetics();
            Minecraft.getInstance().gui.setScreen(new MenuScreen(parent));
        }

        @Override protected void extractContents(GuiGraphicsExtractor graphics) {
            extractDefaultSprite(graphics);
            var window = Minecraft.getInstance().getWindow();
            int scale = window.getGuiScale();
            canvas.begin(new Flat(graphics), window.getWidth(), window.getHeight());
            canvas.icon("white-logo", (getX() + 3) * scale, (getY() + 3) * scale, 14 * scale, Colors.fade(Reka.mods.menu.logo.get(), alpha));
            canvas.end();
        }
    }

    /** At the right of the first button of a menu. */
    public static Button button(Screen parent, AbstractWidget first) { return new Logo(first.getX() + first.getWidth() + 4, first.getY(), parent); }
}
