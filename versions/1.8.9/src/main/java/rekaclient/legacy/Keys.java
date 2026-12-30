package rekaclient.legacy;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import org.lwjgl.input.Keyboard;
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
        for (char letter = 'A'; letter <= 'Z'; letter++) add(Keyboard.getKeyIndex(String.valueOf(letter)), Key.valueOf(String.valueOf(letter)));
        for (int i = 1; i <= 12; i++) add(Keyboard.getKeyIndex("F" + i), Key.valueOf("F" + i));
        for (int i = 0; i < 10; i++) {
            add(Keyboard.getKeyIndex(String.valueOf(i)), Key.valueOf("D" + i));
            add(Keyboard.getKeyIndex("NUMPAD" + i), Key.valueOf("KP_" + i));
        }
        add(Keyboard.KEY_ESCAPE, Key.ESCAPE);
        add(Keyboard.KEY_GRAVE, Key.GRAVE);
        add(Keyboard.KEY_MINUS, Key.MINUS);
        add(Keyboard.KEY_EQUALS, Key.EQUAL);
        add(Keyboard.KEY_BACK, Key.BACKSPACE);
        add(Keyboard.KEY_TAB, Key.TAB);
        add(Keyboard.KEY_LBRACKET, Key.LEFT_BRACKET);
        add(Keyboard.KEY_RBRACKET, Key.RIGHT_BRACKET);
        add(Keyboard.KEY_RETURN, Key.ENTER);
        add(Keyboard.KEY_CAPITAL, Key.CAPS_LOCK);
        add(Keyboard.KEY_SEMICOLON, Key.SEMICOLON);
        add(Keyboard.KEY_APOSTROPHE, Key.APOSTROPHE);
        add(Keyboard.KEY_BACKSLASH, Key.BACKSLASH);
        add(Keyboard.KEY_LSHIFT, Key.LEFT_SHIFT);
        add(Keyboard.KEY_COMMA, Key.COMMA);
        add(Keyboard.KEY_PERIOD, Key.PERIOD);
        add(Keyboard.KEY_SLASH, Key.SLASH);
        add(Keyboard.KEY_RSHIFT, Key.RIGHT_SHIFT);
        add(86, Key.OTHER); // Between the left shift and the W of a French keyboard
        add(Keyboard.KEY_LCONTROL, Key.LEFT_CONTROL);
        add(Keyboard.KEY_LMENU, Key.LEFT_ALT);
        add(Keyboard.KEY_LMETA, Key.LEFT_SUPER);
        add(Keyboard.KEY_SPACE, Key.SPACE);
        add(Keyboard.KEY_RMETA, Key.RIGHT_SUPER);
        add(Keyboard.KEY_RMENU, Key.RIGHT_ALT);
        add(Keyboard.KEY_APPS, Key.MENU);
        add(Keyboard.KEY_RCONTROL, Key.RIGHT_CONTROL);
        add(Keyboard.KEY_INSERT, Key.INSERT);
        add(Keyboard.KEY_DELETE, Key.DELETE);
        add(Keyboard.KEY_HOME, Key.HOME);
        add(Keyboard.KEY_END, Key.END);
        add(Keyboard.KEY_PRIOR, Key.PAGE_UP);
        add(Keyboard.KEY_NEXT, Key.PAGE_DOWN);
        add(Keyboard.KEY_UP, Key.UP);
        add(Keyboard.KEY_DOWN, Key.DOWN);
        add(Keyboard.KEY_LEFT, Key.LEFT);
        add(Keyboard.KEY_RIGHT, Key.RIGHT);
        add(Keyboard.KEY_SCROLL, Key.SCROLL_LOCK);
        add(Keyboard.KEY_PAUSE, Key.PAUSE);
        add(Keyboard.KEY_NUMLOCK, Key.NUM_LOCK);
        add(Keyboard.KEY_DECIMAL, Key.KP_DECIMAL);
        add(Keyboard.KEY_DIVIDE, Key.KP_DIVIDE);
        add(Keyboard.KEY_MULTIPLY, Key.KP_MULTIPLY);
        add(Keyboard.KEY_SUBTRACT, Key.KP_SUBTRACT);
        add(Keyboard.KEY_ADD, Key.KP_ADD);
        add(Keyboard.KEY_NUMPADENTER, Key.KP_ENTER);
    }

    private Keys() {}

    static Key of(int code) { return KEYS.getOrDefault(code, Key.NONE); }

    /** In the settings of the game, the buttons of the mouse start at -100. */
    static Key ofSetting(int code) { return code < 0 ? Key.mouse(code + 100) : of(code); }

    /** -1 when the game does not know it. */
    static int code(Key key) { return CODES.getOrDefault(key, -1); }
}
