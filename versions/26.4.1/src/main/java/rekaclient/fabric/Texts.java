package rekaclient.fabric;

import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import rekaclient.draw.Canvas;

/** The texts of the game, with their colors as codes: our letters understand these. */
final class Texts {
    private Texts() {}

    static String coded(Component text) {
        StringBuilder result = new StringBuilder();
        String[] last = {""};
        text.visit((style, part) -> {
            StringBuilder codes = new StringBuilder("§r");
            if (style.getColor() != null) codes.append('§').append(Canvas.code(style.getColor().getValue()));
            if (style.isBold()) codes.append("§l");
            if (!codes.toString().equals(last[0]) && !(last[0].isEmpty() && codes.length() == 2)) result.append(codes);
            last[0] = codes.toString();
            result.append(part);
            return Optional.empty();
        }, "", Style.EMPTY);
        return result.toString();
    }
}
