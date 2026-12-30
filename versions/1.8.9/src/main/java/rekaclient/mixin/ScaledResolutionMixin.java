package rekaclient.mixin;

import net.minecraft.class_0_686;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rekaclient.legacy.InGame;

/** The size of the interface. */
@Mixin(class_0_686.class)
abstract class ScaledResolutionMixin {
    @Shadow private int field_0_2876;
    @Shadow private int field_0_2877;
    @Shadow private int field_0_2878;
    @Shadow @Final @Mutable private double field_0_2874;
    @Shadow @Final @Mutable private double field_0_2875;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void reka$changeScale(MinecraftClient minecraft, CallbackInfo info) {
        int scale = InGame.game() == null ? field_0_2878 : InGame.game().guiScale(field_0_2878);
        if (scale == field_0_2878) return;
        field_0_2878 = scale;
        field_0_2874 = (double) minecraft.field_0_2581 / scale;
        field_0_2875 = (double) minecraft.field_0_2582 / scale;
        field_0_2876 = MathHelper.ceil(field_0_2874);
        field_0_2877 = MathHelper.ceil(field_0_2875);
    }
}
