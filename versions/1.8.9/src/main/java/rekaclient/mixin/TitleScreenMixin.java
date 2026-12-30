package rekaclient.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.TextRenderer;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rekaclient.Reka;
import rekaclient.legacy.Interface;

/** Our button, and the title screen of Rekaclient when the player wants it. */
@Mixin(TitleScreen.class)
abstract class TitleScreenMixin extends Screen {
    @Inject(method = "init", at = @At("TAIL"))
    private void reka$addButton(CallbackInfo info) { Interface.addButton(this, widgetList, 1); }

    @WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screen/TitleScreen;method_0_2841(IIF)V"))
    private void reka$drawNight(TitleScreen screen, int x, int y, float ticks, Operation<Void> original) {
        if (Reka.cosmetics.titleScreen) Interface.drawTitle();
        else original.call(screen, x, y, ticks);
    }
    @WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screen/TitleScreen;fillGradient(IIIIII)V"))
    private void reka$hideShades(TitleScreen screen, int left, int top, int right, int bottom, int from, int to, Operation<Void> original) { if (!Reka.cosmetics.titleScreen) original.call(screen, left, top, right, bottom, from, to); }
    @WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screen/TitleScreen;method_1788(IIIIII)V"))
    private void reka$hideLogo(TitleScreen screen, int x, int y, int u, int v, int width, int height, Operation<Void> original) { if (!Reka.cosmetics.titleScreen) original.call(screen, x, y, u, v, width, height); }
    @WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screen/TitleScreen;method_1789(Lnet/minecraft/client/TextRenderer;Ljava/lang/String;III)V"))
    private void reka$hideJoke(TitleScreen screen, TextRenderer font, String joke, int x, int y, int color, Operation<Void> original) { if (!Reka.cosmetics.titleScreen) original.call(screen, font, joke, x, y, color); }
}
