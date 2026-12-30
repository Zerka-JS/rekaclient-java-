package rekaclient.mixin;

import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import rekaclient.Reka;
import rekaclient.cosmetics.QuietParticles;

@Mixin(ParticleEngine.class)
abstract class ParticleEngineMixin {
    @Inject(method = "createParticle", at = @At("HEAD"), cancellable = true)
    private void reka$hide(ParticleOptions particle, double x, double y, double z, double speedX, double speedY, double speedZ, CallbackInfoReturnable<Particle> info) {
        if (!Reka.cosmetics.fewerParticles) return;
        var name = BuiltInRegistries.PARTICLE_TYPE.getKey(particle.getType());
        if (name != null && QuietParticles.hides(name.getPath())) info.setReturnValue(null);
    }
}
