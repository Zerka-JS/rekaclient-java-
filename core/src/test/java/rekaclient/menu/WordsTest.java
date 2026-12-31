package rekaclient.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import rekaclient.FakeGame;
import rekaclient.Reka;
import rekaclient.module.Module;
import rekaclient.module.Option;

/** Every text of the menu exists in French. The names of the mods stay as they are, as in the Bedrock version. */
@Execution(ExecutionMode.SAME_THREAD)
class WordsTest {
    private static final Pattern CALL = Pattern.compile("(?:ui\\.write|Words\\.of|Reka\\.notify)\\(([^;]*)"), TEXT = Pattern.compile("\"((?:[^\"\\\\]|\\\\.)*)\"");

    @TempDir Path folder;

    private static void add(Set<String> texts, String text) {
        if (Pattern.compile("[A-Za-z]{2}").matcher(text).find()) texts.add(text);
    }

    @Test
    void everythingIsInFrench() throws IOException {
        Reka.start(new FakeGame(folder));
        Set<String> texts = new TreeSet<>(), names = new TreeSet<>();
        List<Module> modules = new ArrayList<>(Reka.mods.all());
        modules.add(Reka.mods.menu);
        for (Module module : modules) {
            names.add(module.name);
            add(texts, module.description);
            for (Option option : module.options) {
                add(texts, option.name);
                add(texts, option.description);
                if (option instanceof Option.Choice && option != Reka.mods.menu.config) for (String value : ((Option.Choice) option).values) add(texts, value);
                if (option instanceof Option.Action) add(texts, ((Option.Action) option).label);
            }
        }
        // And the ones that are written in the code
        try (Stream<Path> files = Files.walk(Paths.get("src/main/java/rekaclient"))) {
            for (Path file : files.filter(file -> file.toString().endsWith(".java")).collect(Collectors.toList())) {
                String code = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
                for (Matcher call = CALL.matcher(code); call.find();) for (Matcher text = TEXT.matcher(call.group(1)); text.find();) if (text.group(1).matches("[A-Z{1].*")) add(texts, text.group(1));
                for (Matcher list = Pattern.compile("String\\[\\] (?:names|FILTERS|help)[^;]*").matcher(code); list.find();) for (Matcher text = TEXT.matcher(list.group()); text.find();) if (text.group(1).matches("[A-Z].*")) add(texts, text.group(1));
            }
        }
        List<String> missing = texts.stream().filter(text -> !Words.isKnown(text) && !names.contains(text)).collect(Collectors.toList());
        if (System.getProperty("pictures") != null) Files.write(Paths.get(System.getProperty("pictures"), "missing.txt"), missing);
        assertEquals("", String.join("\n", missing));
        assertTrue(texts.size() > 300);
    }
}
