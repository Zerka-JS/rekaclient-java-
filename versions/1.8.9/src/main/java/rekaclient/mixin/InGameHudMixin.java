package rekaclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.class_0_686;
import net.minecraft.client.GlStateManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.TextRenderer;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardObjective;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rekaclient.Reka;
import rekaclient.legacy.InGame;
import rekaclient.legacy.Interface;

@Mixin(InGameHud.class)
abstract class InGameHudMixin {
    @Shadow @Final private MinecraftClient client;
    @Shadow private String title;
    @Shadow private String subtitle;

    @Shadow public abstract TextRenderer getTextRenderer();

    @WrapMethod(method = "render")
    private void reka$draw(float ticks, Operation<Void> original) {
        if (Reka.mods.rendering.shows(Reka.mods.rendering.hud)) original.call(ticks);
        else client.gameRenderer.method_0_3375(); // The place of the interface on the screen
        InGame.drawHud();
    }

    // ---------- What our mods replace

    @ModifyReturnValue(method = "method_1736", at = @At("RETURN"))
    private boolean reka$drawCrosshair(boolean isShown) { return isShown && !Reka.mods.crosshair.hidesGame(); }
    @WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/hud/PlayerListHud;render(ILnet/minecraft/scoreboard/Scoreboard;Lnet/minecraft/scoreboard/ScoreboardObjective;)V"))
    private void reka$drawPlayers(PlayerListHud list, int width, Scoreboard scoreboard, ScoreboardObjective objective, Operation<Void> original) { if (!Reka.mods.players.isOn()) original.call(list, width, scoreboard, objective); }

    // ---------- What can go somewhere else

    @Unique private void reka$withHotbar(Runnable work) {
        class_0_686 size = new class_0_686(client);
        GlStateManager.pushMatrix();
        Interface.move(Reka.mods.hotbarPart, size.method_0_2459() / 2 - 91, size.method_0_2460() - 50, 182, 50);
        work.run();
        GlStateManager.popMatrix();
    }
    @WrapMethod(method = "renderHotbar")
    private void reka$moveHotbar(class_0_686 size, float ticks, Operation<Void> original) { reka$withHotbar(() -> original.call(size, ticks)); }
    @WrapMethod(method = "renderStatusBars")
    private void reka$moveHearts(class_0_686 size, Operation<Void> original) { reka$withHotbar(() -> original.call(size)); }
    @WrapMethod(method = "renderMountJumpBar")
    private void reka$moveJump(class_0_686 size, int x, Operation<Void> original) { reka$withHotbar(() -> original.call(size, x)); }
    @WrapMethod(method = "renderExperienceBar")
    private void reka$moveExperience(class_0_686 size, int x, Operation<Void> original) { reka$withHotbar(() -> original.call(size, x)); }
    @WrapMethod(method = "renderHeldItemTooltip")
    private void reka$moveItemName(class_0_686 size, Operation<Void> original) { reka$withHotbar(() -> original.call(size)); }

    @WrapMethod(method = "method_0_2435")
    private void reka$moveBossBar(Operation<Void> original) {
        GlStateManager.pushMatrix();
        Interface.move(Reka.mods.bossBar, new class_0_686(client).method_0_2459() / 2 - 91, 2, 182, 16);
        original.call();
        GlStateManager.popMatrix();
    }

    /** The first one is the message above the hotbar, the next one is the title and the last one is the chat. */
    @Inject(method = "render", at = @At(value = "INVOKE", ordinal = 1, target = "Lnet/minecraft/client/GlStateManager;method_4348(FFF)V"))
    private void reka$moveTitle(CallbackInfo info) {
        class_0_686 size = new class_0_686(client);
        int width = Math.max(getTextRenderer().getWidth(title) * 4, getTextRenderer().getWidth(subtitle) * 2);
        Interface.move(Reka.mods.title, (size.method_0_2459() - width) / 2, size.method_0_2460() / 2 - 40, width, 70);
    }

    @WrapMethod(method = "renderScoreboardSidebar")
    private void reka$moveScoreboard(ScoreboardObjective objective, class_0_686 screen, Operation<Void> original) {
        if (Reka.mods.clearScoreboard.isOn()) return;
        GlStateManager.pushMatrix();
        if (Reka.mods.scoreboard.isOn()) {
            int[] size = Interface.sizeOf(objective, getTextRenderer()); // As the game counts it
            int bottom = screen.method_0_2460() / 2 + size[1] * 9 / 3;
            Interface.move(Reka.mods.scoreboard, screen.method_0_2459() - size[0] - 5, bottom - size[1] * 9 - 10, size[0] + 4, size[1] * 9 + 10);
        }
        original.call(objective, screen);
        GlStateManager.popMatrix();
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/hud/ChatHud;render(I)V"))
    private void reka$moveChat(ChatHud chat, int ticks, Operation<Void> original) {
        int height = new class_0_686(client).method_0_2460(), from = height - 48; // Where the game already is
        GlStateManager.method_4348(0, -from, 0);
        Interface.move(Reka.mods.chat, 0, height - 28 - chat.getHeight(), chat.getWidth() + 6, chat.getHeight());
        GlStateManager.method_4348(0, from, 0);
        original.call(chat, ticks);
    }

    // ---------- The square around the chosen item

    @WrapOperation(method = "renderHotbar", at = @At(value = "INVOKE", ordinal = 1, target = "Lnet/minecraft/client/gui/hud/InGameHud;method_1788(IIIIII)V"))
    private void reka$slideSelection(InGameHud hud, int x, int y, int u, int v, int width, int height, Operation<Void> original) {
        int slot = client.player.inventory.selectedSlot;
        GlStateManager.pushMatrix();
        GlStateManager.method_4348((Reka.mods.hotbar.slot(slot) - slot) * 20, 0, 0);
        original.call(hud, x, y, u, v, width, height);
        GlStateManager.popMatrix();
    }
}
