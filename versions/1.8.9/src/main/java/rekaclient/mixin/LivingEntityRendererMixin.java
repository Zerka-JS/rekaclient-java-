package rekaclient.mixin;

import rekaclient.legacy.NameColors;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.nio.FloatBuffer;
import net.minecraft.client.TextRenderer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import rekaclient.Reka;
import rekaclient.cosmetics.Colors;
import rekaclient.legacy.InGame;

@Mixin(LivingEntityRenderer.class)
abstract class LivingEntityRendererMixin {
    @Shadow protected FloatBuffer colorOverlayBuffer;

    @ModifyReturnValue(method = "method_4055(Lnet/minecraft/entity/LivingEntity;)Z", at = @At("RETURN"))
    private boolean reka$showOwnName(boolean isShown, LivingEntity entity) { return isShown || InGame.showsOwnName(entity); }

    @WrapOperation(method = "method_4041", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/BufferBuilder;color(FFFF)Lnet/minecraft/client/render/BufferBuilder;"))
    private BufferBuilder reka$colorBack(BufferBuilder out, float red, float green, float blue, float alpha, Operation<BufferBuilder> original) { return NameColors.back(out, red, green, blue, alpha, original); }
    @WrapOperation(method = "method_4041", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/TextRenderer;method_0_2385(Ljava/lang/String;III)I"))
    private int reka$colorName(TextRenderer font, String name, int x, int y, int color, Operation<Integer> original) { return original.call(font, name, x, y, NameColors.text(color)); }

    /** The color of a hit is ready: another one can take its place. */
    @Inject(method = "applyOverlayColor(Lnet/minecraft/entity/LivingEntity;FZ)Z", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glTexEnv(IILjava/nio/FloatBuffer;)V", remap = false))
    private void reka$colorHurt(LivingEntity entity, float ticks, boolean isWhole, CallbackInfoReturnable<Boolean> info) {
        if (!Reka.mods.hurt.isOn() || entity.hurtTime <= 0 && entity.deathTime <= 0) return;
        int color = Reka.mods.hurt.color.get();
        colorOverlayBuffer.put(0, Colors.red(color) / 255f).put(1, Colors.green(color) / 255f).put(2, Colors.blue(color) / 255f).put(3, Colors.alpha(color) / 255f);
    }
}
