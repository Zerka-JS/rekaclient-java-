package rekaclient.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.TextRenderer;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRenderDispatcher;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rekaclient.Reka;
import rekaclient.legacy.Look;

@Mixin(WorldRenderer.class)
abstract class WorldRendererMixin {
    @WrapOperation(method = "method_3271", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/entity/EntityRenderDispatcher;method_3941(Lnet/minecraft/world/World;Lnet/minecraft/client/TextRenderer;Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/Entity;Lnet/minecraft/client/option/GameOptions;F)V"))
    private void reka$lookNames(EntityRenderDispatcher dispatcher, World world, TextRenderer font, Entity camera, Entity target, GameOptions options, float ticks, Operation<Void> original) {
        Look.with(camera, () -> original.call(dispatcher, world, font, camera, target, options, ticks));
    }

    @WrapOperation(method = "method_3271", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/entity/EntityRenderDispatcher;method_3942(Lnet/minecraft/entity/Entity;F)Z"))
    private boolean reka$drawEntity(EntityRenderDispatcher dispatcher, Entity entity, float ticks, Operation<Boolean> original) {
        return Reka.mods.rendering.shows(Reka.mods.rendering.entities) && !Reka.mods.animations.hides(entity.getId()) && original.call(dispatcher, entity, ticks);
    }
    @WrapOperation(method = "method_3271", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/block/entity/BlockEntityRenderDispatcher;render(Lnet/minecraft/block/entity/BlockEntity;FI)V"))
    private void reka$drawBlockEntity(BlockEntityRenderDispatcher dispatcher, BlockEntity block, float ticks, int breaking, Operation<Void> original) {
        if (Reka.mods.rendering.shows(Reka.mods.rendering.blockEntities)) original.call(dispatcher, block, ticks, breaking);
    }

    @Inject(method = "method_3294", at = @At("HEAD"), cancellable = true)
    private void reka$drawOwnOutline(CallbackInfo info) { if (Reka.mods.blockOutline.isOn()) info.cancel(); }
}
