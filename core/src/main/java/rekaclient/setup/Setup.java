package rekaclient.setup;

import java.awt.GraphicsEnvironment;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.Base64;
import java.util.Locale;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.swing.JOptionPane;
import javax.swing.UIManager;

/** A double click on the jar adds "RekaClient" to the launcher of Minecraft. The other installations and the worlds stay as they are. */
public final class Setup {
    private static final boolean IS_FRENCH = Locale.getDefault().getLanguage().equals("fr");

    private Setup() {}

    /** Without a window: {@code java -jar rekaclient.jar <folder of the game>}. */
    public static void main(String[] args) {
        boolean hasWindow = args.length == 0 && !GraphicsEnvironment.isHeadless();
        String version = settings().getProperty("minecraft"), title = "RekaClient " + version;
        try {
            if (hasWindow) {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
                String question = IS_FRENCH ? "Ajouter RekaClient au launcher de Minecraft ?\nFerme d'abord le launcher. Tes mondes et tes réglages ne changent pas."
                    : "Add RekaClient to the launcher of Minecraft?\nClose the launcher first. Your worlds and your settings do not change.";
                if (JOptionPane.showConfirmDialog(null, question, title, JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE) != JOptionPane.OK_OPTION) return;
            }
            install(args.length > 0 ? Paths.get(args[0]) : gameFolder(), Paths.get(Setup.class.getProtectionDomain().getCodeSource().getLocation().toURI()));
            String done = IS_FRENCH ? "C'est prêt ! Ouvre le launcher de Minecraft, choisis « " + title + " » à côté du bouton Jouer, puis joue.\nDans le jeu, la touche K ouvre le menu."
                : "Done! Open the launcher of Minecraft, choose \"" + title + "\" next to the Play button, then play.\nIn the game, the K key opens the menu.";
            if (hasWindow) JOptionPane.showMessageDialog(null, done, title, JOptionPane.INFORMATION_MESSAGE);
            else System.out.println(done);
        } catch (Exception problem) {
            String text = (IS_FRENCH ? "L'installation n'a pas marché :\n" : "The installation did not work:\n") + (problem.getMessage() == null ? problem : problem.getMessage());
            if (hasWindow) JOptionPane.showMessageDialog(null, text, title, JOptionPane.ERROR_MESSAGE);
            else System.err.println(text);
            System.exit(1);
        }
    }

    static Path gameFolder() {
        String system = System.getProperty("os.name").toLowerCase(Locale.ROOT), home = System.getProperty("user.home");
        if (system.contains("win")) return Paths.get(System.getenv("APPDATA") == null ? home + "\\AppData\\Roaming" : System.getenv("APPDATA"), ".minecraft");
        return system.contains("mac") ? Paths.get(home, "Library", "Application Support", "minecraft") : Paths.get(home, ".minecraft");
    }

    static void install(Path game, Path jar) throws IOException {
        Properties settings = settings();
        String minecraft = settings.getProperty("minecraft"), id = "rekaclient-" + minecraft;
        // The launcher of the Microsoft Store has a file of its own
        Path[] lists = {game.resolve("launcher_profiles.json"), game.resolve("launcher_profiles_microsoft_store.json")};
        if (!Files.exists(lists[0]) && !Files.exists(lists[1]))
            throw new IOException(IS_FRENCH ? "Minecraft n'a pas été trouvé dans " + game + ".\nOuvre une fois le launcher de Minecraft, puis réessaie." : "Minecraft was not found in " + game + ".\nOpen the launcher of Minecraft once, then try again.");

        String address = settings.getProperty("description"), description;
        if (address.startsWith("/")) { // In this file
            try (InputStream file = Setup.class.getResourceAsStream(address)) { description = new String(read(file), StandardCharsets.UTF_8); }
        } else description = download(address);
        // A folder of its own for the mods: the ones of the other versions would stop the game
        Path mods = game.resolve("rekaclient").resolve(minecraft).resolve("mods").toAbsolutePath();
        Files.createDirectories(mods);
        Path target = mods.resolve("rekaclient.jar");
        if (!Files.exists(target) || !Files.isSameFile(jar, target)) Files.copy(jar, target, StandardCopyOption.REPLACE_EXISTING);

        Path version = game.resolve("versions").resolve(id);
        Files.createDirectories(version);
        write(version.resolve(id + ".json"), describe(description, id, mods, settings.getProperty("options") == null));

        String icon;
        try (InputStream picture = Setup.class.getResourceAsStream("/assets/rekaclient/icon.png")) { icon = Base64.getEncoder().encodeToString(read(picture)); }
        String now = Instant.now().toString();
        String profile = "\"" + id + "\": {\"name\": \"RekaClient " + minecraft + "\", \"type\": \"custom\", \"created\": \"" + now + "\", \"lastUsed\": \"" + now
            + "\", \"lastVersionId\": \"" + id + (settings.getProperty("options") == null ? "" : "\", \"javaArgs\": \"" + settings.getProperty("options")) + "\", \"icon\": \"data:image/png;base64," + icon + "\"}";
        for (Path list : lists) {
            if (!Files.exists(list)) continue;
            String before = new String(Files.readAllBytes(list), StandardCharsets.UTF_8), after = addProfile(before, id, profile);
            if (after.equals(before)) continue;
            Files.copy(list, list.resolveSibling(list.getFileName() + ".before-rekaclient"), StandardCopyOption.REPLACE_EXISTING);
            write(list, after);
        }
    }

