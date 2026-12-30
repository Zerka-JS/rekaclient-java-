package rekaclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import rekaclient.Reka;

@Mixin(Level.class)
abstract class LevelMixin {
    @Shadow protected float rainLevel;
    @Shadow protected float thunderLevel;

    @Unique private boolean reka$isChanged() { return (Object) this instanceof ClientLevel level && Reka.mods.weather.isOn() && level.canHaveWeather(); }

    @ModifyReturnValue(method = "getRainLevel", at = @At("RETURN"))
    private float reka$rain(float usual) { return reka$isChanged() ? Reka.mods.weather.rain.value : usual; }

    @ModifyReturnValue(method = "getThunderLevel", at = @At("RETURN"))
    private float reka$thunder(float usual) { return reka$isChanged() ? Reka.mods.weather.thunder.value * Reka.mods.weather.rain.value : usual; }

    // Only what is seen changes: the rules of the game, such as the ones of the trident, follow the weather of the server

    @WrapOperation(method = "isRaining", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getRainLevel(F)F"))
    private float reka$realRain(Level level, float ticks, Operation<Float> original) { return rainLevel; }

    @WrapOperation(method = "isThundering", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getThunderLevel(F)F"))
    private float reka$realThunder(Level level, float ticks, Operation<Float> original) { return thunderLevel * rainLevel; }
}
