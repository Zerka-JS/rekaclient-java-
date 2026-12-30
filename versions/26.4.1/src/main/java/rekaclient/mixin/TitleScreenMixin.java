package rekaclient.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.LogoRenderer;
import net.minecraft.client.gui.components.SplashRenderer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rekaclient.Reka;
import rekaclient.fabric.Interface;

/** Our button, and the title screen of Rekaclient when the player wants it. */
@Mixin(TitleScreen.class)
abstract class TitleScreenMixin extends Screen {
    @WrapOperation(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/TitleScreen;extractPanorama(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"))
    private void reka$drawNight(TitleScreen screen, GuiGraphicsExtractor graphics, Operation<Void> original) {
        if (Reka.cosmetics.titleScreen) Interface.drawTitle(graphics);
        else original.call(screen, graphics);
    }

    @WrapOperation(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/LogoRenderer;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IF)V"))
    private void reka$hideLogo(LogoRenderer logo, GuiGraphicsExtractor graphics, int width, float opacity, Operation<Void> original) {
        if (!Reka.cosmetics.titleScreen) original.call(logo, graphics, width, opacity);
    }

    @WrapOperation(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/SplashRenderer;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;ILnet/minecraft/client/gui/Font;F)V"))
    private void reka$hideJoke(SplashRenderer joke, GuiGraphicsExtractor graphics, int width, Font font, float opacity, Operation<Void> original) {
        if (!Reka.cosmetics.titleScreen) original.call(joke, graphics, width, font, opacity);
    }

    private TitleScreenMixin() { super(null); }

    @Inject(method = "init", at = @At("TAIL"))
    private void reka$addButton(CallbackInfo info) {
        for (var child : children()) if (child instanceof Button first && first.getWidth() >= 150) {
            addRenderableWidget(Interface.button(this, first));
            return;
        }
    }
}
