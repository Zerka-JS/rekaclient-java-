package rekaclient.mixin;

import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.dimension.DimensionType;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import rekaclient.Reka;
import rekaclient.cosmetics.Colors;

@Mixin(LevelExtractor.class)
abstract class LevelExtractorMixin {
    @Shadow @Final private LevelRenderState levelRenderState;

    @Unique private static Vector4f reka$mix(float red, float green, float blue, float alpha, int color, float share) {
        return new Vector4f(red, green, blue, alpha).lerp(new Vector4f(Colors.red(color) / 255f, Colors.green(color) / 255f, Colors.blue(color) / 255f, alpha), share);
    }

    /** The purple sky. */
    @Inject(method = "extract", at = @At("TAIL"))
    private void reka$paintSky(DeltaTracker clock, Camera camera, float ticks, CallbackInfo info) {
        var mood = Reka.mods.mood;
        var sky = levelRenderState.skyRenderState;
        float share = mood.skyShare();
        if (share <= 0 || sky.skybox != DimensionType.Skybox.OVERWORLD) return;
        Vector4f color = reka$mix(sky.skyColor.x(), sky.skyColor.y(), sky.skyColor.z(), 1, mood.sky(), share);
        sky.skyColor = new Vector3f(color.x, color.y, color.z);
        var sunset = sky.sunriseAndSunsetColor;
        sky.sunriseAndSunsetColor = reka$mix(sunset.x(), sunset.y(), sunset.z(), sunset.w() * (1 - 0.3f * share), mood.sunset(), share * 0.8f);
        sky.starBrightness = mood.stars(sky.starBrightness);
        int clouds = levelRenderState.cloudColor;
        levelRenderState.cloudColor = Colors.mix(clouds, mood.clouds() & 0xffffff | clouds & 0xff000000, share);
    }

    /** Those who were just eliminated are drawn as pieces. */
    @Inject(method = "isEntityVisible", at = @At("HEAD"), cancellable = true)
    private void reka$hideFallen(Entity entity, Frustum frustum, double x, double y, double z, float ticks, long fade, CallbackInfoReturnable<Boolean> info) {
        if (Reka.mods.animations.hides(entity.getId())) info.setReturnValue(false);
    }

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
