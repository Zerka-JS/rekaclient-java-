package rekaclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.client.renderer.fog.environment.AtmosphericFogEnvironment;
import net.minecraft.client.renderer.fog.environment.FogEnvironment;
import net.minecraft.world.level.dimension.DimensionType;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import rekaclient.Reka;
import rekaclient.cosmetics.Colors;

@Mixin(FogRenderer.class)
abstract class FogRendererMixin {
    /** Where the purple sky meets the ground. Under water, or in the Nether, nothing changes. */
    @WrapOperation(method = "computeFogColor", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/fog/environment/FogEnvironment;getBaseColor(Lnet/minecraft/client/multiplayer/ClientLevel;Lnet/minecraft/client/Camera;IF)Lorg/joml/Vector3fc;"))
    private Vector3fc reka$horizon(FogEnvironment environment, ClientLevel level, Camera camera, int distance, float ticks, Operation<Vector3fc> original) {
        Vector3fc usual = original.call(environment, level, camera, distance, ticks);
        float share = Reka.mods.mood.skyShare();
        if (share <= 0 || !(environment instanceof AtmosphericFogEnvironment) || level.dimensionType().skybox() != DimensionType.Skybox.OVERWORLD) return usual;
        int color = Reka.mods.mood.horizon();
        return new Vector3f(usual).lerp(new Vector3f(Colors.red(color) / 255f, Colors.green(color) / 255f, Colors.blue(color) / 255f), share);
    }

    @ModifyReturnValue(method = "setupFog", at = @At("RETURN"))
    private FogData reka$color(FogData fog) {
        if (!Reka.mods.fog.isOn()) return fog;
        int color = Reka.mods.fog.color.get();
        fog.color.lerp(new Vector4f(Colors.red(color) / 255f, Colors.green(color) / 255f, Colors.blue(color) / 255f, 1), Colors.alpha(color) / 255f);
        return fog;
    }
}
