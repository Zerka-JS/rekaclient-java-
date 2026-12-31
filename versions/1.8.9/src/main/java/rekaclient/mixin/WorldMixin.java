package rekaclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.dimension.Dimension;
import net.minecraft.world.level.LevelProperties;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import rekaclient.Reka;
import rekaclient.cosmetics.Colors;

@Mixin(World.class)
abstract class WorldMixin {
    @Shadow protected float rainGradient;
    @Shadow protected float thunderGradient;
    @Shadow @Final public Dimension dimension;

    @Unique private boolean reka$isChanged() { return (Object) this instanceof ClientWorld && Reka.mods != null && Reka.mods.weather.isOn() && dimension.method_0_1488() == 0; }

    @ModifyReturnValue(method = "getRainGradient", at = @At("RETURN"))
    private float reka$rain(float usual) { return reka$isChanged() ? Reka.mods.weather.rain.value : usual; }
    @ModifyReturnValue(method = "getThunderGradient", at = @At("RETURN"))
    private float reka$thunder(float usual) { return reka$isChanged() ? Reka.mods.weather.thunder.value * Reka.mods.weather.rain.value : usual; }

    // ---------- The purple sky

    @Unique private Vec3d reka$paint(Vec3d usual, int color) {
        float share = Reka.mods.mood.skyShare();
        if (share <= 0) return usual;
        return new Vec3d(usual.x + (Colors.red(color) / 255.0 - usual.x) * share, usual.y + (Colors.green(color) / 255.0 - usual.y) * share, usual.z + (Colors.blue(color) / 255.0 - usual.z) * share);
    }
    @Unique private boolean reka$hasSky() { return (Object) this instanceof ClientWorld && Reka.mods != null && dimension.method_0_1488() == 0; }

    @ModifyReturnValue(method = "getSkyColor", at = @At("RETURN"))
    private Vec3d reka$sky(Vec3d usual) { return reka$hasSky() ? reka$paint(usual, Reka.mods.mood.sky()) : usual; }
    @ModifyReturnValue(method = "getCloudColor", at = @At("RETURN"))
    private Vec3d reka$clouds(Vec3d usual) { return reka$hasSky() ? reka$paint(usual, Reka.mods.mood.clouds()) : usual; }
    @ModifyReturnValue(method = "getFogColor", at = @At("RETURN"))
    private Vec3d reka$horizon(Vec3d usual) { return reka$hasSky() ? reka$paint(usual, Reka.mods.mood.horizon()) : usual; }
    @ModifyReturnValue(method = "getStarsBrightness", at = @At("RETURN"))
    private float reka$stars(float usual) { return reka$hasSky() ? Reka.mods.mood.stars(usual) : usual; }

    // Only what is seen changes: the rules of the game follow the weather of the server
    @WrapOperation(method = "isRaining", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;getRainGradient(F)F"))
    private float reka$realRain(World world, float ticks, Operation<Float> original) { return rainGradient; }
    @WrapOperation(method = "isThundering", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;getThunderGradient(F)F"))
    private float reka$realThunder(World world, float ticks, Operation<Float> original) { return thunderGradient * rainGradient; }

    /** For the sun, the moon and the light of the sky. */
    @WrapOperation(method = {"getSkyAngle", "getMoonPhase"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/LevelProperties;method_217()J"))
    private long reka$changeTime(LevelProperties properties, Operation<Long> original) {
        long ticks = original.call(properties);
        return (Object) this instanceof ClientWorld && Reka.mods != null && Reka.mods.time.isOn() ? ticks - Math.floorMod(ticks, 24000L) + Reka.mods.time.ticks() : ticks;
    }
}
