package rekaclient.mixin;

import net.minecraft.client.TextRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import rekaclient.legacy.Names;

@Mixin(TextRenderer.class)
abstract class TextRendererMixin {
    @ModifyVariable(method = "method_0_2396(Ljava/lang/String;FFIZ)I", at = @At("HEAD"), argsOnly = true)
    private String reka$hideName(String text) { return Names.hide(text); }
    @ModifyVariable(method = "getWidth(Ljava/lang/String;)I", at = @At("HEAD"), argsOnly = true)
    private String reka$measureName(String text) { return Names.hide(text); }
}
