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

    /** From 0, as in every version of the game. */
    public static Key mouse(int button) { return button >= 0 && button < 8 ? values()[MOUSE_LEFT.ordinal() + button] : NONE; }
}
