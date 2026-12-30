package rekaclient.mixin;

import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rekaclient.fabric.InGame;

@Mixin(KeyboardHandler.class)
abstract class KeyboardHandlerMixin {
    /** The action is 1 for a key that goes down, 0 for one that goes up and -1 for one that repeats. */
    @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
    private void reka$key(long window, int action, KeyEvent event, CallbackInfo info) {
        if (window == Minecraft.getInstance().getWindow().handle() && action >= 0 && InGame.key(event.key(), action == 1)) info.cancel();
    }
}
