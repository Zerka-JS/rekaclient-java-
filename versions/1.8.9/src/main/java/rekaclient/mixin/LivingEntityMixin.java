package rekaclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.ParticleType;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import rekaclient.Reka;

@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
    @ModifyReturnValue(method = "getHandSwingDuration", at = @At("RETURN"))
    private int reka$changeSwing(int ticks) { return (Object) this instanceof ClientPlayerEntity ? Reka.mods.swing.ticks(ticks) : ticks; }

    /** The smoke of the game would hide the light. */
    @WrapWithCondition(method = "updatePostDeath", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;addParticle(Lnet/minecraft/particle/ParticleType;DDDDDD[I)V"))
    private boolean reka$hideSmoke(World world, ParticleType type, double x, double y, double z, double speedX, double speedY, double speedZ, int[] more) {
        return !world.isClient || !Reka.mods.animations.hides(((LivingEntity) (Object) this).getId());
    }
}
