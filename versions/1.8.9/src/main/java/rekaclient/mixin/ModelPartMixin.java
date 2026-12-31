package rekaclient.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.model.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import rekaclient.legacy.Bodies;

@Mixin(ModelPart.class)
abstract class ModelPartMixin {
    @WrapOperation(method = {"render", "method_2852"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/GlStateManager;method_4375(I)V"))
    private void reka$read(int list, Operation<Void> original, float scale) {
        if (Bodies.isReading()) Bodies.add((ModelPart) (Object) this, scale);
        else original.call(list);
    }
}
