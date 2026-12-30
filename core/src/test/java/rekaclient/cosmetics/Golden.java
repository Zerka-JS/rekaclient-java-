package rekaclient.cosmetics;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.util.zip.InflaterInputStream;

/** What the C++ code of the Bedrock version computes, see tools/export-cosmetics. */
final class Golden {
    private Golden() {}

    static DataInputStream open(String name) {
        return new DataInputStream(new BufferedInputStream(new InflaterInputStream(Golden.class.getResourceAsStream("/golden/" + name))));
    }
}
