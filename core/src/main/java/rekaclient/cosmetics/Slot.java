package rekaclient.cosmetics;

/** The places where something can be chosen, in the order of the menu. */
public enum Slot {
    KNIFE, FINISH, WINGS, ORBIT, HAT, FACE, CAPE, BACK, AURA, COMPANION;

    /** What is on the player, and not in their hand. */
    public static final Slot[] WORN = {WINGS, ORBIT, HAT, FACE, CAPE, BACK, AURA, COMPANION};

    public final String id = name().toLowerCase(java.util.Locale.ROOT);

    /** Seen from behind. */
    public boolean isBehind() { return this == WINGS || this == CAPE || this == BACK; }
    public boolean isInHand() { return this == KNIFE || this == FINISH; }
}
