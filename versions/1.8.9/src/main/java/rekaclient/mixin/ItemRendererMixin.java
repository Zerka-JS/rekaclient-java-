package rekaclient.mixin;

import net.minecraft.client.GlStateManager;
import net.minecraft.client.render.item.ItemRenderer;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rekaclient.legacy.Interface;

@Mixin(ItemRenderer.class)
abstract class ItemRendererMixin {
    @Inject(method = {"method_4021", "method_4026"}, at = @At("HEAD"), cancellable = true)
    private void reka$drawKnife(ItemStack item, int x, int y, CallbackInfo info) {
        if (!Interface.drawKnife(item, x, y)) return;
        // As the game leaves it
        GlStateManager.method_4441();
        GlStateManager.method_4351();
        GlStateManager.method_4406();
        info.cancel();
    }

    @ModifyConstant(method = "method_4011", constant = @Constant(intValue = -8372020))
    private int reka$colorGlint(int usual) { return Interface.glint(usual); }
}
