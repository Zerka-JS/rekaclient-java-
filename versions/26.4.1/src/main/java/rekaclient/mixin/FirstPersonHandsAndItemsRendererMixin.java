package rekaclient.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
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
}
