package rekaclient.mixin;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rekaclient.fabric.Interface;

@Mixin(PauseScreen.class)
abstract class PauseScreenMixin extends Screen {
    private PauseScreenMixin() { super(null); }

    @Inject(method = "createPauseMenu", at = @At("TAIL"))
    private void reka$addButton(CallbackInfo info) {
        for (var child : children()) if (child instanceof Button first && first.getWidth() >= 150) {
            addRenderableWidget(Interface.button(this, first));
            return;
        }
    }
}
