package rekaclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import rekaclient.legacy.InGame;

@Mixin(AbstractClientPlayerEntity.class)
abstract class AbstractClientPlayerEntityMixin {
    @Unique private boolean reka$isOther() { return (Object) this == MinecraftClient.getInstance().player && InGame.game().skin() != null; }

    @ModifyReturnValue(method = "getSkinTexture", at = @At("RETURN"))
    private Identifier reka$wearOther(Identifier skin) { return reka$isOther() ? InGame.game().skin() : skin; }
    @ModifyReturnValue(method = "getModel", at = @At("RETURN"))
    private String reka$wearOtherModel(String model) { return reka$isOther() ? InGame.game().skinModel() : model; }
}
