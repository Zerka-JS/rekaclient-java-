package rekaclient.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.feature.TextFeatureRenderer;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import rekaclient.Reka;
import rekaclient.cosmetics.Colors;

@Mixin(SubmitNodeCollection.class)
abstract class SubmitNodeCollectionMixin {
    @WrapOperation(method = "submitNameTag", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/SubmitNodeCollection;nameTag(Lorg/joml/Matrix4f;FFLnet/minecraft/util/FormattedCharSequence;IIILnet/minecraft/client/gui/Font$DisplayMode;)Lnet/minecraft/client/renderer/feature/TextFeatureRenderer$Submit;"))
    private TextFeatureRenderer.Submit reka$color(Matrix4f place, float x, float y, FormattedCharSequence name, int light, int color, int background, Font.DisplayMode mode, Operation<TextFeatureRenderer.Submit> original) {
        var mod = Reka.mods.nametag;
        if (mod.isOn()) {
            color = Colors.fade(mod.text.get(), Colors.alpha(color) / 255f);
            if (Colors.alpha(background) != 0) background = mod.background.get();
        }
        return original.call(place, x, y, name, light, color, background, mode);
    }
}
