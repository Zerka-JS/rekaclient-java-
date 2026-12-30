package rekaclient.mixin;

import com.mojang.renderpearl.api.pipeline.ShaderType;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import rekaclient.fabric.Filters;

@Mixin(ShaderManager.Configs.class)
abstract class ConfigsMixin {
    @Inject(method = "getShader", at = @At("HEAD"), cancellable = true)
    private void reka$findOurs(Identifier id, ShaderType type, CallbackInfoReturnable<String> info) {
        String shader = Filters.shader(id);
        if (shader != null) info.setReturnValue(shader);
    }
}
