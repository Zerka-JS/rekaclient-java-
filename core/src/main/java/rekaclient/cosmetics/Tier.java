package rekaclient.cosmetics;

/** What the sword is made of: a part of the knife always keeps this color, to know which sword it is. */
public enum Tier {
    WOODEN(0xa87b45), STONE(0x9a9a9a), COPPER(0xe08a5b), IRON(0xdfe3e8), GOLDEN(0xf7d047), DIAMOND(0x4fe3d8), NETHERITE(0x5a5058);

    final int color;

    Tier(int color) { this.color = Colors.hex(color); }

    /** From the name of the item in the game. Null when it is not a sword that we know. */
    public static Tier ofSword(String item) {
        String name = item.substring(item.indexOf(':') + 1);
        for (Tier tier : values()) if (name.equals(tier.name().toLowerCase(java.util.Locale.ROOT) + "_sword")) return tier;
        return null;
    }
}
