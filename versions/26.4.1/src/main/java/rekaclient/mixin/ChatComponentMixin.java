package rekaclient.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.multiplayer.chat.GuiMessageSource;
import net.minecraft.client.multiplayer.chat.GuiMessageTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MessageSignature;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rekaclient.Reka;
import rekaclient.fabric.Interface;

@Mixin(ChatComponent.class)
abstract class ChatComponentMixin {
    @Shadow @Final private Minecraft minecraft;
    @Shadow @Final private List<GuiMessage> allMessages;
    @Shadow protected abstract void refreshTrimmedMessages();
    @Shadow protected abstract int getWidth();
    @Shadow protected abstract int getHeight();

    /** The same message again only makes the number after it go up. */
    @WrapMethod(method = "addMessage")
    private void reka$hear(Component text, MessageSignature signature, GuiMessageSource source, GuiMessageTag tag, Operation<Void> original) {
        String plain = text.getString();
        int count = Reka.mods.compactChat.count(plain);
        if (count > 1 && !allMessages.isEmpty()) {
            allMessages.removeFirst();
            refreshTrimmedMessages();
            text = text.copy().append(Component.literal(Reka.mods.compactChat.suffix(count)));
        }
        original.call(text, signature, source, tag);
        Reka.hear(plain);
    }

    @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;IILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;)V", at = @At("HEAD"))
    private void reka$move(ChatComponent.ChatGraphicsAccess graphics, int screenHeight, int ticks, ChatComponent.DisplayMode mode, CallbackInfo info) {
        graphics.updatePose(pose -> Interface.move(Reka.mods.chat, pose, 0, screenHeight - 40 - getHeight(), getWidth() + 12, getHeight()));
    }

    @ModifyVariable(method = "extractRenderState(Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;IILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;)V", at = @At("STORE"), name = "backgroundOpacity")
    private float reka$clear(float opacity) { return Reka.mods.clearChat.isOn() ? 0 : opacity; }
}
