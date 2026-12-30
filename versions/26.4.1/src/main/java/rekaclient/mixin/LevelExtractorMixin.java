package rekaclient.mixin;

import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rekaclient.Reka;

@Mixin(LevelExtractor.class)
abstract class LevelExtractorMixin {
    @Shadow @Final private LevelRenderState levelRenderState;

    /** What the player does not want to see. */
    @Inject(method = "extract", at = @At("TAIL"))
    private void reka$leaveOut(DeltaTracker clock, Camera camera, float ticks, CallbackInfo info) {
        var mod = Reka.mods.rendering;
        if (!mod.isOn()) return;
        if (!mod.shows(mod.entities)) levelRenderState.entityRenderStates.clear();
        if (!mod.shows(mod.blockEntities)) levelRenderState.blockEntityRenderStates.clear();
        if (!mod.shows(mod.particles)) levelRenderState.particlesRenderState.reset();
        if (!mod.shows(mod.weather)) levelRenderState.weatherRenderState.reset();
        if (!mod.shows(mod.sky)) {
            levelRenderState.skyRenderState.reset();
            levelRenderState.cloudColor = 0;
        }
    }
}
