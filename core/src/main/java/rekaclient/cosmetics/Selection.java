package rekaclient.cosmetics;

import java.util.List;
import java.util.Random;

/** What the player has chosen. The text is the same as in the cosmetics.txt file of the Bedrock version. */
public final class Selection {
    public static final int USUAL_HAND_FOV = 70, SMALLEST_HAND_FOV = 50, LARGEST_HAND_FOV = 100;
    public static final int USUAL_KNIFE_SIZE = 100, SMALLEST_KNIFE_SIZE = 60, LARGEST_KNIFE_SIZE = 200;
    private static final String CODE_START = "REKA|", CODE_END = "|end";

    private final Item[] chosen = new Item[Slot.values().length];

    public boolean onEveryone;             // The other players wear the same things, on this screen only
    public boolean inspects = true;        // Sneaking shows the knife, or the key below
    public int inspectKey;                 // The number that Windows gives to it, or 0 to sneak instead
    public boolean holdsLikeCs = true;     // The arm of the player holds the knife like in CS2. Otherwise it is held like a sword
    public int handFov = USUAL_HAND_FOV;   // In degrees, from the top to the bottom
    public int knifeSize = USUAL_KNIFE_SIZE; // In percent
    public boolean titleScreen = true;     // Our own title screen
    public boolean fewerParticles;

    /** Null when nothing is chosen for this place. */
    public Item get(Slot slot) { return chosen[slot.ordinal()]; }
    public void set(Slot slot, Item item) { chosen[slot.ordinal()] = item; }

    public Selection copy() {
        Selection copy = new Selection();
        System.arraycopy(chosen, 0, copy.chosen, 0, chosen.length);
        copy.onEveryone = onEveryone;
        copy.inspects = inspects;
        copy.inspectKey = inspectKey;
        copy.knifeSize = knifeSize;
        copy.holdsLikeCs = holdsLikeCs;
        copy.handFov = handFov;
        copy.titleScreen = titleScreen;
        copy.fewerParticles = fewerParticles;
        return copy;
    }

    public boolean wearsSomething() {
        for (Slot slot : Slot.WORN) if (get(slot) != null) return true;
        return false;
    }

    /** Something of each kind, but only one thing on the back. */
    public void chooseRandomly(Random random) {
        Slot[] back = {Slot.WINGS, Slot.CAPE, Slot.BACK};
        Slot onBack = back[random.nextInt(back.length)];
        for (Slot slot : Slot.values()) {
            List<Item> items = Catalog.items(slot);
            Item item = slot.isBehind() && slot != onBack ? null : items.get(random.nextInt(items.size()));
            set(slot, item != null && Catalog.isOwnCape(item) && !Catalog.hasOwnCape() ? items.get(0) : item);
        }
    }

    public void clear() { java.util.Arrays.fill(chosen, null); }

    /** Unknown lines and names are ignored, so that an older version can read the file of a newer one. */
    public static Selection parse(String text) {
        Selection selection = new Selection();
        for (String line : text.split("\r?\n")) {
            int separator = line.indexOf(':');
            if (separator < 0) continue;
            String name = line.substring(0, separator), value = line.substring(separator + 1).trim();
            boolean isOn = value.equals("1");
            switch (name) {
                case "everyone": selection.onEveryone = isOn; break;
                case "inspect": selection.inspects = isOn; break;
                case "title_screen": selection.titleScreen = isOn; break;
                case "fewer_particles": selection.fewerParticles = isOn; break;
                case "hold": selection.holdsLikeCs = !value.equals("sword"); break;
                case "hand_fov": selection.handFov = number(value, SMALLEST_HAND_FOV, LARGEST_HAND_FOV, selection.handFov); break;
                case "knife_size": selection.knifeSize = number(value, SMALLEST_KNIFE_SIZE, LARGEST_KNIFE_SIZE, selection.knifeSize); break;
                case "inspect_key": selection.inspectKey = number(value, 0, 254, selection.inspectKey); break;
                default:
                    for (Slot slot : Slot.values()) {
                        if (!slot.id.equals(name) || value.isEmpty()) continue;
                        Item item = Catalog.find(slot, value);
                        if (item == null && slot == Slot.KNIFE) item = Catalog.items(slot).get(0); // One that does not exist any more
                        selection.set(slot, item);
                    }
            }
        }
        return selection;
    }

    private static int number(String text, int low, int high, int usual) {
        try {
            return Math.max(low, Math.min(high, Integer.parseInt(text)));
        } catch (NumberFormatException e) {
            return usual;
        }
    }

    public String toText() {
        StringBuilder text = new StringBuilder();
        for (Slot slot : Slot.values()) text.append(slot.id).append(':').append(get(slot) == null ? "" : get(slot).id).append('\n');
        text.append("everyone:").append(onEveryone ? 1 : 0).append("\ninspect:").append(inspects ? 1 : 0).append("\ntitle_screen:").append(titleScreen ? 1 : 0);
        text.append("\nfewer_particles:").append(fewerParticles ? 1 : 0).append("\nhold:").append(holdsLikeCs ? "cs2" : "sword").append("\nhand_fov:").append(handFov)
                .append("\ninspect_key:").append(inspectKey).append("\nknife_size:").append(knifeSize);
        return text.append('\n').toString();
    }

    /** One line that a player can send to a friend: what is worn, how the knife is held and its size. The launcher and the Bedrock version read it too. */
    public String toCode() {
        StringBuilder code = new StringBuilder(CODE_START);
        for (Slot slot : Slot.values()) if (get(slot) != null) code.append(slot.id).append(':').append(get(slot).id).append('|');
        if (get(Slot.KNIFE) != null) code.append("hold:").append(holdsLikeCs ? "cs2" : "sword").append("|knife_size:").append(knifeSize).append('|');
        return code.append(CODE_END, 1, CODE_END.length()).toString();
    }

    /** Puts on what a code says, and leaves the other settings alone. False when there is no code in this text. */
    public boolean wear(String text) {
        int start = text.indexOf(CODE_START), end = start < 0 ? -1 : text.indexOf(CODE_END, start);
        if (end < 0 || end - start > 1000) return false;
        Selection other = parse(text.substring(start + CODE_START.length() - 1, end).replace('|', '\n'));
        System.arraycopy(other.chosen, 0, chosen, 0, chosen.length);
        if (get(Slot.KNIFE) != null) {
            holdsLikeCs = other.holdsLikeCs;
            knifeSize = other.knifeSize;
        }
        return true;
    }
}
