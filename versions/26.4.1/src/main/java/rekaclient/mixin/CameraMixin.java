package rekaclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Constant;
import rekaclient.Reka;

@Mixin(Camera.class)
abstract class CameraMixin {
    @Shadow private boolean isPanoramicMode;

    @ModifyReturnValue(method = "calculateFov", at = @At("RETURN"))
    private float reka$changeFov(float fov) { return isPanoramicMode ? fov : rekaclient.mods.Camera.fov(Minecraft.getInstance().options.fov().get(), fov); }

    @ModifyConstant(method = "calculateHudFov", constant = @Constant(floatValue = 70))
    private float reka$changeHandFov(float fov) {
        fov = Reka.mods.fov.hand(fov);
        return Reka.mods.viewModel.isOn() ? Reka.mods.viewModel.fov.value : fov;
    }

    @WrapOperation(method = "alignWithEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getViewYRot(F)F"))
    private float reka$lookAroundSideways(Entity entity, float ticks, Operation<Float> original) {
        return Reka.mods.freeLook.isLooking() ? Reka.mods.freeLook.yaw() : original.call(entity, ticks);
    }

    @WrapOperation(method = "alignWithEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getViewXRot(F)F"))
    private float reka$lookAroundUp(Entity entity, float ticks, Operation<Float> original) {
        return Reka.mods.freeLook.isLooking() ? Reka.mods.freeLook.pitch() : original.call(entity, ticks);
    }

    @ModifyArg(method = "setRotation", index = 2, at = @At(value = "INVOKE", target = "Lorg/joml/Quaternionf;rotationYXZ(FFF)Lorg/joml/Quaternionf;"))
    private float reka$turnOver(float roll) { return Reka.mods.upsideDown.isOn() ? roll + (float) Math.PI : roll; }
}
