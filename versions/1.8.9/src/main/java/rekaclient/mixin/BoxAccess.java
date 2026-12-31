package rekaclient.mixin;

import net.minecraft.client.model.Box;
import net.minecraft.client.model.Quad;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Box.class)
public interface BoxAccess {
    @Accessor("polygons") Quad[] reka$sides();
}
