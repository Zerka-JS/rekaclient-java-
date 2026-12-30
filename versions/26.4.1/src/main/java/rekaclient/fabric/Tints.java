package rekaclient.fabric;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import net.minecraft.resources.Identifier;
import rekaclient.Reka;
import rekaclient.cosmetics.Colors;
import rekaclient.mods.Scenery;

/** The colors that the game keeps in small pictures: the one of a hit, and the light of the enchantments. */
public final class Tints {
    private static final Identifier[] GLINTS = {ItemFeatureRenderer.ENCHANTED_GLINT_ITEM, ItemFeatureRenderer.ENCHANTED_GLINT_ARMOR};
    private static final NativeImage[] USUAL = new NativeImage[GLINTS.length];
    private static final int NONE = 0;
    private static int hurt = NONE, glint = NONE;

    private Tints() {}

    /** The game loads its own pictures again with F3+T or another pack. */
    static void forget() {
        glint = NONE;
        for (int i = 0; i < USUAL.length; i++) {
            if (USUAL[i] != null) USUAL[i].close();
            USUAL[i] = null;
        }
    }

    private static int wanted(Scenery.Tint mod) { return mod.isOn() ? mod.color.get() | 1 : NONE; }

    static void update() {
        int color = wanted(Reka.mods.hurt);
        if (color != hurt) changeHurt(hurt = color);
        color = wanted(Reka.mods.glint);
        if (color != glint) changeGlint(glint = color);
    }

    private static GpuTextureView hurtView; // Ours: the game cannot change its own one after the start

    /** Instead of the picture of the game, while the mod is on. */
    public static GpuTextureView hurtView(GpuTextureView usual) { return hurt == NONE || hurtView == null ? usual : hurtView; }

    private static void changeHurt(int color) {
        if (color == NONE) return;
        var device = RenderSystem.getDevice();
        if (hurtView == null) hurtView = device.createTextureView(device.createTexture("rekaclient hurt", GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, GpuFormat.RGBA8_UNORM, 16, 16, 1, 1));
        int mixed = 255 - Colors.alpha(color) << 24 | color & 0xffffff; // The game wants how much of the entity stays
        try (NativeImage image = new NativeImage(16, 16, false)) {
            for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) image.setPixel(x, y, y < 8 ? mixed : (int) ((1 - x / 15f * 0.75f) * 255) << 24 | 0xffffff);
            image.writeToGpuTexture(device.createCommandEncoder(), hurtView.texture());
        }
    }

    private static void changeGlint(int color) {
        for (int i = 0; i < GLINTS.length; i++) {
            if (USUAL[i] == null) {
                try (var in = Minecraft.getInstance().getResourceManager().open(GLINTS[i])) {
                    USUAL[i] = NativeImage.read(in);
                } catch (IOException e) {
                    continue;
                }
            }
            NativeImage usual = USUAL[i];
            float opacity = Colors.alpha(color) / 255f;
            try (NativeImage image = new NativeImage(usual.getWidth(), usual.getHeight(), false)) {
                for (int y = 0; y < usual.getHeight(); y++) for (int x = 0; x < usual.getWidth(); x++) {
                    int pixel = usual.getPixel(x, y);
                    if (color != NONE) {
                        float light = Math.max(Colors.red(pixel), Math.max(Colors.green(pixel), Colors.blue(pixel))) * opacity;
                        pixel = Colors.of(Colors.alpha(pixel), channel(light, Colors.red(color)), channel(light, Colors.green(color)), channel(light, Colors.blue(color)));
                    }
                    image.setPixel(x, y, pixel);
                }
                image.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), Minecraft.getInstance().getTextureManager().getTexture(GLINTS[i]).textureView().texture());
            }
        }
    }

    /** The game adds the square of this color. */
    private static int channel(float light, int color) { return Math.min(255, Math.round(light * (float) Math.sqrt(color / 255f))); }
}
