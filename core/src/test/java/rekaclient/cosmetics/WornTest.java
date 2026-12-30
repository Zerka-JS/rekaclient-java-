package rekaclient.cosmetics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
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

            worn.hasChestplate = true;
            assertTrue(box(cape, worn)[2] > still[2] + 1, cape.id + " goes through the chestplate");
            worn.hasChestplate = false;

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

    /** The light comes from above: the sides of a box must look outwards, or they are dark. */
    @Test void theSidesOfTheArmsLookOutwards() {
        KnifeHand hand = new KnifeHand();
        KnifeHand.Input input = new KnifeHand.Input();
        input.knife = Catalog.items(Slot.KNIFE).get(0);
        input.tier = Tier.DIAMOND;
        input.isHeld = true;
        for (int i = 0; i < 300; i++) hand.update(i / 60.0, false, input);
        for (boolean isMirrored : new boolean[]{false, true}) {
            KnifeHand.Arms arms = new KnifeHand.Arms();
            arms.isMirrored = isMirrored;
            hand.draw(arms, (texture, glows, canGlint, shape) -> {
                if (texture != Texture.SKIN) return;
                List<float[]> corners = new ArrayList<>();
                shape.emit((x, y, z, u, v, nx, ny, nz) -> corners.add(new float[]{x, y, z, nx, ny, nz}));
                float upwards = 0;
                for (int box = 0; box < corners.size(); box += 24) {
                    float[] middle = new float[3];
                    for (int i = 0; i < 24; i++) for (int j = 0; j < 3; j++) middle[j] += corners.get(box + i)[j] / 24;
                    for (int side = box; side < box + 24; side += 4) {
                        float out = 0;
                        for (int i = 0; i < 4; i++) for (int j = 0; j < 3; j++) out += (corners.get(side + i)[j] - middle[j]) * corners.get(side)[j + 3];
                        assertTrue(out > 0, "side " + side + " of " + isMirrored);
                        upwards = Math.max(upwards, corners.get(side)[4]);
                    }
                }
                assertTrue(upwards > 0.5f, "Nothing looks upwards: " + upwards);
            });
        }
    }
}
