package rekaclient.mixin;

import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.feature.CapeFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rekaclient.legacy.Wardrobe;

@Mixin(CapeFeatureRenderer.class)
abstract class CapeFeatureRendererMixin {
    @Inject(method = "method_4177", at = @At("HEAD"), cancellable = true)
    private void reka$hide(AbstractClientPlayerEntity player, float step, float stepSize, float ticks, float age, float headYaw, float headPitch, float scale, CallbackInfo info) { if (Wardrobe.hidesCape(player)) info.cancel(); }
}
