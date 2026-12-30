package rekaclient.mods;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import rekaclient.Reka;
import rekaclient.cosmetics.Colors;
import rekaclient.draw.Canvas;
import rekaclient.draw.WorldCanvas;
import rekaclient.game.Game;
import rekaclient.game.Key;
import rekaclient.module.Module;
import rekaclient.module.Option;
import rekaclient.module.Settings;

/** Marks in the world, with a beam and a name. */
public final class Waypoints extends Module implements Scenery.InWorld {
    public static final class Point {
        public int x, y, z;
        String world, dimension;
        boolean isDeath;
        Option.Toggle isOn, hasBeam;
        Option.Text name;
        public Option.Color color;
    }

    private final List<Point> points = new ArrayList<>();
    private final Option.Bind key;
    private final Option.Slider distance, radius, opacity, rounding;
    private final Option.Toggle isRandom, hasMeters, hasBorder, hasBackground;
    private final int ownOptions;

    Waypoints() {
        super("Waypoints", "Allows you to mark points in your world.", "waypoints");
        title("Main");
        action("Add another Waypoint", "Where you are now.", "Add", () -> add("Waypoint " + (points.size() + 1), false));
        key = bind("Add waypoint keybind", "", Key.B);
        distance = whole("Distance", "Change until which distance waypoints will be drawn.", 1000, 10, 10000);
        isRandom = toggle("Randomize Waypoint Color", "", true);
        title("Looks");
        hasMeters = toggle("Show Distance", "", true);
        hasBackground = toggle("Background", "", true);
        opacity = slider("Opacity", "", 0.35f, 0, 1);
        opacity.when(() -> hasBackground.isOn);
        rounding = slider("Rounding", "", 10, 0, 50);
        hasBorder = toggle("Border", "Draw a Border?", true);
        radius = slider("Beam Radius", "", 0.2f, 0.05f, 1);
        ownOptions = options.size();
    }

    private static Game game() { return Reka.game; }
    /** Each world and each server has its own. */
    private static String place() { return game().server.isEmpty() ? game().world : game().server; }

    private void add(String name, boolean isDeath) {
        Game game = game();
        Point point = new Point();
        point.x = (int) Math.floor(game.x);
        point.y = (int) Math.floor(game.y);
        point.z = (int) Math.floor(game.z);
        point.world = place();
        point.dimension = game.dimension;
        point.isDeath = isDeath;
        points.add(point);
        build();
        point.name.value = name;
        point.color.argb = isDeath ? 0xffff4a5a : isRandom.isOn ? Colors.hue(new Random().nextFloat(), 0.7f, 1) : 0xffa874ff;
        Reka.save();
    }

    void addDeath(int most) {
        int deaths = 0;
        for (Point point : points) if (point.isDeath) deaths++;
        for (int i = 0; i < points.size() && deaths >= most; i++) if (points.get(i).isDeath) {
            points.remove(i--);
            deaths--;
        }
        add("Death", true);
    }

    /** One group of options for each point. */
    private void build() {
        options.subList(ownOptions, options.size()).clear();
        for (Point point : points) {
            title(point.x + " " + point.y + " " + point.z + " - " + Counters.Coordinates.dimensionName(point.dimension) + (point.world.isEmpty() ? "" : " - " + point.world));
            if (point.name == null) {
                point.isOn = toggle("Enabled", "Change if the waypoint should be shown or not.", true);
                point.name = text("Name", "Change the name of the waypoint.", "Waypoint");
                point.color = color("Color", "Change the color of the waypoint.", 0xa874ff, 1);
                point.hasBeam = toggle("Show Beam", "", true);
            } else {
                add(point.isOn);
                add(point.name);
                add(point.color);
                add(point.hasBeam);
            }
            action("Delete Waypoint", "", "Delete", () -> {
                points.remove(point);
                build();
            });
        }
    }

    /** The points of this world, near enough. */
    public List<Point> visible() {
        List<Point> visible = new ArrayList<>();
        if (isOn()) for (Point point : points)
            if (point.isOn.isOn && point.world.equals(place()) && point.dimension.equals(game().dimension) && far(point) <= distance.value) visible.add(point);
        return visible;
    }

    private static double far(Point point) { return Math.sqrt(Math.pow(point.x + 0.5 - game().x, 2) + Math.pow(point.y - game().y, 2) + Math.pow(point.z + 0.5 - game().z, 2)); }

