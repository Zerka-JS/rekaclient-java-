package rekaclient.cosmetics;

import java.util.List;
import java.util.Random;

/** What the player has chosen. The text is the same as in the cosmetics.txt file of the Bedrock version. */
public final class Selection {
    public static final int USUAL_HAND_FOV = 70, SMALLEST_HAND_FOV = 50, LARGEST_HAND_FOV = 100;

    private final Item[] chosen = new Item[Slot.values().length];

    public boolean onEveryone;             // The other players wear the same things, on this screen only
    public boolean inspects = true;        // Sneaking shows the knife
    public boolean holdsLikeCs = true;     // The arm of the player holds the knife like in CS2. Otherwise it is held like a sword
    public int handFov = USUAL_HAND_FOV;   // In degrees, from the top to the bottom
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
            set(slot, slot.isBehind() && slot != onBack ? null : items.get(random.nextInt(items.size())));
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
                case "hand_fov":
                    try {
                        selection.handFov = Math.max(SMALLEST_HAND_FOV, Math.min(LARGEST_HAND_FOV, Integer.parseInt(value)));
                    } catch (NumberFormatException ignored) { /* Keeps the usual one */ }
                    break;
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

    public String toText() {
        StringBuilder text = new StringBuilder();
        for (Slot slot : Slot.values()) text.append(slot.id).append(':').append(get(slot) == null ? "" : get(slot).id).append('\n');
        text.append("everyone:").append(onEveryone ? 1 : 0).append("\ninspect:").append(inspects ? 1 : 0).append("\ntitle_screen:").append(titleScreen ? 1 : 0);
        text.append("\nfewer_particles:").append(fewerParticles ? 1 : 0).append("\nhold:").append(holdsLikeCs ? "cs2" : "sword").append("\nhand_fov:").append(handFov);
        return text.append('\n').toString();
    }
}
