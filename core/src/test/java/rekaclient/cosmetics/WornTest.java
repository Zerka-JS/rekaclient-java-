package rekaclient.cosmetics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** What is worn must follow the body of the game: x to the left of the player, y down from the neck, z to the back. */
class WornTest {
    /** The smallest and the largest of x, y and z. */
    private static float[] box(Item item, Model.Worn worn) {
        float[] box = {99, 99, 99, -99, -99, -99};
        Catalog.model(item).drawWorn(0, worn, (x, y, z, u, v, nx, ny, nz) -> {
            float[] at = {x, y, z};
            for (int i = 0; i < 3; i++) {
                box[i] = Math.min(box[i], at[i]);
                box[i + 3] = Math.max(box[i + 3], at[i]);
            }
            assertEquals(1, nx * nx + ny * ny + nz * nz, 1e-3);
        });
        return box;
    }

    @Test void theCapeHangsBehindTheBody() {
        for (Item cape : Catalog.items(Slot.CAPE)) {
            Model.Worn worn = new Model.Worn();
            worn.setCape(0, 0, 0);
            float[] still = box(cape, worn);
            assertTrue(still[2] > 1.5f, cape.id + " goes through the body: " + still[2]);
            assertTrue(still[4] > 12 && still[5] < 9, cape.id + " does not hang: " + java.util.Arrays.toString(still));
            assertEquals(0, still[0] + still[3], 0.6, cape.id);

            float before = still[5];
            for (int lean = 20; lean <= 150; lean += 10) { // It rises to the back, without a jump
                worn.setCape(0, lean, 0);
                float[] raised = box(cape, worn);
                assertTrue(raised[5] > before - 0.3f && raised[5] < before + 5 && raised[2] > -1, cape.id + " at " + lean);
                before = raised[5];
            }
            worn.setCape(0, 60, 20);
            float[] left = box(cape, worn);
            worn.setCape(0, 60, -20);
            float[] right = box(cape, worn);
            assertTrue(Math.abs(left[0] + right[3]) < 1.2 && Math.abs(left[3] + right[0]) < 1.2, cape.id + " is not the same on both sides");
        }
    }

    @Test void theHatsFollowTheHead() {
        for (Item hat : Catalog.items(Slot.HAT)) {
            Model.Worn worn = new Model.Worn();
            float[] straight = box(hat, worn);
            assertTrue(straight[1] < -4, hat.id + " is not on the head");
            worn.setHead(0, 4, 0, 0, 0, 0); // As when the player sneaks
            assertEquals(straight[1] + 4, box(hat, worn)[1], 0.01, hat.id);
        }
    }
}
