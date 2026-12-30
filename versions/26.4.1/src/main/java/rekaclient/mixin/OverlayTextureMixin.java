package rekaclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import rekaclient.fabric.Tints;

@Mixin(OverlayTexture.class)
abstract class OverlayTextureMixin {
    @ModifyReturnValue(method = "getTextureView", at = @At("RETURN"))
    private GpuTextureView reka$color(GpuTextureView usual) { return Tints.hurtView(usual); }
}
