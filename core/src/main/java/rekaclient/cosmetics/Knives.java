package rekaclient.cosmetics;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Knives take the place of the swords. Only the look changes: the game still sees a sword. */
public final class Knives {
    private static final float GRID_STEP = 0.5f; // The patterns of the skins use a grid: its step, in units of the model
    private static final Vec3 MIDDLE = new Vec3(0, 8, 0);

    /** In the order of the numbers in the .knife files. The pin always shows what the sword is made of. */
    private static final int BLADE = 1, HANDLE = 2, GRIP = 3, METAL = 4;

    private Knives() {}

    /** The last ones are kept: painting takes a moment. */
    private static final Map<String, Model> KNOWN = new LinkedHashMap<String, Model>(16, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, Model> eldest) { return size() > 16; }
    };

    /** The finish may be null: the blade then has the color of the sword. The simple shape is for the knives seen from far away. */
    public static Model model(Item knife, Item finish, Tier tier) { return pair(knife, finish, tier, false); }
    public static Model simpleModel(Item knife, Item finish, Tier tier) { return pair(knife, finish, tier, true); }

    /** For a small picture: it does not push the knives of the players out of the memory. */
    static Model once(Item knife, Item finish, Tier tier) {
        synchronized (KNOWN) {
            Model known = KNOWN.get(knife.id + "/" + (finish == null ? "" : finish.id) + "/" + tier);
            if (known != null) return known;
        }
        return build(knife, finish, tier, false, null);
    }

    private static Model pair(Item knife, Item finish, Tier tier, boolean isSimple) {
        String key = knife.id + "/" + (finish == null ? "" : finish.id) + "/" + tier;
        synchronized (KNOWN) {
            Model known = KNOWN.get(isSimple ? key + "/simple" : key);
            if (known != null) return known;
        }
        Model full = build(knife, finish, tier, false, null);
        Model simple = build(knife, finish, tier, true, full.texture); // With the same picture
        synchronized (KNOWN) {
            KNOWN.put(key, full);
            KNOWN.put(key + "/simple", simple);
        }
        return isSimple ? simple : full;
    }

    private static Model build(Item knife, Item finishItem, Tier tier, boolean isSimple, Texture texture) {
        Finish finish = Finish.of(finishItem);
        KnifeMesh mesh = KnifeMesh.get(knife.id);
        List<Bone> bones = new ArrayList<>();
        bones.add(new Bone("grip", -1, MIDDLE, Vec3.ZERO, false, null, new float[0], true));
        String[] names = {"knife", "blade", "handle"};
        for (int i = 0; i < mesh.parts.length; i++) {
            KnifeMesh.Part part = mesh.parts[i];
            bones.add(new Bone(names[i], part.parent + 1, part.pivot, Vec3.ZERO, false, null, isSimple ? part.boxQuads : part.quads, !isSimple));
        }
        return new Model(texture != null ? texture : new Texture(paint(mesh, finish, tier), true), finish != null && finish.glows, 0, bones);
    }

    /** The shadows and the reflections come with the model, only the colors are missing. */
    static Image paint(KnifeMesh mesh, Finish finish, Tier tier) {
        int steel = Colors.mix(Colors.hex(0xd5dae2), tier.color, 0.72f);
        Image image = new Image(mesh.size, mesh.size);
        Finish.Spot spot = new Finish.Spot();
        for (int i = 0; i < image.pixels.length; i++) {
            int material = mesh.material[i];
            if (material == 0) continue;
            spot.x = mesh.x[i] / GRID_STEP + 12;
            spot.y = 12 - (mesh.y[i] - 8) / GRID_STEP;
            spot.along = mesh.along[i];
            spot.across = mesh.across[i];
            float shade = mesh.shade[i], shine = mesh.shine[i];
            int color;
            switch (material) {
                case BLADE: color = finish != null ? finish.blade.at(spot) : steel; break;
                case HANDLE: color = finish == null ? Colors.hex(0x35353a) : finish.paintsHandle ? Colors.mix(finish.blade.at(spot), finish.handle, 0.5f) : finish.handle; break;
                case GRIP: color = finish != null ? finish.grip : Colors.hex(0x1f1f23); break;
                case METAL: color = finish != null ? finish.metal : Colors.hex(0xaeb4bf); break;
                default: color = tier.color;
            }
            if (finish != null && finish.glows) {
                shade = 0.45f + 0.55f * shade;
                shine *= 0.4f;
            }
            float factor = shade + 0.35f * shine, light = 165 * shine;
            image.pixels[i] = Colors.of(255, lit(Colors.red(color), factor, light), lit(Colors.green(color), factor, light), lit(Colors.blue(color), factor, light));
        }
        return image;
    }

    private static int lit(int channel, float factor, float light) { return (int) Math.max(0, Math.min(255, channel * factor + light)); }

    /** The picture in the inventory, where a pixel is shown or not. */
    public static Image icon(Item knife, Item finish, Tier tier, int size) {
        Image icon = Preview.alone(model(knife, finish, tier), size);
        for (int i = 0; i < icon.pixels.length; i++) icon.pixels[i] = Colors.alpha(icon.pixels[i]) > 100 ? icon.pixels[i] | 0xff000000 : 0;
        return icon;
    }

    // ---- The light behind the blade

    private static String lightOf = "";
    private static int light;

    /** The liveliest color of the blade, as bright as it can be. */
    static int trailColor(Item finishItem, Tier tier) {
        String key = (finishItem == null ? "" : finishItem.id) + "/" + tier;
        if (key.equals(lightOf)) return light;
        Finish finish = Finish.of(finishItem);
        float red = 0, green = 0, blue = 0;
        Finish.Spot spot = new Finish.Spot();
        for (int i = 0; i < 60; i++) {
            spot.along = 0.3f + 0.7f * i / 59;
            spot.across = (i * 7 % 10) / 9f;
            spot.x = 2 + 20 * spot.along;
            spot.y = 10 + 4 * spot.across;
            int color = finish == null ? tier.color : finish.blade.at(spot);
            float most = Math.max(1, Math.max(Colors.red(color), Math.max(Colors.green(color), Colors.blue(color)))), least = Math.min(Colors.red(color), Math.min(Colors.green(color), Colors.blue(color)));
            float weight = 0.02f + (most - least) / most * most / 255; // The grey parts hardly count
            red += Colors.red(color) * weight;
            green += Colors.green(color) * weight;
            blue += Colors.blue(color) * weight;
        }
        float most = Math.max(1, Math.max(red, Math.max(green, blue))), pure = 1 - Math.min(red, Math.min(green, blue)) / most;
        float more = pure < 0.15f ? 1 : Math.min(1.8f, 0.8f / pure); // Steel stays white
        lightOf = key;
        return light = Colors.of(255, bright(red / most, more), bright(green / most, more), bright(blue / most, more));
    }

    private static int bright(float channel, float more) { return Math.round(255 * Math.max(0, 1 - (1 - channel) * Math.max(1, more))); }

    /** The tip of the blade, then the place where it leaves the handle. */
    static void bladeEnds(Item knife, Matrix[] parts, float[] ends) {
        switch (knife.id) {
            case "butterfly": bladeEnds(parts[2], -15.95f, 7.46f, -5.5f, 7.6f, ends); break;
            case "karambit": bladeEnds(parts[1], -11.91f, 5.85f, -2.5f, 7.4f, ends); break;
            default: bladeEnds(parts[1], -17.26f, 7.45f, -7.58f, 8.35f, ends);
        }
    }

    private static void bladeEnds(Matrix part, float tipX, float tipY, float baseX, float baseY, float[] ends) {
        ends[0] = part.x(tipX, tipY, 0);
        ends[1] = part.y(tipX, tipY, 0);
        ends[2] = part.z(tipX, tipY, 0);
        ends[3] = part.x(baseX, baseY, 0);
        ends[4] = part.y(baseX, baseY, 0);
        ends[5] = part.z(baseX, baseY, 0);
    }

    // ---- Places

    /** From the drawing of the knife to the arm of the player's model: see Model.Worn.part() for the arm. The size is in percent. */
    public static Matrix inHand(Item knife, int size, Matrix arm, boolean isSlim, boolean isLeft) {
        Hold hold = KnifeMoves.of(knife.id).inHand.resized(size);
        Matrix hand = Matrix.move(isSlim ? 0.5f : 1, -10, -2).times(Matrix.turnX(-90));
        Matrix toArm = new Matrix(isLeft ? 1 : -1, 0, 0, 0, 0, -1, 0, 0, 0, 0, 1, 0); // Mirrored for the left arm
        return arm.times(toArm).times(hand).times(inHand(hold));
    }

    static Matrix inHand(Hold hold) {
        Matrix frame = Matrix.turnX(90); // From the player to the axes that the game uses for the things they hold
        return hold.place(frame, frame.times(hold.position));
    }

    /** In front of the camera, held like a sword: with what the hand does. */
    static Matrix onScreen(KnifeMoves moves, int size, Matrix screen) {
        // Where the bones of the right arm bring an item, from the eyes of the player: larger, and turned by a few degrees
        Matrix hand = new Matrix(1.492f, -0.046f, -0.145f, 16.008f, 0.039f, 1.498f, -0.073f, -11.659f, 0.147f, 0.069f, 1.491f, -23.032f);
        Hold hold = moves.onScreen.resized(size);
        return hand.times(screen).times(hold.place(Matrix.IDENTITY, hold.position));
    }
}
