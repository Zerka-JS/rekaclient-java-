package rekaclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.dimension.Dimension;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import rekaclient.Reka;
import rekaclient.cosmetics.Colors;

@Mixin(Dimension.class)
abstract class DimensionMixin {
    /** The light of the sun when it comes and goes. The game counts it again each time. */
    @ModifyReturnValue(method = "getBackgroundColor", at = @At("RETURN"))
    private float[] reka$sunset(float[] usual) {
        float share = usual == null || Reka.mods == null ? 0 : Reka.mods.mood.skyShare() * 0.8f;
        if (share <= 0) return usual;
        int color = Reka.mods.mood.sunset();
        usual[0] += (Colors.red(color) / 255f - usual[0]) * share;
        usual[1] += (Colors.green(color) / 255f - usual[1]) * share;
        usual[2] += (Colors.blue(color) / 255f - usual[2]) * share;
        usual[3] *= 1 - 0.4f * share;
        return usual;
    }
}
