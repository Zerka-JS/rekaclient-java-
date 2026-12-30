package rekaclient.cosmetics;

/** Something that the player can wear or hold. */
public final class Item {
    public final Slot slot;
    public final String id; // Written in the settings of the player: never change it
    public final String english, french;

    Item(Slot slot, String id, String english, String french) {
        this.slot = slot;
        this.id = id;
        this.english = english;
        this.french = french;
    }

    public String name(boolean isFrench) { return isFrench ? french : english; }
}
