package rekaclient.legacy;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import rekaclient.cosmetics.Image;
import rekaclient.cosmetics.Texture;
import rekaclient.draw.TextureStore;

/** Our pictures, on the graphics card, with the number that it gives them. */
public final class Pictures extends TextureStore<Integer> {
    static final Pictures ALL = new Pictures();

    private IntBuffer pixels = ByteBuffer.allocateDirect(0).order(ByteOrder.nativeOrder()).asIntBuffer();

    private Pictures() {}

    private void send(int id, Image image, boolean isNew) {
        if (pixels.capacity() < image.pixels.length) pixels = ByteBuffer.allocateDirect(image.pixels.length * 4).order(ByteOrder.nativeOrder()).asIntBuffer();
        pixels.clear();
        pixels.put(image.pixels, 0, image.width * image.height).flip();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, id);
        if (isNew) GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, image.width, image.height, 0, GL12.GL_BGRA, GL12.GL_UNSIGNED_INT_8_8_8_8_REV, pixels);
        else GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, image.width, image.height, GL12.GL_BGRA, GL12.GL_UNSIGNED_INT_8_8_8_8_REV, pixels);
    }

    @Override protected Integer create(Texture texture) {
        int id = GL11.glGenTextures(), before = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        send(id, texture.image(), true);
        int filter = texture.isSmooth ? GL11.GL_LINEAR : GL11.GL_NEAREST, edges = texture.isSmooth ? GL12.GL_CLAMP_TO_EDGE : GL11.GL_REPEAT;
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, filter);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, filter);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, edges);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, edges);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, before);
        return id;
    }

    @Override protected void update(Integer id, Texture texture) {
        int before = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        send(id, texture.image(), false);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, before);
    }

    @Override protected void free(Integer id) { GL11.glDeleteTextures(id); }
}
