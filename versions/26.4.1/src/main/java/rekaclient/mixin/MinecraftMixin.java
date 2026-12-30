package rekaclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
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

    /** The launcher looks for this name to know that the game is open. */
    @ModifyReturnValue(method = "createTitle", at = @At("RETURN"))
    private String reka$changeTitle(String title) { return title.replaceFirst("^Minecraft\\*?", Reka.NAME); }

    @WrapMethod(method = "startAttack")
    private boolean reka$limitLeft(Operation<Boolean> original) { return Reka.mods.clickLimit.allows(true) && original.call(); }

    @WrapMethod(method = "startUseItem")
    private void reka$limitRight(Operation<Void> original) { if (Reka.mods.clickLimit.allows(false)) original.call(); }

    @WrapOperation(method = "handleKeybinds", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;dropItem(Lnet/minecraft/client/player/LocalPlayer;Z)V"))
    private void reka$keepItem(MultiPlayerGameMode mode, LocalPlayer player, boolean isAll, Operation<Void> original) { if (Reka.mods.lock.allowsDrop()) original.call(mode, player, isAll); }
}
