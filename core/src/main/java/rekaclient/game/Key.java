package rekaclient.game;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** The keys and the buttons of the mouse. Each version of the game has its own numbers for them. */
public enum Key {
    NONE, ESCAPE, F1, F2, F3, F4, F5, F6, F7, F8, F9, F10, F11, F12,
    GRAVE("`"), D1("1"), D2("2"), D3("3"), D4("4"), D5("5"), D6("6"), D7("7"), D8("8"), D9("9"), D0("0"), MINUS("-"), EQUAL("="), BACKSPACE,
    TAB, Q, W, E, R, T, Y, U, I, O, P, LEFT_BRACKET("["), RIGHT_BRACKET("]"), ENTER,
    CAPS_LOCK("CAPS"), A, S, D, F, G, H, J, K, L, SEMICOLON(";"), APOSTROPHE("'"), BACKSLASH("\\"),
    LEFT_SHIFT("L-SHIFT"), Z, X, C, V, B, N, M, COMMA(","), PERIOD("."), SLASH("/"), RIGHT_SHIFT("R-SHIFT"), OTHER("<"),
    LEFT_CONTROL("L-CTRL"), LEFT_ALT("L-ALT"), LEFT_SUPER("L-WIN"), SPACE, RIGHT_SUPER("R-WIN"), RIGHT_ALT("R-ALT"), MENU, RIGHT_CONTROL("R-CTRL"),
    INSERT, DELETE("DEL"), HOME, END, PAGE_UP("PG UP"), PAGE_DOWN("PG DOWN"), UP, DOWN, LEFT, RIGHT, SCROLL_LOCK("SCROLL"), PAUSE, NUM_LOCK("NUM"),
    KP_0("NUM 0"), KP_1("NUM 1"), KP_2("NUM 2"), KP_3("NUM 3"), KP_4("NUM 4"), KP_5("NUM 5"), KP_6("NUM 6"), KP_7("NUM 7"), KP_8("NUM 8"), KP_9("NUM 9"),
    KP_DECIMAL("NUM ."), KP_DIVIDE("NUM /"), KP_MULTIPLY("NUM *"), KP_SUBTRACT("NUM -"), KP_ADD("NUM +"), KP_ENTER("NUM ENTER"),
    MOUSE_LEFT("LMB"), MOUSE_RIGHT("RMB"), MOUSE_MIDDLE("MMB"), MOUSE_4("MOUSE 4"), MOUSE_5("MOUSE 5"), MOUSE_6("MOUSE 6"), MOUSE_7("MOUSE 7"), MOUSE_8("MOUSE 8");

    private static final Map<String, Key> NAMES = new HashMap<>();
    private final String label;

    static { for (Key key : values()) NAMES.put(key.name(), key); }

    Key() { label = null; }
    Key(String label) { this.label = label; }

    /** On an American keyboard. See Game.label(). */
    public String label() { return this == NONE ? "-" : label != null ? label : name(); }

    public boolean isMouse() { return ordinal() >= MOUSE_LEFT.ordinal(); }

    public static Key find(String name) {
        Key key = NAMES.get(name.trim().toUpperCase(Locale.ROOT));
        return key == null ? NONE : key;
    }

    /** From the numbers that Windows gives to the keys. The letters are the ones that are written on the keyboard of the player. */
    public static Key windows(int code, Game game) {
        if (code >= 'A' && code <= 'Z') {
            for (Key key : values()) if (!key.isMouse() && key != NONE && game.label(key).equalsIgnoreCase(String.valueOf((char) code))) return key;
            return find(String.valueOf((char) code));
        }
        if (code >= '0' && code <= '9') return code == '0' ? D0 : values()[D1.ordinal() + code - '1'];
        if (code >= 0x60 && code <= 0x69) return values()[KP_0.ordinal() + code - 0x60];
        if (code >= 0x70 && code <= 0x7b) return values()[F1.ordinal() + code - 0x70];
        switch (code) {
            case 0x08: return BACKSPACE;
            case 0x09: return TAB;
            case 0x0d: return ENTER;
            case 0x10: case 0xa0: return LEFT_SHIFT;
            case 0x11: case 0xa2: return LEFT_CONTROL;
            case 0x12: case 0xa4: return LEFT_ALT;
            case 0xa1: return RIGHT_SHIFT;
            case 0xa3: return RIGHT_CONTROL;
            case 0xa5: return RIGHT_ALT;
            case 0x13: return PAUSE;
            case 0x14: return CAPS_LOCK;
            case 0x20: return SPACE;
            case 0x21: return PAGE_UP;
            case 0x22: return PAGE_DOWN;
            case 0x23: return END;
            case 0x24: return HOME;
            case 0x25: return LEFT;
            case 0x26: return UP;
            case 0x27: return RIGHT;
            case 0x28: return DOWN;
            case 0x2d: return INSERT;
            case 0x2e: return DELETE;
            case 0x5b: return LEFT_SUPER;
            case 0x5c: return RIGHT_SUPER;
            case 0x5d: return MENU;
            case 0x6a: return KP_MULTIPLY;
            case 0x6b: return KP_ADD;
            case 0x6d: return KP_SUBTRACT;
            case 0x6e: return KP_DECIMAL;
            case 0x6f: return KP_DIVIDE;
            case 0x90: return NUM_LOCK;
            case 0x91: return SCROLL_LOCK;
            case 0xba: return SEMICOLON;
            case 0xbb: return EQUAL;
            case 0xbc: return COMMA;
            case 0xbd: return MINUS;
            case 0xbe: return PERIOD;
            case 0xbf: return SLASH;
            case 0xc0: return GRAVE;
            case 0xdb: return LEFT_BRACKET;
            case 0xdc: return BACKSLASH;
            case 0xdd: return RIGHT_BRACKET;
            case 0xde: return APOSTROPHE;
            case 0xe2: return OTHER;
            default: return NONE;
        }
    }

    /** From 0, as in every version of the game. */
    public static Key mouse(int button) { return button >= 0 && button < 8 ? values()[MOUSE_LEFT.ordinal() + button] : NONE; }
}
