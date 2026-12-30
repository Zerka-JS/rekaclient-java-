package rekaclient.legacy;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.class_0_686;
import net.minecraft.client.GlStateManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.TextRenderer;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.scoreboard.ScoreboardPlayerScore;
import net.minecraft.scoreboard.Team;
import net.minecraft.util.Formatting;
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

    private static MinecraftClient minecraft() { return MinecraftClient.getInstance(); }

    /** The title screen of Rekaclient. Its name takes the place of the one of the game, above the first button. */
    public static void drawTitle() {
        class_0_686 size = new class_0_686(minecraft());
        float buttons = (size.method_0_2460() / 4f + 48) * size.method_0_2463();
        TitleScenery.draw(new Flat(), minecraft().field_0_2581, minecraft().field_0_2582, Reka.time(), buttons * 0.52f, Math.min(buttons * 0.45f, minecraft().field_0_2582 * 0.16f));
    }
    /** Behind our menu, without the name. */
    static void drawNight() { TitleScenery.draw(new Flat(), minecraft().field_0_2581, minecraft().field_0_2582, Reka.time(), -10000, 1); }

    // ---------- The parts that can go somewhere else

    /** Moves what is drawn next. The place that the game wants is in its own pixels. */
    public static void move(Part part, float x, float y, float width, float height) {
        float scale = new class_0_686(minecraft()).method_0_2463();
        float[] place = part.place(x * scale, y * scale, width * scale, height * scale, minecraft().field_0_2581, minecraft().field_0_2582);
        if (place == null) return;
        GlStateManager.method_4348(place[0] / scale, place[1] / scale, 0);
        GlStateManager.method_4384(place[2], place[2], 1);
        GlStateManager.method_4348(-x, -y, 0);
    }

    /** The width of the texts of the scoreboard and the number of its lines, as in InGameHud.renderScoreboardSidebar(). */
    public static int[] sizeOf(ScoreboardObjective objective, TextRenderer font) {
        Scoreboard scoreboard = objective.getScoreboard();
        int width = font.getWidth(objective.method_1114()), lines = 0;
        List<ScoreboardPlayerScore> scores = new ArrayList<>(scoreboard.getAllPlayerScores(objective));
        scores.removeIf(score -> score.getPlayerName() == null || score.getPlayerName().startsWith("#"));
        for (ScoreboardPlayerScore score : scores.subList(Math.max(0, scores.size() - 15), scores.size())) {
            width = Math.max(width, font.getWidth(Team.method_1142(scoreboard.getPlayerTeam(score.getPlayerName()), score.getPlayerName()) + ": " + Formatting.field_1061 + score.getScore()));
            lines++;
        }
        return new int[]{width, lines};
    }

    /** The light of the enchantments, or the usual one without the mod. */
    public static int glint(int usual) {
        if (!Reka.mods.glint.isOn()) return usual;
        return Colors.mix(0xff000000, Reka.mods.glint.color.get() | 0xff000000, Colors.alpha(Reka.mods.glint.color.get()) / 255f); // The game adds it to what is there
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
    public static boolean drawKnife(ItemStack item, int x, int y) {
        Item chosen = Reka.cosmetics == null ? null : Reka.cosmetics.get(Slot.KNIFE);
        Tier tier = chosen == null || item == null ? null : Tier.ofSword(Names.of(item));
        if (tier == null) return false;
        int scale = new class_0_686(minecraft()).method_0_2463();
        if (chosen != knife || Reka.cosmetics.get(Slot.FINISH) != finish || size != 16 * scale) {
            Arrays.fill(ICONS, null);
            knife = chosen;
            finish = Reka.cosmetics.get(Slot.FINISH);
            size = 16 * scale; // One pixel of the picture is one of the screen
        }
        Icon icon = ICONS[tier.ordinal()];
        if (icon == null) icon = ICONS[tier.ordinal()] = new Icon(Knives.icon(knife, finish, tier, size));
        Flat flat = new Flat();
        float left = x * scale, top = y * scale;
        flat.draw(icon.knife, new float[]{left, top, 0, 0, left, top + size, 0, 1, left + size, top + size, 1, 1, left + size, top, 1, 0}, new int[]{-1, -1, -1, -1}, 4);
        if (item.hasGlint()) shine(flat, icon.shine, left, top);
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

    private static final class Logo extends ClickableWidget {
        private final Canvas canvas = new Canvas();
        private final Screen parent;

        Logo(int x, int y, Screen parent) {
            super(7311, x, y, 20, 20, "");
            this.parent = parent;
        }

        @Override public void render(MinecraftClient minecraft, int mouseX, int mouseY) {
            super.render(minecraft, mouseX, mouseY);
            if (!visible) return;
            int scale = new class_0_686(minecraft).method_0_2463();
            canvas.begin(new Flat(), minecraft.field_0_2581, minecraft.field_0_2582);
            canvas.icon("white-logo", (x + 3) * scale, (y + 3) * scale, 14 * scale, Reka.mods.menu.logo.get());
            canvas.end();
        }
    }

    /** At the right of a button of a menu. */
    public static void addButton(Screen parent, List<ClickableWidget> all, int id) {
        for (ClickableWidget each : all) if (each.field_2077 == id) {
            all.add(new Logo(each.x + 204, each.y, parent));
            return;
        }
    }

    /** True when it was our button. */
    public static boolean press(ClickableWidget button) {
        if (!(button instanceof Logo)) return false;
        Reka.menu.openCosmetics();
        minecraft().setScreen(new MenuScreen(((Logo) button).parent));
        return true;
    }
}
