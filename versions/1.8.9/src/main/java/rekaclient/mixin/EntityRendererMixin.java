package rekaclient.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.TextRenderer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.entity.EntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import rekaclient.legacy.NameColors;

@Mixin(EntityRenderer.class)
abstract class EntityRendererMixin {
    @WrapOperation(method = "renderLabel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/BufferBuilder;color(FFFF)Lnet/minecraft/client/render/BufferBuilder;"))
    private BufferBuilder reka$colorBack(BufferBuilder out, float red, float green, float blue, float alpha, Operation<BufferBuilder> original) { return NameColors.back(out, red, green, blue, alpha, original); }
    @WrapOperation(method = "renderLabel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/TextRenderer;method_0_2385(Ljava/lang/String;III)I"))
    private int reka$colorName(TextRenderer font, String name, int x, int y, int color, Operation<Integer> original) { return original.call(font, name, x, y, NameColors.text(color)); }
}
