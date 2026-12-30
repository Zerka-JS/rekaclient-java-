package rekaclient.legacy;

import net.minecraft.client.GlStateManager;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.json.ModelTransformation;
import net.minecraft.client.render.model.json.Transformation;
import net.minecraft.entity.ItemEntity;
import rekaclient.Reka;

/** The items on the ground. */
public final class Lying {
    private Lying() {}

    /** The item lies on its back, with its middle where the ground wants it. */
    public static void place(ItemEntity item, BakedModel model, int amount, float ticks, double x, double y, double z) {
        // The game draws a model in its half, and a block in the half of that
        Transformation usual = model.getTransformation().getTransformation(ModelTransformation.Mode.field_4318);
        boolean isBlock = model.hasDepth();
        float size = isBlock ? 0.5f : 1, depth = usual.field_4285.z * (isBlock ? 0.25f : 0.5f / 16), stack = isBlock ? 0 : 0.046875f * (amount - 1);
        float[] turns = Reka.mods.itemPhysics.turns(item.getId(), item.getItemAge() + ticks, item.onGround);
        GlStateManager.method_4348((float) x, (float) y + (depth + stack) / 2 + 0.01f + Reka.mods.itemPhysics.offset.value, (float) z);
        GlStateManager.method_4445(turns[0], 0, 1, 0);
        GlStateManager.method_4445(turns[1], 1, 0, 0);
        GlStateManager.method_4348(-usual.field_4286.x * size, -usual.field_4286.y * size, -usual.field_4286.z * size - stack / 2);
    }
}
