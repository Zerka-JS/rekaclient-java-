package rekaclient.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import rekaclient.Reka;
import rekaclient.fabric.FirstPerson;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
abstract class FirstPersonHandsAndItemsRendererMixin {
    @WrapMethod(method = "submitArmWithItem")
    private void reka$drawKnife(PlayerRenderState player, FirstPersonHandsAndItemsRenderState state, float ticks, float xRot, InteractionHand hand, float attack, ItemStack item, float lowered,
        PoseStack place, SubmitNodeCollector out, int light, Operation<Void> original) {
        if (state.isScoping || player.avatarRenderState == null || FirstPerson.isHidden()) return;
        boolean isMain = hand == InteractionHand.MAIN_HAND;
        place.pushPose();
        FirstPerson.move(place, isMain == (player.avatarRenderState.mainArm == HumanoidArm.LEFT));
        if (!isMain || !FirstPerson.drawKnife(player.avatarRenderState, item, place, out, light)) original.call(player, state, ticks, xRot, hand, attack, item, lowered, place, out, light);
        place.popPose();
    }

    @WrapMethod(method = "applyItemSwingAnimation")
    private void reka$guard(InteractionHand hand, float attack, PoseStack place, LivingEntity.SwingDescription swing, int side, HumanoidArm arm, Operation<Void> original) {
        original.call(hand, attack, place, swing, side, arm);
        if (hand == InteractionHand.MAIN_HAND) FirstPerson.guard(place, side);
    }

    @WrapOperation(method = "swingArmWithItem", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V"))
    private void reka$staySwinging(PoseStack place, float x, float y, float z, Operation<Void> original) { if (!Reka.mods.swing.isOn() || !Reka.mods.swing.isFlux.isOn) original.call(place, x, y, z); }

    @ModifyConstant(method = "applyItemArmAttackTransform", constant = @Constant(floatValue = -80))
    private float reka$changeAngle(float usual) { return Reka.mods.swing.isOn() ? -Reka.mods.swing.angle.value : usual; }
}
