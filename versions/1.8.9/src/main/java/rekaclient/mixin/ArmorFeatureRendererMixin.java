package rekaclient.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.render.entity.feature.ArmorFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import rekaclient.cosmetics.Colors;
import rekaclient.legacy.Interface;

@Mixin(ArmorFeatureRenderer.class)
abstract class ArmorFeatureRendererMixin {
    @WrapOperation(method = "method_4171", at = @At(value = "INVOKE", ordinal = 1, target = "Lnet/minecraft/client/GlStateManager;setShaderColor(FFFF)V"))
    private void reka$colorGlint(float red, float green, float blue, float alpha, Operation<Void> original) {
        int color = Interface.glint(0);
        if (color == 0) original.call(red, green, blue, alpha);
        else original.call(Colors.red(color) / 255f * 0.76f, Colors.green(color) / 255f * 0.76f, Colors.blue(color) / 255f * 0.76f, alpha);
    }
}
