package rekaclient.mixin;

import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rekaclient.legacy.Interface;

@Mixin(GameMenuScreen.class)
abstract class GameMenuScreenMixin extends Screen {
    @Inject(method = "init", at = @At("TAIL"))
    private void reka$addButton(CallbackInfo info) { Interface.addButton(this, widgetList, 4); }
}
