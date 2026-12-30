package rekaclient.mixin;

import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(HeldItemRenderer.class)
public interface HeldItemRendererAccess {
    @Accessor("mainHand") ItemStack reka$item();
    @Accessor("equipProgressMainHand") float reka$height();
    @Accessor("prevEquipProgressMainHand") float reka$heightBefore();
}
