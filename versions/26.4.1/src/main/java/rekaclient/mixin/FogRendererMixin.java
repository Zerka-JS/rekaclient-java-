package rekaclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import rekaclient.Reka;
import rekaclient.cosmetics.Colors;

@Mixin(FogRenderer.class)
abstract class FogRendererMixin {
    @ModifyReturnValue(method = "setupFog", at = @At("RETURN"))
    private FogData reka$color(FogData fog) {
        if (!Reka.mods.fog.isOn()) return fog;
        int color = Reka.mods.fog.color.get();
        fog.color.lerp(new Vector4f(Colors.red(color) / 255f, Colors.green(color) / 255f, Colors.blue(color) / 255f, 1), Colors.alpha(color) / 255f);
        return fog;
    }
}
