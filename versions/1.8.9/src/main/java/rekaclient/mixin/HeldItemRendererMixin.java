package rekaclient.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.GlStateManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.DiffuseLighting;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rekaclient.Reka;
import rekaclient.legacy.FirstPerson;

@Mixin(HeldItemRenderer.class)
abstract class HeldItemRendererMixin {
    @Shadow @Final private MinecraftClient client;
    @Shadow private ItemStack mainHand;

    @Inject(method = "renderFirstPersonItem", at = @At("HEAD"), cancellable = true)
    private void reka$hide(CallbackInfo info) { if (FirstPerson.isHidden()) info.cancel(); }

    /** The hand follows the head and the lights are ready: a knife takes the place of all that comes next. */
    @Inject(method = "renderFirstPersonItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/GlStateManager;pushMatrix()V", shift = At.Shift.AFTER), cancellable = true)
    private void reka$drawKnife(CallbackInfo info) {
        FirstPerson.move();
        if (!FirstPerson.drawKnife(mainHand)) return;
        GlStateManager.popMatrix();
        GlStateManager.method_4351();
        DiffuseLighting.disable();
        info.cancel();
    }

    @WrapOperation(method = "renderFirstPersonItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/item/HeldItemRenderer;method_0_3483(F)V"))
    private void reka$staySwinging(HeldItemRenderer renderer, float swing, Operation<Void> original) { if (!Reka.mods.swing.isOn() || !Reka.mods.swing.isFlux.isOn) original.call(renderer, swing); }
    @ModifyConstant(method = "method_3217", constant = @Constant(floatValue = -80))
    private float reka$changeAngle(float usual) { return Reka.mods.swing.isOn() ? -Reka.mods.swing.angle.value : usual; }

    /** A sword that guards still shows the hits. */
    @WrapOperation(method = "renderFirstPersonItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/item/HeldItemRenderer;method_3217(FF)V"))
    private void reka$hitWhileGuarding(HeldItemRenderer renderer, float lowered, float swing, Operation<Void> original, float ticks) {
        original.call(renderer, lowered, FirstPerson.isGuarding() && Reka.mods.blockHit.isOn() ? client.player.getHandSwingProgress(ticks) : swing);
    }
}
