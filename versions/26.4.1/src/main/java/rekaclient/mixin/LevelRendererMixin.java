package rekaclient.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rekaclient.Reka;
import rekaclient.fabric.InGame;

@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
    @Shadow private LevelRenderer.FinalizedGizmos finalizedGizmos;

    @Inject(method = "finalizeGizmoCollection", at = @At("TAIL"))
    private void reka$drawInWorld(CallbackInfo info) { InGame.drawWorld(finalizedGizmos.standardPrimitives(), finalizedGizmos.alwaysOnTopPrimitives()); }

    @Inject(method = "submitEntities", at = @At("TAIL"))
    private void reka$drawFallen(PoseStack place, LevelRenderState state, SubmitNodeCollector out, CallbackInfo info) { InGame.drawFallen(place, state.cameraRenderState.pos, out); }

    @Inject(method = "submitBlockOutline", at = @At("HEAD"), cancellable = true)
    private void reka$drawOwnOutline(CallbackInfo info) { if (Reka.mods.blockOutline.isOn()) info.cancel(); }
}
