package rekaclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rekaclient.Reka;

@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
    @ModifyReturnValue(method = "getModifiedSwingDuration", at = @At("RETURN"))
    private int reka$changeSwing(int ticks) { return (Object) this instanceof LocalPlayer ? Reka.mods.swing.ticks(ticks) : ticks; }

    /** The smoke of the game would hide the light. */
    @Inject(method = "makePoofParticles", at = @At("HEAD"), cancellable = true)
    private void reka$hideSmoke(CallbackInfo info) {
        LivingEntity entity = (LivingEntity) (Object) this;
        if (entity.level().isClientSide() && Reka.mods.animations.hides(entity.getId())) info.cancel();
    }
}
