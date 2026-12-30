package rekaclient.module;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;

/** A text file with one part for each mod: [name], then lines such as "option = value". */
public final class Settings {
    public static final class Section {
        private final Map<String, String> values = new LinkedHashMap<>();

        public void put(String name, String value) { values.put(name, value); }
        /** Null when it is not in the file. */
        public String get(String name) { return values.get(name); }
        public String get(String name, String usual) { return values.containsKey(name) ? values.get(name) : usual; }
        public boolean is(String name) { return "1".equals(values.get(name)); }
    }

    private final Map<String, Section> sections = new LinkedHashMap<>();

    public Section section(String name) { return sections.computeIfAbsent(name, key -> new Section()); }

    public static Settings parse(String text) {
        Settings settings = new Settings();
        Section section = settings.section("");
        for (String line : text.split("\r?\n")) {
            int separator = line.indexOf(" = ");
            if (separator > 0) section.put(line.substring(0, separator), unescape(line.substring(separator + 3)));
            else if (line.startsWith("[") && line.endsWith("]")) section = settings.section(line.substring(1, line.length() - 1));
        }
        return settings;
    }

    /** "\\n" is a new line, and "\\\\" is "\\". */
    private static String unescape(String text) {
        if (text.indexOf('\\') < 0) return text;
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char letter = text.charAt(i);
            if (letter == '\\' && ++i < text.length()) letter = text.charAt(i) == 'n' ? '\n' : text.charAt(i);
            result.append(letter);
        }
        return result.toString();
    }

    @Override public String toString() {
        StringBuilder text = new StringBuilder();
        sections.forEach((name, section) -> {
            if (section.values.isEmpty()) return;
            text.append('[').append(name).append("]\n");
            section.values.forEach((option, value) -> text.append(option).append(" = ").append(value.replace("\\", "\\\\").replace("\r", "").replace("\n", "\\n")).append('\n'));
            text.append('\n');
        });
        return text.toString();
    }

    /** Null when there is no such file. */
    public static String read(Path file) {
        try {
            return Files.exists(file) ? new String(Files.readAllBytes(file), StandardCharsets.UTF_8) : null;
        } catch (IOException e) {
            System.err.println("[RekaClient] Cannot read " + file + ": " + e);
            return null;
        }
    }

    /** The old file stays whole until the new one is complete. */
    public static void write(Path file, String text) {
        try {
            Files.createDirectories(file.getParent());
            Path next = file.resolveSibling(file.getFileName() + ".new");
            Files.write(next, text.getBytes(StandardCharsets.UTF_8));
            Files.move(next, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            System.err.println("[RekaClient] Cannot write " + file + ": " + e);
        }
    }
}
