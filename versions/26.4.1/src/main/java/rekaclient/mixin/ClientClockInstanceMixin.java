package rekaclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.ClientClockManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import rekaclient.Reka;

@Mixin(ClientClockManager.ClientClockInstance.class)
abstract class ClientClockInstanceMixin {
    /** The day stays the same, for the moon. */
    @ModifyReturnValue(method = "totalTicks", at = @At("RETURN"))
    private long reka$changeHour(long ticks) { return Reka.mods.time.isOn() ? ticks - Math.floorMod(ticks, 24000L) + Reka.mods.time.ticks() : ticks; }
}
