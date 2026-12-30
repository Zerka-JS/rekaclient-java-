package rekaclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.platform.Window;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import rekaclient.fabric.InGame;

@Mixin(Window.class)
abstract class WindowMixin {
    @ModifyReturnValue(method = "calculateScale", at = @At("RETURN"))
    private int reka$changeScale(int scale) { return InGame.game() == null ? scale : InGame.game().guiScale(scale); }
}
