package rekaclient.module;

/** Colors in the texts of the player: {red} and the others become the signs of the game. */
public final class Colored {
    private static final String[][] TAGS = {{"{black}", "0"}, {"{blue}", "9"}, {"{green}", "a"}, {"{cyan}", "b"}, {"{red}", "c"}, {"{purple}", "5"}, {"{pink}", "d"},
        {"{orange}", "6"}, {"{gray}", "7"}, {"{yellow}", "e"}, {"{white}", "f"}, {"{reset}", "r"}};

    private Colored() {}

    public static String read(String text) {
        if (text.indexOf('{') < 0) return text;
        for (String[] tag : TAGS) text = text.replace(tag[0], '\u00a7' + tag[1]);
        return text;
    }

    /** Without any color. */
    public static String plain(String text) {
        if (text.indexOf('\u00a7') < 0) return text;
        StringBuilder plain = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == '\u00a7' && i + 1 < text.length()) i++;
            else plain.append(text.charAt(i));
        }
        return plain.toString();
    }
}
