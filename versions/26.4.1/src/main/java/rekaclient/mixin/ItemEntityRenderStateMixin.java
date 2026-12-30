package rekaclient.mixin;

import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import rekaclient.fabric.ItemTurns;

@Mixin(ItemEntityRenderState.class)
abstract class ItemEntityRenderStateMixin implements ItemTurns {
    @Unique private int reka$id;
    @Unique private boolean reka$isOnGround;

    @Override public void reka$read(int id, boolean isOnGround) {
        reka$id = id;
        reka$isOnGround = isOnGround;
    }

    @Override public int reka$id() { return reka$id; }
    @Override public boolean reka$isOnGround() { return reka$isOnGround; }
}
