package rekaclient.cosmetics;

/** Draws in the game. The shape may be asked for a little later, during the same frame. */
public interface Painter {
    interface Shape {
        void emit(Vertices out);
    }

    /** The glint of an enchanted sword can cover it. */
    void draw(Texture texture, boolean glows, boolean canGlint, Shape shape);
}
