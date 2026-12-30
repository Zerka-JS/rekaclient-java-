package rekaclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.ItemEntity;
import org.lwjgl.opengl.Display;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rekaclient.Reka;
import rekaclient.legacy.InGame;
import rekaclient.legacy.MenuScreen;

@Mixin(MinecraftClient.class)
abstract class MinecraftClientMixin {
    @Shadow public ClientWorld world;
    @Shadow public Screen currentScreen;
    @Shadow public GameOptions options;

    /** The interface needs the client, and the client needs the pictures. */
    @Inject(method = "init", at = @At(value = "NEW", target = "net/minecraft/client/gui/hud/InGameHud"))
    private void reka$start(CallbackInfo info) { InGame.start(); }

    /** The launcher looks for this name to know that the game is open. */
    @ModifyArg(method = "method_0_2275", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/Display;setTitle(Ljava/lang/String;)V", remap = false))
    private String reka$changeTitle(String title) { return title.replaceFirst("^Minecraft", Reka.NAME); }

    @Inject(method = "tick", at = @At("HEAD"))
    private void reka$tick(CallbackInfo info) { InGame.tick(); }

    @Inject(method = "stop", at = @At("HEAD"))
    private void reka$end(CallbackInfo info) { if (InGame.game() != null) Reka.save(); }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lorg/lwjgl/input/Mouse;next()Z", remap = false))
    private boolean reka$nextMouse(Operation<Boolean> original) { return InGame.nextMouse(original.call()); }
    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lorg/lwjgl/input/Keyboard;next()Z", remap = false))
    private boolean reka$nextKey(Operation<Boolean> original) { return InGame.nextKey(original.call()); }

    @WrapMethod(method = "doAttack")
    private void reka$limitLeft(Operation<Void> original) { if (Reka.mods.clickLimit.allows(true)) original.call(); }
    @WrapMethod(method = "doItemUse")
    private void reka$limitRight(Operation<Void> original) { if (Reka.mods.clickLimit.allows(false)) original.call(); }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayerEntity;dropSelectedItem(Z)Lnet/minecraft/entity/ItemEntity;"))
    private ItemEntity reka$keepItem(ClientPlayerEntity player, boolean isAll, Operation<ItemEntity> original) { return Reka.mods.lock.allowsDrop() ? original.call(player, isAll) : null; }

    /** The menus of the game are slow outside of a world: ours is not. */
    @ModifyReturnValue(method = "method_0_2300", at = @At("RETURN"))
    private int reka$changeLimit(int usual) {
        if (world == null && currentScreen instanceof MenuScreen) usual = options.maxFps;
        int limit = Reka.mods == null ? 0 : Reka.mods.background.limit();
        return limit == 0 || Display.isActive() ? usual : Math.min(usual, limit);
    }
}
