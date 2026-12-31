package rekaclient.cosmetics;

/** Draws in the game. The shape may be asked for a little later, during the same frame. */
public interface Painter {
    interface Shape {
        void emit(Vertices out);
    }

    /** Corners that have their own colors, four by four. */
    interface Paint {
        interface Corners {
            void add(float x, float y, float z, float u, float v, int color);
        }

        void emit(Corners out);
    }

    /** The glint of an enchanted sword can cover it. */
    void draw(Texture texture, boolean glows, boolean canGlint, Shape shape);

    /** With a picture of the game, in the light of the world. Without one (null), it is only light: the darkness does not reach it. What is solid hides what is behind it. */
    default void paint(Object picture, boolean isSolid, Paint shape) {}
}
