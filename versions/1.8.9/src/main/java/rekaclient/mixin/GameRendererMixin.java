package rekaclient.mixin;

import rekaclient.legacy.Look;
import rekaclient.mods.Camera;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.GlStateManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VisibleRegion;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.source.BiomeSource;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rekaclient.Reka;
import rekaclient.cosmetics.Colors;
import rekaclient.legacy.Filters;
import rekaclient.legacy.InGame;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
    @Shadow @Final private MinecraftClient client;
    @Shadow private boolean renderingPanorama;
    @Shadow @Final private int[] field_0_4244;
    @Shadow private float field_0_4253;
    @Shadow private float field_0_4254;
    @Shadow private float field_0_4255;

    @Inject(method = "method_3192", at = @At("HEAD"))
    private void reka$beforePicture(float ticks, long time, CallbackInfo info) { InGame.frame(ticks); }

    /** The game gives the vertical upwards, and Rekaclient wants it as the mouse does. */
    @WrapOperation(method = "method_3192", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayerEntity;method_5872(FF)V"))
    private void reka$turn(ClientPlayerEntity player, float x, float y, Operation<Void> original) {
        double[] turn = Reka.mouse(x, -y, client.options.field_1826);
        original.call(player, (float) turn[0], (float) -turn[1]);
    }

    // ---------- The camera

    @ModifyReturnValue(method = "getFov", at = @At("RETURN"))
    private float reka$changeFov(float fov, float ticks, boolean isWorld) { return renderingPanorama || !isWorld ? fov : Camera.fov(client.options.field_1826, fov); }
    @ModifyConstant(method = "getFov", constant = @Constant(floatValue = 70, ordinal = 0))
    private float reka$changeHandFov(float fov) {
        fov = Reka.mods.fov.hand(fov);
        return Reka.mods.viewModel.isOn() ? Reka.mods.viewModel.fov.value : fov;
    }

    @WrapMethod(method = "bobViewWhenHurt")
    private void reka$calmHurt(float ticks, Operation<Void> original) {
        Entity camera = client.getCameraEntity();
        if (!Reka.mods.calmHurt.isOn() || camera instanceof LivingEntity && ((LivingEntity) camera).getHealth() <= 0) original.call(ticks);
    }
    /** The hand still moves with the steps, the world does not. */
    @WrapOperation(method = "method_3185", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/GameRenderer;bobView(F)V"))
    private void reka$calmSteps(GameRenderer renderer, float ticks, Operation<Void> original) { if (!Reka.mods.calmBobbing.isOn()) original.call(renderer, ticks); }

    @WrapMethod(method = "method_3197")
    private void reka$look(float ticks, Operation<Void> original) {
        if (Reka.mods.upsideDown.isOn()) GlStateManager.method_4445(180, 0, 0, 1);
        Look.with(client.getCameraEntity(), () -> original.call(ticks));
    }
    @WrapOperation(method = "renderWorldInternal", at = @At(value = "INVOKE", target = "Lnet/minecraft/class_295;method_1373(Lnet/minecraft/entity/player/PlayerEntity;Z)V"))
    private void reka$lookParticles(PlayerEntity player, boolean isFront, Operation<Void> original) { Look.with(player, () -> original.call(player, isFront)); }
    @WrapOperation(method = "renderWorldInternal", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/WorldRenderer;method_3273(Lnet/minecraft/entity/Entity;DLnet/minecraft/client/render/VisibleRegion;IZ)V"))
    private void reka$lookBlocks(WorldRenderer renderer, Entity camera, double ticks, VisibleRegion region, int number, boolean isGhost, Operation<Void> original) {
        Look.with(camera, () -> original.call(renderer, camera, ticks, region, number, isGhost));
    }

    // ---------- The picture

    @Inject(method = "renderWorldInternal", at = @At(value = "INVOKE", ordinal = 1, target = "Lnet/minecraft/client/GlStateManager;clear(I)V"))
    private void reka$afterWorld(int part, float ticks, long time, CallbackInfo info) { InGame.afterWorld(ticks); }
    @Inject(method = "renderWorld", at = @At("TAIL"))
    private void reka$afterHand(CallbackInfo info) { Filters.afterHand(); }

    @Inject(method = "method_0_3370", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/texture/NativeImageBackedTexture;upload()V"))
    private void reka$light(CallbackInfo info) {
        float share = Reka.mods.fullbright.share();
        for (int i = 0; share > 0 && i < field_0_4244.length; i++) field_0_4244[i] = Colors.mix(field_0_4244[i], -1, share);
        if (Reka.mods.mood.isDark()) for (int i = 0; i < field_0_4244.length; i++) field_0_4244[i] = Reka.mods.mood.light(field_0_4244[i]);
    }

    @Inject(method = "method_0_3374", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/GlStateManager;method_4449(FFFF)V"))
    private void reka$colorFog(CallbackInfo info) {
        if (!Reka.mods.fog.isOn()) return;
        int color = Reka.mods.fog.color.get();
        float share = Colors.alpha(color) / 255f;
        field_0_4253 += (Colors.red(color) / 255f - field_0_4253) * share;
        field_0_4254 += (Colors.green(color) / 255f - field_0_4254) * share;
        field_0_4255 += (Colors.blue(color) / 255f - field_0_4255) * share;
    }

    // ---------- What the player does not want to see

    @WrapOperation(method = "renderWorldInternal", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/WorldRenderer;renderLayer(Lnet/minecraft/client/render/RenderLayer;DILnet/minecraft/entity/Entity;)I"))
    private int reka$drawBlocks(WorldRenderer renderer, RenderLayer layer, double ticks, int part, Entity camera, Operation<Integer> original) {
        return Reka.mods.rendering.shows(Reka.mods.rendering.terrain) ? original.call(renderer, layer, ticks, part, camera) : 0;
    }
    @WrapOperation(method = "renderWorldInternal", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/WorldRenderer;renderSky(FI)V"))
    private void reka$drawSky(WorldRenderer renderer, float ticks, int part, Operation<Void> original) { if (Reka.mods.rendering.shows(Reka.mods.rendering.sky)) original.call(renderer, ticks, part); }
    @WrapMethod(method = "method_3206")
    private void reka$drawClouds(WorldRenderer renderer, float ticks, int part, Operation<Void> original) { if (Reka.mods.rendering.shows(Reka.mods.rendering.sky)) original.call(renderer, ticks, part); }
    @WrapOperation(method = "renderWorldInternal", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/particle/ParticleManager;method_3060(Lnet/minecraft/entity/Entity;F)V"))
    private void reka$drawLitParticles(ParticleManager particles, Entity camera, float ticks, Operation<Void> original) { if (Reka.mods.rendering.shows(Reka.mods.rendering.particles)) original.call(particles, camera, ticks); }
    @WrapOperation(method = "renderWorldInternal", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/particle/ParticleManager;method_3049(Lnet/minecraft/entity/Entity;F)V"))
    private void reka$drawParticles(ParticleManager particles, Entity camera, float ticks, Operation<Void> original) { if (Reka.mods.rendering.shows(Reka.mods.rendering.particles)) original.call(particles, camera, ticks); }
    @WrapMethod(method = "renderWeather")
    private void reka$drawWeather(float ticks, Operation<Void> original) { if (Reka.mods.rendering.shows(Reka.mods.rendering.weather)) original.call(ticks); }

    /** Rain and snow, where the player wants them. */
    @WrapOperation(method = "renderWeather", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/biome/Biome;method_0_538()Z"))
    private boolean reka$hasWeather(Biome biome, Operation<Boolean> original) { return Reka.mods.weather.isOn() || original.call(biome); }
    @WrapOperation(method = "renderWeather", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/biome/source/BiomeSource;method_0_567(FI)F"))
    private float reka$chooseWeather(BiomeSource biomes, float warmth, int height, Operation<Float> original) {
        return Reka.mods.weather.isOn() ? Reka.mods.weather.isSnow.isOn ? 0 : 1 : original.call(biomes, warmth, height);
    }
}
