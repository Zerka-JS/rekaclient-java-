package rekaclient.mixin;

import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.feature.HeldItemFeatureRenderer;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rekaclient.legacy.Wardrobe;

@Mixin(HeldItemFeatureRenderer.class)
abstract class HeldItemFeatureRendererMixin {
    @Shadow @Final private LivingEntityRenderer<?> field_4882;

    @Inject(method = "method_4199", at = @At("HEAD"), cancellable = true)
    private void reka$drawKnife(LivingEntity entity, float step, float stepSize, float ticks, float age, float headYaw, float headPitch, float scale, CallbackInfo info) {
        if (entity instanceof AbstractClientPlayerEntity && (Object) field_4882 instanceof PlayerEntityRenderer
            && Wardrobe.drawKnife((PlayerEntityRenderer) (Object) field_4882, (AbstractClientPlayerEntity) entity, entity.method_0_7087())) info.cancel();
    }
}
