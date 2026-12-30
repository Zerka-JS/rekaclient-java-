package rekaclient.mixin;

import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rekaclient.Reka;

@Mixin(ChunkSectionsToRender.class)
abstract class ChunkSectionsToRenderMixin {
    @Inject(method = {"renderGroup", "renderLayers"}, at = @At("HEAD"), cancellable = true)
    private void reka$leaveOut(CallbackInfo info) { if (!Reka.mods.rendering.shows(Reka.mods.rendering.terrain)) info.cancel(); }
}
