package rekaclient.mixin;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rekaclient.fabric.InGame;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
    @Inject(method = "update", at = @At("HEAD"))
    private void reka$beforePicture(DeltaTracker clock, CallbackInfo info) { InGame.frame(clock); }

    @Inject(method = "extract", at = @At("HEAD"))
    private void reka$look(DeltaTracker clock, boolean isWorldShown, CallbackInfo info) { InGame.look(); }
}
