package rekaclient.mixin;

import net.minecraft.client.renderer.LevelRenderer;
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

    @Inject(method = "submitBlockOutline", at = @At("HEAD"), cancellable = true)
    private void reka$drawOwnOutline(CallbackInfo info) { if (Reka.mods.blockOutline.isOn()) info.cancel(); }
}
