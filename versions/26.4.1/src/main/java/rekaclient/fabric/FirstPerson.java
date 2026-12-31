package rekaclient.fabric;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import rekaclient.Reka;
import rekaclient.cosmetics.KnifeHand;
import rekaclient.cosmetics.Slot;
import rekaclient.cosmetics.Tier;

/** The hands of the player, in front of the camera. */
public final class FirstPerson {
    static final KnifeHand HAND = new KnifeHand();
    private static final KnifeHand.Input INPUT = new KnifeHand.Input();
    private static LocalPlayer last;

    private FirstPerson() {}

    /** Once for each picture, before the game looks at the hands. */
    static void update(LocalPlayer player, float ticks, boolean isPaused) {
        if (player != last) HAND.reset();
        last = player;
        if (player == null) return;
        var hands = player.firstPersonHandsAndItems();
        ItemStack shown = hands.mainHandItem, held = player.getMainHandItem();
        INPUT.knife = Reka.cosmetics.get(Slot.KNIFE);
        INPUT.finish = Reka.cosmetics.get(Slot.FINISH);
        INPUT.tier = INPUT.knife == null || shown.isEmpty() ? null : Tier.ofSword(JavaGame.id(shown));
        INPUT.isHeld = shown.getItem() == held.getItem();
        // The slot of what is shown: it only changes with it. A sword that wears out, or that the server sends again, is still the same one.
        if (INPUT.isHeld) INPUT.slot = player.getInventory().getSelectedSlot();
        INPUT.raised = Mth.lerp(ticks, hands.oMainHandHeight, hands.mainHandHeight);
        var swing = player.getCurrentSwing();
        INPUT.isSwinging = player.isSwinging() && swing != null && swing.hand() == InteractionHand.MAIN_HAND;
        INPUT.swingTime = player.swingState.ticks;
        INPUT.wantsInspect = Reka.wantsInspect(player.isShiftKeyDown() && !player.isPassenger() && !player.getAbilities().flying);
        INPUT.isGuarding = player.isUsingItem() && player.getUsedItemHand() == InteractionHand.MAIN_HAND && player.getUseItem().getUseAnimation() == ItemUseAnimation.BLOCK
            || isBlockHitting(player, held);
        INPUT.isOtherHandFree = player.getOffhandItem().isEmpty() && hands.offHandItem.isEmpty();
        INPUT.holdsLikeCs = Reka.cosmetics.holdsLikeCs;
        INPUT.fov = Reka.cosmetics.handFov;
        INPUT.size = Reka.cosmetics.knifeSize;
        INPUT.hasTrail = Reka.mods.animations.hasTrail();
        INPUT.trailColor = Reka.mods.animations.trailColor();
        HAND.update(Reka.time(), isPaused, INPUT);
    }

    /** The sword goes up with the right button, as in the old versions. */
    static boolean isBlockHitting(LocalPlayer player, ItemStack held) {
        return Reka.mods.blockHit.isOn() && Minecraft.getInstance().options.keyUse.isDown() && Tier.ofSword(JavaGame.id(held)) != null && !player.isUsingItem();
    }

    /** For the swords of the game: as when they could block. */
    public static void guard(PoseStack place, int side) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !isBlockHitting(player, player.getMainHandItem())) return;
        place.translate(side * -0.14142136f, 0.08f, 0.14142136f);
        place.rotateDegrees(Axis.XP, -102.25f);
        place.rotateDegrees(Axis.YP, side * 13.365f);
        place.rotateDegrees(Axis.ZP, side * 78.05f);
    }

    public static boolean isHidden() { return Reka.mods.zoom.hidesHand() || !Reka.mods.rendering.shows(Reka.mods.rendering.hand); }

    /** What the mods do to the hand, before anything is drawn in it. */
    public static void move(PoseStack place, boolean isLeft) {
        var mod = Reka.mods.viewModel;
        if (!mod.isOn()) return;
        float side = isLeft ? -1 : 1;
        place.translate(side * mod.moveX.value, mod.moveY.value, mod.moveZ.value);
        // Around the place where the items are
        place.translate(side * 0.56f, -0.52f, -0.72f);
        place.rotateDegrees(Axis.YP, side * mod.turnY.value);
        place.rotateDegrees(Axis.XP, mod.turnX.value);
        place.rotateDegrees(Axis.ZP, side * mod.turnZ.value);
        place.scale(mod.scaleX.value, mod.scaleY.value, mod.scaleZ.value);
        place.translate(side * -0.56f, 0.52f, 0.72f);
    }

    /** True when the knife took the place of the sword. */
    public static boolean drawKnife(AvatarRenderState player, ItemStack item, PoseStack place, SubmitNodeCollector out, int light) {
        if (!HAND.isShown()) return false;
        KnifeHand.Arms arms = new KnifeHand.Arms();
        boolean isLeft = player.mainArm == HumanoidArm.LEFT;
        arms.areShown = !player.isInvisible;
        arms.isSlim = player.skin.model() == PlayerModelType.SLIM;
        arms.isMirrored = isLeft;
        arms.hasSleeve = isLeft ? player.showLeftSleeve : player.showRightSleeve;
        arms.hasOtherSleeve = isLeft ? player.showRightSleeve : player.showLeftSleeve;
        HAND.draw(arms, Brush.knife(place, out, light, player.skin.body().texturePath(), item.hasFoil()));
        return true;
    }
}