    @Override public void key(Key pressed, boolean isDown) {
        if (!isDown || !key.is(pressed)) return;
        add("Waypoint " + (points.size() + 1), false);
        Reka.notify("Waypoint added");
    }

    @Override public void draw(WorldCanvas canvas, double time) {
        for (Point point : visible()) {
            if (!point.hasBeam.isOn) continue;
            // Nothing is drawn far away: the beam comes nearer and becomes thinner
            double dx = point.x + 0.5 - game().eyeX, dz = point.z + 0.5 - game().eyeZ, far = Math.hypot(dx, dz), by = far > 100 ? 100 / far : 1;
            double x = game().eyeX + dx * by, z = game().eyeZ + dz * by, low = Math.max(game().lowest, game().eyeY - 250), high = Math.max(game().highest, game().eyeY) + 200;
            for (int ring = 0; ring < 2; ring++) {
                double size = radius.value * (ring == 0 ? 0.6 : 1) * Math.max(by, 0.3);
                int color = Colors.fade(0xff000000 | point.color.rgb(), ring == 0 ? 0.55f : 0.2f), sides = 8;
                for (int i = 0; i < sides; i++) {
                    double a = 2 * Math.PI * i / sides + time * 0.5, b = 2 * Math.PI * (i + 1) / sides + time * 0.5;
                    canvas.quad(x + Math.cos(a) * size, low, z + Math.sin(a) * size, x + Math.cos(a) * size, high, z + Math.sin(a) * size,
                        x + Math.cos(b) * size, high, z + Math.sin(b) * size, x + Math.cos(b) * size, low, z + Math.sin(b) * size, color, false);
                }
            }
        }
    }

    @Override public void draw(Canvas canvas, double time) {
        for (Point point : visible()) {
            double dx = point.x + 0.5 - game().eyeX, dy = point.y + 1.5 - game().eyeY, dz = point.z + 0.5 - game().eyeZ, by = Math.min(1, 50 / Math.max(1, Math.sqrt(dx * dx + dy * dy + dz * dz)));
            float[] place = game().project(game().eyeX + dx * by, game().eyeY + dy * by, game().eyeZ + dz * by);
            if (place == null) continue;
            float size = canvas.height() * 0.017f, high = size * (hasMeters.isOn ? 2.9f : 1.8f), corner = rounding.value * canvas.height() / 1080;
            String meters = Math.round(far(point)) + " m";
            float width = Math.max(Canvas.textWidth(point.name.value, size, true), hasMeters.isOn ? Canvas.textWidth(meters, size * 0.8f, false) : 0) + size * 1.2f, x = place[0] - width / 2, y = place[1] - high / 2;
            int color = 0xff000000 | point.color.rgb();
            if (hasBackground.isOn) canvas.round(x, y, width, high, corner, Colors.fade(Colors.mix(0xff000000, color, 0.35f), opacity.value));
            if (hasBorder.isOn) canvas.border(x, y, width, high, corner, Math.max(1, canvas.height() / 540f), color);
            canvas.text(point.name.value, place[0], y + size * 0.95f, size, true, 0xffffffff, Canvas.CENTER);
            if (hasMeters.isOn) canvas.text(meters, place[0], y + size * 2.1f, size * 0.8f, false, 0xccffffff, Canvas.CENTER);
        }
    }

    @Override protected void write(Settings.Section section) {
        section.put("count", String.valueOf(points.size()));
        for (int i = 0; i < points.size(); i++) {
            Point point = points.get(i);
            section.put("point " + i, point.x + " " + point.y + " " + point.z + " " + (point.isDeath ? 1 : 0) + " " + point.dimension + " " + point.world);
        }
        super.write(section);
    }

    @Override protected void read(Settings.Section section) {
        points.clear();
        try {
            for (int i = 0, count = Integer.parseInt(section.get("count", "0")); i < count; i++) {
                String[] parts = section.get("point " + i, "0 0 0 0 overworld ").split(" ", 6);
                Point point = new Point();
                point.x = Integer.parseInt(parts[0]);
                point.y = Integer.parseInt(parts[1]);
                point.z = Integer.parseInt(parts[2]);
                point.isDeath = parts[3].equals("1");
                point.dimension = parts[4];
                point.world = parts.length > 5 ? parts[5] : "";
                points.add(point);
            }
        } catch (RuntimeException e) {
            System.err.println("[RekaClient] Cannot read a waypoint: " + e);
        }
        build();
        super.read(section);
    }

    @Override public void reset() {
        points.clear();
        build();
        super.reset();
    }
}
