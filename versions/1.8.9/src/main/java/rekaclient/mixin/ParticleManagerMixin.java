package rekaclient.mixin;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.particle.ParticleType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import rekaclient.Reka;
import rekaclient.cosmetics.QuietParticles;
import rekaclient.legacy.Names;

@Mixin(ParticleManager.class)
abstract class ParticleManagerMixin {
    @Unique private static final Map<Integer, String> reka$NAMES = new HashMap<>();
    static { for (ParticleType type : ParticleType.values()) reka$NAMES.put(type.method_0_4942(), Names.ofParticle(type.method_0_4941())); }

    @Inject(method = "addParticle(IDDDDDD[I)Lnet/minecraft/client/particle/Particle;", at = @At("HEAD"), cancellable = true)
    private void reka$hide(int id, double x, double y, double z, double speedX, double speedY, double speedZ, int[] more, CallbackInfoReturnable<Particle> info) {
        String name = Reka.cosmetics.fewerParticles ? reka$NAMES.get(id) : null;
        if (name != null && QuietParticles.hides(name)) info.setReturnValue(null);
    }
}
