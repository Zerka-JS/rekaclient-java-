package rekaclient.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.List;
import net.minecraft.class_0_686;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.client.gui.hud.ChatHudLine;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import rekaclient.Reka;

@Mixin(ChatHud.class)
abstract class ChatHudMixin {
    @Shadow @Final private MinecraftClient client;
    @Shadow @Final private List<ChatHudLine> messages;

    @Shadow public abstract void reset();
    @Shadow public abstract int getWidth();
    @Shadow public abstract int getHeight();

    /** The same message again only makes the number after it go up. */
    @WrapMethod(method = "addMessage(Lnet/minecraft/text/Text;I)V")
    private void reka$hear(Text text, int id, Operation<Void> original) {
        String plain = text.method_0_5147();
        int count = Reka.mods.compactChat.count(plain);
        if (count > 1 && !messages.isEmpty()) {
            messages.remove(0);
            reset();
            text = text.copy().append(Reka.mods.compactChat.suffix(count));
        }
        original.call(text, id);
        Reka.hear(plain);
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE", ordinal = 0, target = "Lnet/minecraft/client/gui/hud/ChatHud;fill(IIIII)V"))
    private void reka$clear(int left, int top, int right, int bottom, int color, Operation<Void> original) { if (!Reka.mods.clearChat.isOn()) original.call(left, top, right, bottom, color); }

    /** The links are where the text is, wherever the player put it. The mouse is in real pixels, and starts at the bottom. */
    @WrapMethod(method = "method_1816")
    private Text reka$find(int x, int y, Operation<Text> original) {
        class_0_686 size = new class_0_686(client);
        float scale = size.method_0_2463(), wide = getWidth() + 6, tall = getHeight(), top = size.method_0_2460() - 28 - tall;
        float[] place = Reka.mods.chat.place(0, top * scale, wide * scale, tall * scale, client.field_0_2581, client.field_0_2582);
        if (place == null) return original.call(x, y);
        float fromTop = (client.field_0_2582 - y - place[1]) / place[2] + top * scale;
        return original.call(Math.round((x - place[0]) / place[2]), Math.round(client.field_0_2582 - fromTop));
    }
}
