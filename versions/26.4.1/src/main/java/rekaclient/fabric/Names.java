package rekaclient.fabric;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.StringDecomposer;
import rekaclient.Reka;

/** Hides the name of the account in every text of the game. */
public final class Names {
    private Names() {}

    public static boolean isOn() { return Reka.mods != null && Reka.mods.nick.isOn() && Reka.game.playerName.length() >= 3; }
    public static String hide(String text) { return text == null || !isOn() ? text : Reka.mods.nick.hide(text); }

    public static FormattedCharSequence hide(FormattedCharSequence text) {
        if (!isOn()) return text;
        StringBuilder plain = new StringBuilder();
        List<Style> styles = new ArrayList<>(); // One for each char of the text
        text.accept((position, style, code) -> {
            plain.appendCodePoint(code);
            while (styles.size() < plain.length()) styles.add(style);
            return true;
        });
        String own = Reka.game.playerName;
        if (plain.indexOf(own) < 0) return text;
        String shown = Reka.mods.nick.hide(own);
        return out -> {
            int at = 0;
            while (at < plain.length()) {
                Style style = styles.get(at);
                if (plain.indexOf(own, at) == at) {
                    if (!StringDecomposer.iterateFormatted(shown, style, out)) return false;
                    at += own.length();
                } else {
                    int code = plain.codePointAt(at);
                    if (!out.accept(at, style, code)) return false;
                    at += Character.charCount(code);
                }
            }
            return true;
        };
    }

    public static float width(FormattedCharSequence text) { return Minecraft.getInstance().font.getSplitter().stringWidth(text); }
}
