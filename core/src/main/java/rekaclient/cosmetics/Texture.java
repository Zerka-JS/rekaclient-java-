package rekaclient.cosmetics;

/** A picture for the graphics card. The part that knows the version of the game sends it there when it is first needed. */
public final class Texture {
    /** The skin of the player: the game has it already. */
    public static final Texture SKIN = new Texture(new Image(64, 64), false);

    public final boolean isSmooth; // Large pixels stay sharp when it is false
    private Image image;
    private int version;

    /** Free for the part that knows the version of the game. */
    public Object handle;
    public int sentVersion = -1;

    public Texture(Image image, boolean isSmooth) {
        this.image = image;
        this.isSmooth = isSmooth;
    }

    public Image image() { return image; }
    public int version() { return version; }

    /** The size must stay the same. */
    public void change(Image image) {
        this.image = image;
        version++;
    }
}
