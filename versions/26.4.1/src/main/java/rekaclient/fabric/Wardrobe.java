package rekaclient.fabric;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.resources.model.EquipmentAssetManager;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.item.ItemStack;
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
public final class Wardrobe extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final Outfit OUTFIT = new Outfit();

    private static EquipmentAssetManager equipments;

    public Wardrobe(RenderLayerParent<AvatarRenderState, PlayerModel> parent, EquipmentAssetManager equipments) {
        super(parent);
        Wardrobe.equipments = equipments;
    }

    private static boolean isSelf(AvatarRenderState state) {
        var player = Minecraft.getInstance().player;
        return player != null && state.id == player.getId();
    }

    /** Our cosmetics are for the player, and for everyone when they want it. */
    static boolean isOurs(AvatarRenderState state) { return isSelf(state) || Reka.cosmetics.onEveryone; }

    /** The cape of the account makes room for ours. */
    public static boolean hidesCape(AvatarRenderState state) { return isOurs(state) && Reka.cosmetics.get(Slot.CAPE) != null; }

    private static boolean hasLayer(ItemStack item, EquipmentClientInfo.LayerType layer) {
        var equippable = item.get(DataComponents.EQUIPPABLE);
        return equippable != null && equippable.assetId().isPresent() && !equipments.get(equippable.assetId().get()).getLayers(layer).isEmpty();
    }

    @Override public void submit(PoseStack place, SubmitNodeCollector out, int light, AvatarRenderState state, float yRot, float xRot) {
        if (Bodies.isReading() || state.isInvisible || !isOurs(state) || !Reka.cosmetics.wearsSomething()) return;
        ModelPart body = getParentModel().body, head = getParentModel().head;
        Model.Worn worn = new Model.Worn(); // The shapes are asked for later: each player has their own
        worn.setBody(body.x, body.y, body.z, body.xRot, body.yRot, body.zRot);
        worn.setHead(head.x, head.y, head.z, head.xRot, head.yRot, head.zRot);
        worn.setCape(state.capeFlap, state.capeLean, state.capeLean2);
        worn.hasChestplate = hasLayer(state.chestEquipment, EquipmentClientInfo.LayerType.HUMANOID);
        var level = Minecraft.getInstance().level;
        var player = level == null ? null : level.getEntity(state.id);
        OUTFIT.draw(Reka.cosmetics, state.id, Reka.time(), player != null && player.isSprinting(), state.isFallFlying,
            hasLayer(state.chestEquipment, EquipmentClientInfo.LayerType.WINGS), worn, Brush.worn(place, out, light));
    }

    /** True when a knife took the place of the sword. */
    public static boolean drawKnife(PlayerModel model, AvatarRenderState state, ItemStack item, HumanoidArm side, PoseStack place, SubmitNodeCollector out, int light) {
        Item knife = Reka.cosmetics.get(Slot.KNIFE), finish = Reka.cosmetics.get(Slot.FINISH);
        Tier tier = knife == null || !isOurs(state) ? null : Tier.ofSword(JavaGame.id(item));
        if (tier == null) return false;
        if (Bodies.isReading()) return true;
        ModelPart arm = side == HumanoidArm.LEFT ? model.leftArm : model.rightArm;
        Matrix hand = Knives.inHand(knife, Reka.cosmetics.knifeSize, Model.Worn.part(arm.x, arm.y, arm.z, arm.xRot, arm.yRot, arm.zRot), state.skin.model() == PlayerModelType.SLIM, side == HumanoidArm.LEFT);
        boolean isOwnHand = isSelf(state) && side == state.mainArm, isFar = state.distanceToCameraSq > 16 * 16;
        Joints joints = isOwnHand ? FirstPerson.HAND.handJoints() : null;
        Model shape = isFar ? Knives.simpleModel(knife, finish, tier) : Knives.model(knife, finish, tier);
        Brush.knife(place, out, light, null, item.hasFoil()).draw(shape.texture, shape.glows, true, corners -> shape.draw(0, hand, joints, corners));
        return true;
    }
}
