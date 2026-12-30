package rekaclient.fabric;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.AddressMode;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;
import rekaclient.cosmetics.Image;
import rekaclient.cosmetics.Texture;
import rekaclient.draw.TextureStore;

/** Our pictures, on the graphics card. */
public final class Pictures extends TextureStore<Pictures.Sent> {
    public record Sent(Identifier id, TextureResources resources) {}

    static final Pictures ALL = new Pictures();
    private int next;

    private Pictures() {}

    private static NativeImage convert(Image image) {
        NativeImage result = new NativeImage(image.width, image.height, false);
        for (int y = 0; y < image.height; y++) for (int x = 0; x < image.width; x++) result.setPixel(x, y, image.pixels[y * image.width + x]);
        return result;
    }

    @Override protected Sent create(Texture texture) {
        Identifier id = Identifier.fromNamespaceAndPath("rekaclient", "picture/" + next++);
        AddressMode edges = texture.isSmooth ? AddressMode.CLAMP_TO_EDGE : AddressMode.REPEAT;
        FilterMode filter = texture.isSmooth ? FilterMode.LINEAR : FilterMode.NEAREST;
        try (NativeImage image = convert(texture.image())) {
            TextureResources resources = TextureResources.from2dImage(id::toString, image, RenderSystem.getSamplerCache().getSampler(edges, edges, filter, filter, false));
            Minecraft.getInstance().getTextureManager().registerProvider(id, new ExternalTextureProvider(resources));
            return new Sent(id, resources);
        }
    }

    @Override protected void update(Sent sent, Texture texture) {
        try (NativeImage image = convert(texture.image())) {
            image.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), sent.resources.texture());
        }
    }

    @Override protected void free(Sent sent) {
        Minecraft.getInstance().getTextureManager().release(sent.id);
        sent.resources.close();
    }
}
