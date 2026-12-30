package rekaclient.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.scores.Objective;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import rekaclient.Reka;
import rekaclient.fabric.InGame;
import rekaclient.fabric.Interface;

@Mixin(Hud.class)
abstract class HudMixin {
    @Shadow private Component title;
    @Shadow private Component subtitle;
    @Shadow @Final private Minecraft minecraft;
    @Shadow protected abstract Font getFont();

    @WrapMethod(method = "extractRenderState")
    private void reka$draw(GuiGraphicsExtractor graphics, Operation<Void> original) {
        if (Reka.mods.rendering.shows(Reka.mods.rendering.hud)) original.call(graphics);
        if (!(minecraft.gui.screen() instanceof LevelLoadingScreen)) InGame.drawHud(graphics);
    }

    // ---------- What our mods replace

    @WrapMethod(method = "extractCrosshair")
    private void reka$drawCrosshair(GuiGraphicsExtractor graphics, Operation<Void> original) { if (!Reka.mods.crosshair.hidesGame()) original.call(graphics); }

    @WrapMethod(method = "extractEffects")
    private void reka$drawEffects(GuiGraphicsExtractor graphics, Operation<Void> original) { if (!Reka.mods.potions.hidesGame()) original.call(graphics); }

    @WrapMethod(method = "extractSubtitleOverlay")
    private void reka$drawCaptions(GuiGraphicsExtractor graphics, boolean isDeferred, Operation<Void> original) { if (!Reka.mods.captions.isOn()) original.call(graphics, isDeferred); }

    @WrapOperation(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/PlayerTabOverlay;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"))
    private void reka$drawPlayers(PlayerTabOverlay list, GuiGraphicsExtractor graphics, Operation<Void> original) { if (!Reka.mods.players.isOn()) original.call(list, graphics); }

    // ---------- What can go somewhere else

    @WrapMethod(method = "extractHotbarAndDecorations")
    private void reka$moveHotbar(GuiGraphicsExtractor graphics, Operation<Void> original) {
        graphics.pose().pushMatrix();
        Interface.move(Reka.mods.hotbarPart, graphics.pose(), graphics.guiWidth() / 2 - 91, graphics.guiHeight() - 50, 182, 50);
        original.call(graphics);
        graphics.pose().popMatrix();
    }

    @WrapMethod(method = "extractBossOverlay")
    private void reka$moveBossBar(GuiGraphicsExtractor graphics, Operation<Void> original) {
        graphics.pose().pushMatrix();
        Interface.move(Reka.mods.bossBar, graphics.pose(), graphics.guiWidth() / 2 - 91, 2, 182, 16);
        original.call(graphics);
        graphics.pose().popMatrix();
    }

    @WrapMethod(method = "extractTitle")
    private void reka$moveTitle(GuiGraphicsExtractor graphics, Operation<Void> original) {
        graphics.pose().pushMatrix();
        if (title != null) {
            int width = Math.max(getFont().width(title) * 4, subtitle == null ? 0 : getFont().width(subtitle) * 2);
            Interface.move(Reka.mods.title, graphics.pose(), (graphics.guiWidth() - width) / 2, graphics.guiHeight() / 2 - 40, width, 70);
        }
        original.call(graphics);
        graphics.pose().popMatrix();
    }

    @WrapMethod(method = "displayScoreboardSidebar")
    private void reka$moveScoreboard(GuiGraphicsExtractor graphics, Objective objective, Operation<Void> original) {
        if (Reka.mods.clearScoreboard.isOn()) return;
        graphics.pose().pushMatrix();
        if (Reka.mods.scoreboard.isOn()) {
            int[] size = Interface.sizeOf(objective, getFont()); // As the game counts it
            int bottom = graphics.guiHeight() / 2 + size[1] * 9 / 3;
            Interface.move(Reka.mods.scoreboard, graphics.pose(), graphics.guiWidth() - size[0] - 5, bottom - size[1] * 9 - 10, size[0] + 4, size[1] * 9 + 10);
        }
        original.call(graphics, objective);
        graphics.pose().popMatrix();
    }

    // ---------- The square around the chosen item

    @WrapOperation(method = "extractItemHotbar", at = @At(value = "INVOKE", ordinal = 1, target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lnet/minecraft/client/gui/GuiPipeline;Lnet/minecraft/resources/Identifier;IIII)V"))
    private void reka$slideSelection(GuiGraphicsExtractor graphics, GuiPipeline pipeline, Identifier sprite, int x, int y, int width, int height, Operation<Void> original) {
        int slot = minecraft.player.getInventory().getSelectedSlot();
        graphics.pose().pushMatrix();
        graphics.pose().translate((Reka.mods.hotbar.slot(slot) - slot) * 20, 0);
        original.call(graphics, pipeline, sprite, x, y, width, height);
        graphics.pose().popMatrix();
    }
}
