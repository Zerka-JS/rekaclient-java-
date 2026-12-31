package rekaclient.menu;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import rekaclient.Reka;

/** The texts of the menu in the language of the game. The English text is the key. */
public final class Words {
    private static final Map<String, String> FRENCH = new HashMap<>();

    static {
        try (InputStream file = Words.class.getResourceAsStream("/assets/rekaclient/ui/fr.tsv")) {
            if (file != null) {
                BufferedReader reader = new BufferedReader(new InputStreamReader(file, StandardCharsets.UTF_8));
                for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                    int separator = line.indexOf('\t');
                    if (separator > 0) FRENCH.put(line.substring(0, separator), line.substring(separator + 1));
                }
            }
        } catch (IOException e) {
            System.err.println("[RekaClient] Cannot read the translations: " + e);
        }
    }

    private Words() {}

    public static String of(String english) {
        if (!Reka.mods.menu.isFrench()) return english;
        String french = FRENCH.get(english);
        return french == null ? english : french;
    }

    /** With a value in the place of {}. */
    public static String of(String english, Object value) { return of(english).replace("{}", String.valueOf(value)); }

    static boolean isKnown(String english) { return FRENCH.containsKey(english); }
}
