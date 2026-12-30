package rekaclient.cosmetics;

/** Receives the corners of the shapes, four by four. */
public interface Vertices {
    void add(float x, float y, float z, float u, float v, float normalX, float normalY, float normalZ);
}
