package rekaclient.cosmetics;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Everything that the player can wear or hold: the same list as in the Bedrock version. */
public final class Catalog {
    private static final Map<Slot, List<Item>> ITEMS = new EnumMap<>(Slot.class);
    private static final Map<Slot, String[]> NAMES = new EnumMap<>(Slot.class);
    private static final Map<Item, Model> MODELS = new ConcurrentHashMap<>();

    static {
        Map<String, Slot> slots = new HashMap<>();
        for (Slot slot : Slot.values()) {
            slots.put(slot.id, slot);
            ITEMS.put(slot, new ArrayList<Item>());
        }
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(open("cosmetics/catalog.tsv"), StandardCharsets.UTF_8))) {
            Slot slot = null;
            for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                if (line.startsWith("#")) continue;
                String[] parts = line.split("\t");
                if (parts[0].equals("slot")) NAMES.put(slot = slots.get(parts[1]), new String[]{parts[2], parts[3]});
                else ITEMS.get(slot).add(new Item(slot, parts[1], parts[2], parts[3]));
            }
        } catch (IOException e) {
            throw new IllegalStateException("The list of cosmetics cannot be read", e);
        }
    }

    private Catalog() {}

    public static List<Item> items(Slot slot) { return Collections.unmodifiableList(ITEMS.get(slot)); }
    public static String name(Slot slot, boolean isFrench) { return NAMES.get(slot)[isFrench ? 1 : 0]; }

    /** Null when nothing has this name. */
    public static Item find(Slot slot, String id) {
        for (Item item : ITEMS.get(slot)) if (item.id.equals(id)) return item;
        return null;
    }

    /** The model of something worn. The knives have their own class. */
    public static Model model(Item item) {
        Model known = MODELS.get(item);
        if (known != null) return known;
        Model model = Model.read("cosmetics/" + item.slot.id + "/" + item.id + ".bin");
        Model before = MODELS.putIfAbsent(item, model);
        return before != null ? before : model;
    }

    static InputStream open(String name) throws IOException {
        InputStream stream = Catalog.class.getResourceAsStream("/assets/rekaclient/" + name);
        if (stream == null) throw new IOException("Missing file: " + name);
        return stream;
    }
}
