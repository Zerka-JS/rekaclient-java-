package rekaclient.cosmetics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.DataInputStream;
import java.io.IOException;
import org.junit.jupiter.api.Test;

/** The pictures of the menu are the ones of the Bedrock version. */
class PreviewGoldenTest {
    private static void check(DataInputStream in, Image ours, double tolerance, String what) throws IOException {
        Image wanted = Model.readImage(in);
        assertEquals(wanted.width, ours.width);
        assertEquals(wanted.height, ours.height);
        int different = 0, used = 0;
        for (int i = 0; i < wanted.pixels.length; i++) {
            int a = wanted.pixels[i], b = ours.pixels[i];
            if (Colors.alpha(a) == 0 && Colors.alpha(b) == 0) continue;
            used++;
            if (Math.abs(Colors.alpha(a) - Colors.alpha(b)) > 70 || Math.abs(Colors.red(a) - Colors.red(b)) > 24 || Math.abs(Colors.green(a) - Colors.green(b)) > 24 || Math.abs(Colors.blue(a) - Colors.blue(b)) > 24) different++;
        }
        assertTrue(used > 100, what + " is empty");
        assertTrue(different <= used * tolerance, what + ": " + different + " of " + used + " pixels are different");
    }

    @Test
    void looksTheSame() throws IOException {
        try (DataInputStream in = Golden.open("pictures.bin")) {
            for (int i = 0; i < 3; i++) {
                Selection selection = new Selection();
                for (Slot slot : Slot.values()) {
                    byte[] name = new byte[in.readUnsignedShort()];
                    in.readFully(name);
                    if (name.length > 0) {
                        selection.set(slot, Catalog.find(slot, new String(name, "UTF-8")));
                        assertNotNull(selection.get(slot));
                    }
                }
                check(in, Preview.player(selection, 200, 260, 25, 0.4), 0.02, "Player " + i + "\n" + selection.toText());
                check(in, Preview.firstPerson(selection, 240, 160, 2.6), 0.1, "Hand " + i + "\n" + selection.toText());
            }
            for (Item knife : Catalog.items(Slot.KNIFE)) check(in, Knives.icon(knife, Catalog.items(Slot.FINISH).get(0), Tier.IRON, 64), 0.1, "Icon of " + knife.id);
            assertEquals(-1, in.read());
        }
    }

    @Test
    void readsEverything() {
        int count = 0;
        for (Slot slot : Slot.WORN)
            for (Item item : Catalog.items(slot)) {
                assertTrue(Catalog.model(item).cornerCount() > 0, item.id);
                count++;
            }
        assertEquals(319, count);
        assertEquals(3, Catalog.items(Slot.KNIFE).size());
        for (Item finish : Catalog.items(Slot.FINISH)) assertNotNull(Finish.of(finish), finish.id);
        assertEquals(49, Catalog.items(Slot.FINISH).size());
    }

    @Test
    void remembersTheChoice() {
        Selection selection = new Selection();
        selection.chooseRandomly(new java.util.Random(4));
        selection.holdsLikeCs = false;
        selection.handFov = 85;
        assertEquals(selection.toText(), Selection.parse(selection.toText()).toText());
        assertEquals(new Selection().toText(), Selection.parse("nothing\nhat:unknown\nhand_fov:abc").toText());
    }
}
