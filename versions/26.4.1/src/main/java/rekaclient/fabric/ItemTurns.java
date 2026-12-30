package rekaclient.fabric;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import rekaclient.Reka;

/** What the game forgets about the items on the ground when it draws them. */
public interface ItemTurns {
    void reka$read(int id, boolean isOnGround);
    int reka$id();
    boolean reka$isOnGround();

    /** The item lies on its back, with its middle where the ground wants it. */
    default void reka$place(PoseStack place, ItemEntityRenderState state) {
        var box = state.item.getModelBoundingBox();
        float depth = (float) box.getZsize(), stack = depth > 0.0625f ? 0 : depth * 1.5f * (state.count - 1);
        float[] turns = Reka.mods.itemPhysics.turns(reka$id(), state.ageInTicks, reka$isOnGround());
        place.translate(0, (depth + stack) / 2 + 0.01f + Reka.mods.itemPhysics.offset.value, 0);
        place.rotateDegrees(Axis.YP, turns[0]);
        place.rotateDegrees(Axis.XP, turns[1]);
        place.translate(-(box.minX + box.maxX) / 2, -(box.minY + box.maxY) / 2, -(box.minZ + box.maxZ) / 2);
    }
}
