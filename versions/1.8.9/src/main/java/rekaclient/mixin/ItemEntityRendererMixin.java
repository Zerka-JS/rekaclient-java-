package rekaclient.mixin;

import net.minecraft.client.GlStateManager;
import net.minecraft.client.render.entity.ItemEntityRenderer;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import rekaclient.Reka;
import rekaclient.legacy.Lying;

@Mixin(ItemEntityRenderer.class)
abstract class ItemEntityRendererMixin {
    @Shadow protected abstract int getRenderedAmount(ItemStack item);

    @Inject(method = "method_3997", at = @At("HEAD"), cancellable = true)
    private void reka$lieDown(ItemEntity item, double x, double y, double z, float ticks, BakedModel model, CallbackInfoReturnable<Integer> info) {
        if (!Reka.mods.itemPhysics.isOn() || item.getStack().getItem() == null) return;
        int amount = getRenderedAmount(item.getStack());
        Lying.place(item, model, amount, ticks, x, y, z);
        GlStateManager.setShaderColor(1, 1, 1, 1);
        info.setReturnValue(amount);
    }
}
