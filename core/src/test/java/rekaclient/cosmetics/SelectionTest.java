package rekaclient.cosmetics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SelectionTest {
    @Test void keepsEverything() {
        Selection selection = Selection.parse("knife:m9\nhat:samurai\ninspect_key:86\nknife_size:140\nhold:sword\nhand_fov:9999\nunknown:1");
        assertEquals("m9", selection.get(Slot.KNIFE).id);
        assertEquals(86, selection.inspectKey);
        assertEquals(140, selection.knifeSize);
        assertEquals(Selection.LARGEST_HAND_FOV, selection.handFov);
        assertEquals(selection.toText(), Selection.parse(selection.toText()).toText());
        assertEquals(selection.toText(), selection.copy().toText());
    }

    /** The codes of the outfits of the launcher. */
    @Test void wearsACode() {
        Selection selection = new Selection();
        selection.set(Slot.WINGS, Catalog.items(Slot.WINGS).get(0));
        assertTrue(selection.wear("look: REKA|knife:karambit|finish:ruby|hat:samurai|face:oni|back:katanas|aura:petals|companion:fox|hold:cs2|end !"));
        assertNull(selection.get(Slot.WINGS));
        assertEquals("REKA|knife:karambit|finish:ruby|hat:samurai|face:oni|back:katanas|aura:petals|companion:fox|hold:cs2|knife_size:100|end", selection.toCode());
        assertFalse(selection.wear("REKA|knife:m9"));
        assertFalse(selection.wear(""));
        assertEquals("karambit", selection.get(Slot.KNIFE).id);
        assertEquals("REKA|end", new Selection().toCode());
    }

    @Test void makesACapeFromAPicture() {
        Item own = Catalog.find(Slot.CAPE, "custom");
        assertTrue(Catalog.isOwnCape(own));
        Model usual = Catalog.model(own);
        Image picture = new Image(60, 96);
        java.util.Arrays.fill(picture.pixels, Colors.hex(0x3366cc));
        Catalog.setOwnCape(picture);
        Model model = Catalog.model(own);
        assertTrue(Catalog.hasOwnCape());
        assertEquals(Colors.hex(0x3366cc), model.texture.image().get(30, 50));
        assertEquals(usual.cornerCount(), model.cornerCount());
        Catalog.setOwnCape(null);
        assertFalse(Catalog.hasOwnCape());
    }
}
