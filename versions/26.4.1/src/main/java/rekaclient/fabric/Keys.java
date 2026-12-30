package rekaclient.fabric;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import rekaclient.game.Key;

/** The numbers that this version of the game gives to the keys. */
final class Keys {
    private static final Map<Integer, Key> KEYS = new HashMap<>();
    private static final Map<Key, Integer> CODES = new EnumMap<>(Key.class);

    private static void add(int code, Key key) {
        KEYS.put(code, key);
        CODES.put(key, code);
    }

    static {
        for (int i = 0; i < 26; i++) add(InputConstants.KEY_A + i, Key.valueOf(String.valueOf((char) ('A' + i))));
        for (int i = 1; i <= 12; i++) add(InputConstants.KEY_F1 + i - 1, Key.valueOf("F" + i));
        for (int i = 0; i < 10; i++) {
            add(InputConstants.KEY_1 + i, Key.valueOf("D" + (i + 1) % 10));
            add(InputConstants.KEY_NUMPAD1 + i, Key.valueOf("KP_" + (i + 1) % 10));
        }
        add(InputConstants.KEY_ESCAPE, Key.ESCAPE);
        add(InputConstants.KEY_GRAVE, Key.GRAVE);
        add(InputConstants.KEY_MINUS, Key.MINUS);
        add(InputConstants.KEY_EQUALS, Key.EQUAL);
        add(InputConstants.KEY_BACKSPACE, Key.BACKSPACE);
        add(InputConstants.KEY_TAB, Key.TAB);
        add(InputConstants.KEY_LBRACKET, Key.LEFT_BRACKET);
        add(InputConstants.KEY_RBRACKET, Key.RIGHT_BRACKET);
        add(InputConstants.KEY_RETURN, Key.ENTER);
        add(InputConstants.KEY_CAPSLOCK, Key.CAPS_LOCK);
        add(InputConstants.KEY_SEMICOLON, Key.SEMICOLON);
        add(InputConstants.KEY_APOSTROPHE, Key.APOSTROPHE);
        add(InputConstants.KEY_BACKSLASH, Key.BACKSLASH);
        add(InputConstants.KEY_LSHIFT, Key.LEFT_SHIFT);
        add(InputConstants.KEY_COMMA, Key.COMMA);
        add(InputConstants.KEY_PERIOD, Key.PERIOD);
        add(InputConstants.KEY_SLASH, Key.SLASH);
        add(InputConstants.KEY_RSHIFT, Key.RIGHT_SHIFT);
        add(100, Key.OTHER); // Between the left shift and the W of a French keyboard
        add(InputConstants.KEY_LCONTROL, Key.LEFT_CONTROL);
        add(InputConstants.KEY_LALT, Key.LEFT_ALT);
        add(InputConstants.KEY_LGUI, Key.LEFT_SUPER);
        add(InputConstants.KEY_SPACE, Key.SPACE);
        add(InputConstants.KEY_RGUI, Key.RIGHT_SUPER);
        add(InputConstants.KEY_RALT, Key.RIGHT_ALT);
        add(101, Key.MENU);
        add(InputConstants.KEY_RCONTROL, Key.RIGHT_CONTROL);
        add(InputConstants.KEY_INSERT, Key.INSERT);
        add(InputConstants.KEY_DELETE, Key.DELETE);
        add(InputConstants.KEY_HOME, Key.HOME);
        add(InputConstants.KEY_END, Key.END);
        add(InputConstants.KEY_PAGEUP, Key.PAGE_UP);
        add(InputConstants.KEY_PAGEDOWN, Key.PAGE_DOWN);
        add(InputConstants.KEY_UP, Key.UP);
        add(InputConstants.KEY_DOWN, Key.DOWN);
        add(InputConstants.KEY_LEFT, Key.LEFT);
        add(InputConstants.KEY_RIGHT, Key.RIGHT);
        add(InputConstants.KEY_SCROLLLOCK, Key.SCROLL_LOCK);
        add(InputConstants.KEY_PAUSE, Key.PAUSE);
        add(InputConstants.KEY_NUMLOCK, Key.NUM_LOCK);
        add(99, Key.KP_DECIMAL);
        add(84, Key.KP_DIVIDE);
        add(InputConstants.KEY_MULTIPLY, Key.KP_MULTIPLY);
        add(86, Key.KP_SUBTRACT);
        add(InputConstants.KEY_ADD, Key.KP_ADD);
        add(InputConstants.KEY_NUMPADENTER, Key.KP_ENTER);
    }

    private Keys() {}

    static Key of(int code) { return KEYS.getOrDefault(code, Key.NONE); }

    /** In the game, the middle button comes before the right one. */
    static Key ofButton(int button) { return Key.mouse(button == 2 ? 2 : button == 3 ? 1 : button - 1); }

    static Key of(InputConstants.Key key) {
        return key.getType() == InputConstants.Type.MOUSE ? ofButton(key.getValue()) : key.getType() == InputConstants.Type.KEYBOARD ? of(key.getValue()) : Key.NONE;
    }

    /** -1 when the game does not know it. */
    static int code(Key key) { return CODES.getOrDefault(key, -1); }
}
