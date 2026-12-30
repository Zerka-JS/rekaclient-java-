package rekaclient.mixin;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rekaclient.Reka;
import rekaclient.game.Game;

@Mixin(MultiPlayerGameMode.class)
abstract class MultiPlayerGameModeMixin {
    @Inject(method = "attack", at = @At("HEAD"))
    private void reka$attack(Player player, Entity target, CallbackInfo info) {
        double distance = Math.sqrt(target.getBoundingBox().distanceToSqr(player.getEyePosition()));
        Reka.attack(new Game.Hit(target.getId(), distance, target instanceof LivingEntity));
    }
}
