package rekaclient.mixin;

import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rekaclient.Reka;
import rekaclient.game.Game;

@Mixin(ClientPlayerInteractionManager.class)
abstract class ClientPlayerInteractionManagerMixin {
    @Inject(method = "attackEntity", at = @At("HEAD"))
    private void reka$attack(PlayerEntity player, Entity target, CallbackInfo info) {
        Box box = target.getBoundingBox();
        double eye = player.y + player.getStandingEyeHeight();
        double x = Math.max(0, Math.max(box.minX - player.x, player.x - box.maxX)), y = Math.max(0, Math.max(box.minY - eye, eye - box.maxY)), z = Math.max(0, Math.max(box.minZ - player.z, player.z - box.maxZ));
        Reka.attack(new Game.Hit(target.getId(), Math.sqrt(x * x + y * y + z * z), target instanceof LivingEntity));
    }
}
