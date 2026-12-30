package rekaclient.mixin;

import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import rekaclient.Reka;

@Mixin(ClientLevel.class)
abstract class ClientLevelMixin {
    @Shadow public abstract ClientChunkCache getChunkSource();

    @Inject(method = "getPrecipitationAt", at = @At("HEAD"), cancellable = true)
    private void reka$chooseWeather(BlockPos at, CallbackInfoReturnable<Biome.Precipitation> info) {
        if (Reka.mods.weather.isOn() && getChunkSource().hasChunk(SectionPos.blockToSectionCoord(at.getX()), SectionPos.blockToSectionCoord(at.getZ())))
            info.setReturnValue(Reka.mods.weather.isSnow.isOn ? Biome.Precipitation.SNOW : Biome.Precipitation.RAIN);
    }
}
