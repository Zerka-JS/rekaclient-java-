package rekaclient.mixin;

import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rekaclient.Reka;
import rekaclient.cosmetics.Colors;

@Mixin(LightmapRenderStateExtractor.class)
abstract class LightmapRenderStateExtractorMixin {
    @Inject(method = "extract", at = @At("TAIL"))
    private void reka$light(LightmapRenderState state, float ticks, CallbackInfo info) {
        if (!state.needsUpdate) return;
        float share = Reka.mods.fullbright.share();
        if (share > 0) reka$fill(state, share);
        if (Reka.mods.mood.isDark()) reka$darken(state);
    }

    @Unique private static void reka$fill(LightmapRenderState state, float share) {
        state.ambientColor = new Vector3f(state.ambientColor).lerp(new Vector3f(1), share);
        state.darknessEffectScale *= 1 - share;
        state.bossOverlayWorldDarkening *= 1 - share;
    }

    /** The brightness of the settings would give back a part of the light. */
    @Unique private static void reka$darken(LightmapRenderState state) {
        float all = Reka.mods.mood.light(1), sky = Reka.mods.mood.light(state.skyFactor);
        int tint = Reka.mods.mood.light(-1);
        Vector3f color = new Vector3f(Colors.red(tint) / 255f, Colors.green(tint) / 255f, Colors.blue(tint) / 255f).div(all);
        state.brightness *= sky;
        state.skyLightColor = new Vector3f(state.skyLightColor).mul(color).mul(sky);
        state.ambientColor = new Vector3f(state.ambientColor).mul(color).mul(sky);
        state.blockFactor *= all;
    }
}
