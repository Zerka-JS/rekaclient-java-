package rekaclient.draw;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.InflaterInputStream;
import rekaclient.cosmetics.Image;
import rekaclient.cosmetics.Texture;

/** The letters and the icons, all in one picture. See tools/make-atlas. */
final class Atlas {
    static final class Piece {
        int x, y, width, height;
        float left, top, advance; // For the letters
    }

    static final class Font {
        boolean isBold;
        int size, ascent;
        final Piece[] letters = new Piece[0x2300];

        /** Letters that we do not have become the nearest one, then a question mark. */
        Piece letter(char letter) {
            if (letter < letters.length && letters[letter] != null) return letters[letter];
            String plain = java.text.Normalizer.normalize(String.valueOf(letter), java.text.Normalizer.Form.NFKD);
            char first = plain.charAt(0);
            return first < letters.length && letters[first] != null ? letters[first] : letters['?'];
        }
    }

    private static Atlas instance;

    final Texture texture;
    final List<Font> fonts = new ArrayList<>();
    final Map<String, Piece> icons = new HashMap<>();

    static Atlas get() {
        if (instance == null) instance = new Atlas();
        return instance;
    }

    private Atlas() {
        try (InputStream file = Atlas.class.getResourceAsStream("/assets/rekaclient/ui/atlas.bin");
             DataInputStream in = new DataInputStream(new BufferedInputStream(new InflaterInputStream(file), 1 << 16))) {
            int width = in.readUnsignedShort(), height = in.readUnsignedShort();
            for (int left = in.readUnsignedShort(); left > 0; left--) {
                Font font = new Font();
                font.isBold = in.readBoolean();
                font.size = in.readUnsignedByte();
                font.ascent = in.readUnsignedByte();
                in.readUnsignedByte();
                for (int letters = in.readUnsignedShort(); letters > 0; letters--) {
                    int code = in.readUnsignedShort();
                    Piece piece = new Piece();
                    piece.x = in.readUnsignedShort();
                    piece.y = in.readUnsignedShort();
                    piece.width = in.readUnsignedByte();
                    piece.height = in.readUnsignedByte();
                    piece.left = in.readByte();
                    piece.top = in.readByte();
                    piece.advance = in.readFloat();
                    font.letters[code] = piece;
                }
                if (font.letters['?'] != null) fonts.add(font); // The largest one only exists in bold
            }
            for (int left = in.readUnsignedShort(); left > 0; left--) {
                byte[] name = new byte[in.readUnsignedByte()];
                in.readFully(name);
                Piece piece = new Piece();
                piece.x = in.readUnsignedShort();
                piece.y = in.readUnsignedShort();
                piece.width = in.readUnsignedShort();
                piece.height = in.readUnsignedShort();
                icons.put(new String(name, "UTF-8"), piece);
            }
            byte[] opacity = new byte[width * height];
            in.readFully(opacity);
            Image image = new Image(width, height);
            for (int i = 0; i < opacity.length; i++) image.pixels[i] = opacity[i] << 24 | 0xffffff;
            texture = new Texture(image, true);
        } catch (IOException e) {
            throw new IllegalStateException("The letters of the menu cannot be read", e);
        }
    }

    /** The smallest one that is large enough. */
    Font font(float size, boolean isBold) {
        Font best = null;
        for (Font font : fonts) if (font.isBold == isBold && (best == null || best.size < size - 0.5f)) best = font;
        if (best.size < size - 0.5f && !isBold) return font(size, true);
        return best;
    }
}
