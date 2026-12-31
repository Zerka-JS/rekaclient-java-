package rekaclient.legacy;

import net.minecraft.client.GlStateManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.entity.PlayerModelPart;
import net.minecraft.item.ItemStack;
import net.minecraft.util.UseAction;
import net.minecraft.util.hit.HitResult;
import rekaclient.Reka;
import rekaclient.cosmetics.KnifeHand;
import rekaclient.cosmetics.Slot;
import rekaclient.cosmetics.Tier;
import rekaclient.mixin.HeldItemRendererAccess;
import rekaclient.mods.Scenery;

/** The hand of the player, in front of the camera. */
public final class FirstPerson {
    static final KnifeHand HAND = new KnifeHand();
    private static final KnifeHand.Input INPUT = new KnifeHand.Input();
    private static ClientPlayerEntity last;

    private FirstPerson() {}

    /** Once for each picture, before the game looks at the hand. */
    static void update(ClientPlayerEntity player, float ticks, boolean isPaused) {
        if (player != last) HAND.reset();
        last = player;
        if (player == null) return;
        HeldItemRendererAccess hands = (HeldItemRendererAccess) MinecraftClient.getInstance().getHeldItemRenderer();
        ItemStack shown = hands.reka$item(), held = player.inventory.getMainHandStack();
        INPUT.knife = Reka.cosmetics.get(Slot.KNIFE);
        INPUT.finish = Reka.cosmetics.get(Slot.FINISH);
        INPUT.tier = INPUT.knife == null || shown == null ? null : Tier.ofSword(Names.of(shown));
        INPUT.isHeld = shown == held || shown != null && held != null && shown.getItem() == held.getItem();
        // The slot of what is shown: it only changes with it. A sword that wears out, or that the server sends again, is still the same one.
        if (INPUT.isHeld) INPUT.slot = player.inventory.selectedSlot;
        INPUT.raised = hands.reka$heightBefore() + (hands.reka$height() - hands.reka$heightBefore()) * ticks;
        INPUT.isSwinging = player.handSwinging;
        INPUT.swingTime = player.handSwingTicks;
        INPUT.wantsInspect = Reka.wantsInspect(player.isSneaking() && !player.hasVehicle() && !player.abilities.flying);
        INPUT.isGuarding = isGuarding();
        INPUT.isOtherHandFree = true;
        INPUT.holdsLikeCs = Reka.cosmetics.holdsLikeCs;
        INPUT.fov = Reka.cosmetics.handFov;
        INPUT.size = Reka.cosmetics.knifeSize;
        INPUT.hasTrail = Reka.mods.animations.hasTrail();
        INPUT.trailColor = Reka.mods.animations.trailColor();
        HAND.update(Reka.time(), isPaused, INPUT);
    }

    /** The sword is up, against the hits. */
    public static boolean isGuarding() {
        ClientPlayerEntity player = MinecraftClient.getInstance().player;
        return player.method_0_7990() > 0 && player.method_0_7989() != null && player.method_0_7989().getUseAction() == UseAction.field_8949;
    }

    private static boolean wasAttacking;

    /** The game forgets the clicks of a player who guards. The mod shows them, for this player only. */
    static void hitWhileGuarding(ClientPlayerEntity player, boolean isAttacking) {
        HitResult hit = MinecraftClient.getInstance().crosshairTarget;
        boolean starts = isAttacking && (!wasAttacking || hit != null && hit.type == HitResult.Type.field_1332 && !player.handSwinging);
        wasAttacking = isAttacking;
        if (!starts || !Reka.mods.blockHit.isOn() || !isGuarding()) return;
        player.handSwingTicks = -1;
        player.handSwinging = true;
    }

    public static boolean isHidden() { return Reka.mods.zoom.hidesHand() || !Reka.mods.rendering.shows(Reka.mods.rendering.hand); }

    /** What the mods do to the hand, before anything is drawn in it. */
    public static void move() {
        Scenery.ViewModel mod = Reka.mods.viewModel;
        if (!mod.isOn()) return;
        GlStateManager.method_4348(mod.moveX.value, mod.moveY.value, mod.moveZ.value);
        // Around the place where the items are
        GlStateManager.method_4348(0.56f, -0.52f, -0.72f);
        GlStateManager.method_4445(mod.turnY.value, 0, 1, 0);
        GlStateManager.method_4445(mod.turnX.value, 1, 0, 0);
        GlStateManager.method_4445(mod.turnZ.value, 0, 0, 1);
        GlStateManager.method_4384(mod.scaleX.value, mod.scaleY.value, mod.scaleZ.value);
        GlStateManager.method_4348(-0.56f, 0.52f, 0.72f);
    }

    /** True when the knife took the place of the sword. */
    public static boolean drawKnife(ItemStack item) {
        ClientPlayerEntity player = MinecraftClient.getInstance().player;
        if (item == null || !HAND.isShown()) return false;
        KnifeHand.Arms arms = new KnifeHand.Arms();
        arms.areShown = !player.isInvisible();
        arms.isSlim = player.getModel().equals("slim");
        arms.hasSleeve = player.isPartVisible(PlayerModelPart.field_7570);
        arms.hasOtherSleeve = player.isPartVisible(PlayerModelPart.field_7568);
        HAND.draw(arms, Brush.knife(player.getSkinTexture(), item.hasGlint()));
        return true;
    }
}
