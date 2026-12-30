package rekaclient.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rekaclient.Reka;
import rekaclient.fabric.InGame;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
    @Shadow private volatile boolean pause;

    /** The interface needs the client as soon as the window has its size. */
    @Inject(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;resizeGui()V"))
    private void reka$start(CallbackInfo info) { InGame.start(); }

    @Inject(method = "tick", at = @At("HEAD"))
    private void reka$tick(CallbackInfo info) { InGame.tick(pause); }

    @Inject(method = "close", at = @At("HEAD"))
    private void reka$end(CallbackInfo info) { Reka.save(); }
}
