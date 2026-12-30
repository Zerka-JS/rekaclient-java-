package rekaclient.setup;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.file.Paths;
import org.junit.jupiter.api.Test;

class SetupTest {
    @Test void addsItselfToTheList() throws IOException {
        assertEquals("{\"profiles\" : {\"r\": {}, \"a\": {}}}", Setup.addProfile("{\"profiles\" : { \"a\": {}}}", "r", "\"r\": {}"));
        assertEquals("{\"profiles\":{\"r\": {}}}", Setup.addProfile("{\"profiles\":{}}", "r", "\"r\": {}"));
    }

    @Test void keepsWhatThePlayerChanged() throws IOException {
        String list = "{\"profiles\":{\"r\": {\"name\": \"Mine\"}}}";
        assertEquals(list, Setup.addProfile(list, "r", "\"r\": {}"));
    }

    @Test void refusesAnotherFile() { assertThrows(IOException.class, () -> Setup.addProfile("<html>", "r", "")); }

    @Test void describesTheVersion() throws IOException {
        String text = Setup.describe("{\"id\":\"fabric\",\"inheritsFrom\":\"1\",\"arguments\":{\"game\":[],\"jvm\":[\"-Da\"]}}", "reka", Paths.get("a b"), true);
        assertEquals("{\"id\": \"reka\",\"inheritsFrom\":\"1\",\"arguments\":{\"game\":[],\"jvm\":[\"-Dfabric.modsFolder=a b\",\"-Da\"]}}", text);
        assertThrows(IOException.class, () -> Setup.describe("<html>", "reka", Paths.get("a"), true));
    }

    /** The launcher does not start the old versions when it finds "arguments". */
    @Test void leavesTheOldVersionsWithoutArguments() throws IOException {
        assertEquals("{\"id\": \"reka\",\"inheritsFrom\":\"1.8.9\"}", Setup.describe("{\"id\":\"fabric\",\"inheritsFrom\":\"1.8.9\"}", "reka", Paths.get("a"), false));
        assertThrows(IOException.class, () -> Setup.describe("{\"id\":\"fabric\",\"arguments\":{\"jvm\":[]}}", "reka", Paths.get("a"), false));
    }
}
