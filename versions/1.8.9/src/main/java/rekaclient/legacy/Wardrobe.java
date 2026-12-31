package rekaclient.legacy;

import net.minecraft.class_995;
import net.minecraft.client.GlStateManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.item.ArmorItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;
import rekaclient.Reka;
import rekaclient.cosmetics.Item;
import rekaclient.cosmetics.Joints;
import rekaclient.cosmetics.Knives;
import rekaclient.cosmetics.Matrix;
import rekaclient.cosmetics.Model;
import rekaclient.cosmetics.Outfit;
import rekaclient.cosmetics.Slot;
import rekaclient.cosmetics.Tier;

/** What the players wear and hold, on their model. */
public final class Wardrobe implements class_995<AbstractClientPlayerEntity> {
    private static final Outfit OUTFIT = new Outfit();

    private final PlayerEntityRenderer renderer;

    public Wardrobe(PlayerEntityRenderer renderer) { this.renderer = renderer; }

    /** Our cosmetics are for the player, and for everyone when they want it. */
    static boolean isOurs(Entity entity) { return entity == MinecraftClient.getInstance().player || Reka.cosmetics.onEveryone; }

    /** The cape of the account makes room for ours. */
    public static boolean hidesCape(Entity entity) { return isOurs(entity) && Reka.cosmetics.get(Slot.CAPE) != null; }

    @Override public boolean method_4200() { return false; } // The hits do not color them

    @Override public void method_4199(AbstractClientPlayerEntity player, float step, float stepSize, float ticks, float age, float headYaw, float headPitch, float scale) {
        if (Bodies.isReading() || player.isInvisible() || !isOurs(player) || !Reka.cosmetics.wearsSomething()) return;
        ModelPart body = renderer.method_4214().body, head = renderer.method_4214().head;
        Model.Worn worn = new Model.Worn();
        worn.setBody(body.pivotX, body.pivotY, body.pivotZ, body.pitch, body.yaw, body.roll);
        worn.setHead(head.pivotX, head.pivotY, head.pivotZ, head.pitch, head.yaw, head.roll);
        moveCape(worn, player, ticks);
        ItemStack chest = player.inventory.field_7548[2];
        worn.hasChestplate = chest != null && chest.getItem() instanceof ArmorItem;
        GlStateManager.pushMatrix();
        if (player.isSneaking()) GlStateManager.method_4348(0, 0.2f, 0); // As the game does with the body
        OUTFIT.draw(Reka.cosmetics, player.getId(), Reka.time(), player.isSprinting(), false, false, worn, Brush.worn());
        GlStateManager.popMatrix();
    }

    private static double between(double before, double now, float ticks) { return before + (now - before) * ticks; }

    /** Where the cape of the account would be: it follows the player with a delay. */
    private static void moveCape(Model.Worn worn, AbstractClientPlayerEntity player, float ticks) {
        double awayX = between(player.prevCapeX, player.capeX, ticks) - between(player.prevX, player.x, ticks);
        double awayY = between(player.prevCapeY, player.capeY, ticks) - between(player.prevY, player.y, ticks);
        double awayZ = between(player.prevCapeZ, player.capeZ, ticks) - between(player.prevZ, player.z, ticks);
        double body = Math.toRadians(between(player.prevBodyYaw, player.bodyYaw, ticks)), sin = Math.sin(body), cos = -Math.cos(body);
        float flap = MathHelper.clamp((float) awayY * 10, -6, 32);
        float lean = Math.max(0, (float) (awayX * sin + awayZ * cos) * 100), side = (float) (awayX * cos - awayZ * sin) * 100;
        float stride = (float) between(player.prevStrideDistance, player.strideDistance, ticks);
        flap += Math.sin(between(player.prevHorizontalSpeed, player.horizontalSpeed, ticks) * 6) * 32 * stride;
        if (player.isSneaking()) flap += 25;
        worn.setCape(flap, lean, side);
    }

    /** True when a knife took the place of the sword. The matrix is the one of the body. */
    public static boolean drawKnife(PlayerEntityRenderer renderer, AbstractClientPlayerEntity player, ItemStack item) {
        Item knife = Reka.cosmetics.get(Slot.KNIFE), finish = Reka.cosmetics.get(Slot.FINISH);
        Tier tier = knife == null || item == null || !isOurs(player) ? null : Tier.ofSword(Names.of(item));
        if (tier == null || player.fishHook != null) return false;
        if (Bodies.isReading()) return true;
        ModelPart arm = renderer.method_4214().rightArm;
        Matrix hand = Knives.inHand(knife, Reka.cosmetics.knifeSize, Model.Worn.part(arm.pivotX, arm.pivotY, arm.pivotZ, arm.pitch, arm.yaw, arm.roll), player.getModel().equals("slim"), false);
        Entity camera = MinecraftClient.getInstance().getCameraEntity();
        boolean isOwnHand = player == MinecraftClient.getInstance().player, isFar = camera != null && player.squaredDistanceTo(camera) > 16 * 16;
        Joints joints = isOwnHand ? FirstPerson.HAND.handJoints() : null;
        Model shape = isFar ? Knives.simpleModel(knife, finish, tier) : Knives.model(knife, finish, tier);
        GlStateManager.pushMatrix();
        if (player.isSneaking()) GlStateManager.method_4348(0, 0.2f, 0);
        Brush.knife(null, item.hasGlint()).draw(shape.texture, shape.glows, true, corners -> shape.draw(0, hand, joints, corners));
        GlStateManager.popMatrix();
        return true;
    }
}
