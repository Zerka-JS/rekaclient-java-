package rekaclient.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.state.GameRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rekaclient.Reka;
import rekaclient.fabric.Filters;
import rekaclient.fabric.Glow;
import rekaclient.fabric.InGame;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
    @Shadow @Final private GameRenderState gameRenderState;
    @Shadow @Final private FeatureRenderDispatcher featureRenderDispatcher;
    @Shadow public abstract RenderTarget mainRenderTarget();

    @Inject(method = "update", at = @At("HEAD"))
    private void reka$beforePicture(DeltaTracker clock, CallbackInfo info) { InGame.frame(clock); }

    @Inject(method = "extract", at = @At("HEAD"))
    private void reka$look(DeltaTracker clock, boolean isWorldShown, CallbackInfo info) { InGame.look(); }

    @WrapMethod(method = "bobHurt")
    private void reka$calmHurt(CameraRenderState camera, PoseStack place, Operation<Void> original) {
        double usual = gameRenderState.optionsRenderState.damageTiltStrength;
        if (Reka.mods.calmHurt.isOn()) gameRenderState.optionsRenderState.damageTiltStrength = 0;
        original.call(camera, place);
        gameRenderState.optionsRenderState.damageTiltStrength = usual;
    }

    /** The hand still moves with the steps, the world does not. */
    @WrapOperation(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;bobView(Lnet/minecraft/client/renderer/state/level/CameraRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;)V"))
    private void reka$calmSteps(GameRenderer renderer, CameraRenderState camera, PoseStack place, Operation<Void> original) { if (!Reka.mods.calmBobbing.isOn()) original.call(renderer, camera, place); }

    @Inject(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;render3dHud(Lnet/minecraft/client/renderer/state/level/CameraRenderState;Lnet/minecraft/client/renderer/state/level/PlayerRenderState;Lnet/minecraft/client/renderer/state/OptionsRenderState;Z)V"))
    private void reka$afterWorld(CallbackInfo info) {
        Glow.draw(featureRenderDispatcher, mainRenderTarget(), mainRenderTarget().getDepthTextureView(), gameRenderState.levelRenderState.cameraRenderState.viewRotationMatrix, false);
        Filters.afterWorld(mainRenderTarget(), gameRenderState.levelRenderState.cameraRenderState.projectionMatrix);
    }
    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void reka$beforeWorld(CallbackInfo info) { Glow.begin(); }
    @Inject(method = "renderItemInHand", at = @At("TAIL"))
    private void reka$aroundHand(CameraRenderState camera, PlayerRenderState player, GpuTextureView depth, CallbackInfo info) {
        Glow.draw(featureRenderDispatcher, mainRenderTarget(), depth, camera.viewRotationMatrix, true);
    }

    /** Our menu has a blur of its own, which comes little by little. */
    @WrapMethod(method = "processBlurEffect")
    private void reka$soften(Operation<Void> original) {
        if (Filters.softens()) Filters.soften(mainRenderTarget());
        else original.call();
    }

    @Inject(method = "applyPostEffects", at = @At("TAIL"))
    private void reka$afterHand(CallbackInfo info) { Filters.afterHand(mainRenderTarget()); }
}
