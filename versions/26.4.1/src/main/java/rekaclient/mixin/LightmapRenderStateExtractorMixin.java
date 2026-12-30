package rekaclient.mixin;

import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rekaclient.Reka;

@Mixin(LightmapRenderStateExtractor.class)
abstract class LightmapRenderStateExtractorMixin {
    @Inject(method = "extract", at = @At("TAIL"))
    private void reka$light(LightmapRenderState state, float ticks, CallbackInfo info) {
        float share = Reka.mods.fullbright.share();
        if (!state.needsUpdate || share <= 0) return;
        state.ambientColor = new Vector3f(state.ambientColor).lerp(new Vector3f(1), share);
        state.darknessEffectScale *= 1 - share;
        state.bossOverlayWorldDarkening *= 1 - share;
    }
}
