package rekaclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.platform.FramerateLimitTracker;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import rekaclient.Reka;

@Mixin(FramerateLimitTracker.class)
abstract class FramerateLimitTrackerMixin {
    @ModifyReturnValue(method = "getFramerateLimit", at = @At("RETURN"))
    private int reka$slowDown(int usual) {
        int limit = Reka.mods == null ? 0 : Reka.mods.background.limit();
        return limit == 0 || Minecraft.getInstance().isWindowActive() ? usual : Math.min(usual, limit);
    }
}