    /**
     * The description that Fabric gives, with our name and our folder. The launcher does not start the versions before 1.13 with "arguments":
     * for them, the folder is in the options of the profile.
     */
    static String describe(String fabric, String id, Path mods, boolean hasArguments) throws IOException {
        String named = fabric.replaceFirst("\"id\"\\s*:\\s*\"[^\"]*\"", Matcher.quoteReplacement("\"id\": \"" + id + "\""));
        Matcher options = Pattern.compile("\"jvm\"\\s*:\\s*\\[").matcher(named);
        if (named.equals(fabric) || options.find() != hasArguments) throw new IOException(IS_FRENCH ? "La réponse du site de Fabric n'est pas celle attendue." : "The answer of the site of Fabric is not the expected one.");
        if (!hasArguments) return named;
        String folder = "\"-Dfabric.modsFolder=" + escape(mods.toString()) + "\"";
        return named.substring(0, options.end()) + folder + (named.substring(options.end()).trim().startsWith("]") ? "" : ",") + named.substring(options.end());
    }

    /** Already there: stays as the player changed it. */
    static String addProfile(String list, String id, String profile) throws IOException {
        if (list.contains("\"" + id + "\":") || list.contains("\"" + id + "\" :")) return list;
        Matcher profiles = Pattern.compile("\"profiles\"\\s*:\\s*\\{").matcher(list);
        if (!profiles.find()) throw new IOException(IS_FRENCH ? "La liste du launcher est illisible." : "The list of the launcher cannot be read.");
        String rest = list.substring(profiles.end());
        return list.substring(0, profiles.end()) + profile + (rest.trim().startsWith("}") ? "" : ",") + rest;
    }

    private static String escape(String text) { return text.replace("\\", "\\\\").replace("\"", "\\\""); }

    /** Through another file, so that a full disk does not leave half of it. */
    private static void write(Path file, String text) throws IOException {
        Path part = file.resolveSibling(file.getFileName() + ".part");
        Files.write(part, text.getBytes(StandardCharsets.UTF_8));
        Files.move(part, file, StandardCopyOption.REPLACE_EXISTING);
    }

    private static Properties settings() {
        Properties settings = new Properties();
        try (InputStream file = Setup.class.getResourceAsStream("/rekaclient.setup.properties")) {
            settings.load(file);
        } catch (IOException problem) {
            throw new IllegalStateException(problem);
        }
        return settings;
    }

    private static String download(String address) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(15000);
        connection.setRequestProperty("User-Agent", "RekaClient");
        if (connection.getResponseCode() != 200) throw new IOException(address + " : " + connection.getResponseCode());
        try (InputStream answer = connection.getInputStream()) { return new String(read(answer), StandardCharsets.UTF_8); }
    }

    private static byte[] read(InputStream file) throws IOException {
        ByteArrayOutputStream all = new ByteArrayOutputStream();
        byte[] part = new byte[8192];
        for (int length; (length = file.read(part)) > 0; ) all.write(part, 0, length);
        return all.toByteArray();
    }
}
