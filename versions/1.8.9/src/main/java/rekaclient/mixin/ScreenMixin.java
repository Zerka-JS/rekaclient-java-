package rekaclient.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ClickableWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import rekaclient.legacy.Interface;

@Mixin(Screen.class)
abstract class ScreenMixin {
    @WrapOperation(method = "method_0_2775", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screen/Screen;method_0_2778(Lnet/minecraft/client/gui/widget/ClickableWidget;)V"))
    private void reka$press(Screen screen, ClickableWidget button, Operation<Void> original) { if (!Interface.press(button)) original.call(screen, button); }
}
