package rekaclient.legacy;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.render.BufferBuilder;
import rekaclient.Reka;
import rekaclient.cosmetics.Colors;

/** The names above the players. */
public final class NameColors {
    private NameColors() {}

    public static BufferBuilder back(BufferBuilder out, float red, float green, float blue, float alpha, Operation<BufferBuilder> original) {
        if (!Reka.mods.nametag.isOn()) return original.call(out, red, green, blue, alpha);
        int color = Reka.mods.nametag.background.get();
        return original.call(out, Colors.red(color) / 255f, Colors.green(color) / 255f, Colors.blue(color) / 255f, Colors.alpha(color) / 255f);
    }

    /** The game draws the name twice: a faint one through the blocks, and the real one. */
    public static int text(int usual) {
        if (!Reka.mods.nametag.isOn()) return usual;
        int color = Colors.fade(Reka.mods.nametag.text.get(), Colors.alpha(usual) / 255f);
        return Colors.alpha(color) < 4 ? color & 0xffffff | 0x04000000 : color; // The game takes no opacity at all for a full one
    }
}
