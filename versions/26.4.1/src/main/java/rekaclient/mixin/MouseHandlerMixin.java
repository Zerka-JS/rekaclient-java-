package rekaclient.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rekaclient.Reka;
import rekaclient.fabric.InGame;

@Mixin(MouseHandler.class)
abstract class MouseHandlerMixin {
    @Inject(method = "onButton", at = @At("HEAD"), cancellable = true)
    private void reka$button(long window, MouseButtonInfo button, int action, CallbackInfo info) {
        if (window == Minecraft.getInstance().getWindow().handle() && InGame.button(button.button(), action == 1)) info.cancel();
    }

    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void reka$scroll(long window, double x, double y, CallbackInfo info) { if (window == Minecraft.getInstance().getWindow().handle() && InGame.scroll(y)) info.cancel(); }

    @WrapOperation(method = "turnPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"))
    private void reka$turn(LocalPlayer player, double x, double y, Operation<Void> original) {
        double[] turn = Reka.mouse(x, y, Minecraft.getInstance().options.fov().get());
        original.call(player, turn[0], turn[1]);
    }
}
