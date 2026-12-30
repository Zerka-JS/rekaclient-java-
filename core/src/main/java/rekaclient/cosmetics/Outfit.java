package rekaclient.cosmetics;

import java.util.HashMap;
import java.util.Map;

/** Everything that the players wear. The time of each one goes on faster while they run or glide, so that their wings beat faster. */
public final class Outfit {
    private static final class Clock {
        double last, lively;
    }

    private final Map<Integer, Clock> clocks = new HashMap<>();
    private double lastSweep;

    /**
     * Draws what a player wears, in the axes of the player's model of the game. The player can be drawn more than once in a picture:
     * their time only goes on once.
     */
    public void draw(Selection chosen, int player, double time, boolean isSprinting, boolean isGliding, boolean hasElytra, Model.Worn worn, Painter painter) {
        Clock clock = clocks.get(player);
        if (clock == null) {
            clocks.put(player, clock = new Clock());
            clock.last = clock.lively = time;
        }
        clock.lively += Math.max(0, Math.min(1, time - clock.last)) * (isGliding ? 2.2 : isSprinting ? 1.6 : 1);
        clock.last = time;
        double lively = clock.lively;

        for (Slot slot : Slot.WORN) {
            Item item = chosen.get(slot);
            if (item == null || hasElytra && (slot == Slot.WINGS || slot == Slot.CAPE)) continue; // The elytra takes their place
            Model model = Catalog.model(item);
            painter.draw(model.texture, model.glows, false, out -> model.drawWorn(model.liveliness > 0 ? lively : time, worn, out));
        }

        if (time - lastSweep < 60) return;
        lastSweep = time;
        clocks.values().removeIf(old -> time - old.last > 60);
    }
}
