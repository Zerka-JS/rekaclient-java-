package rekaclient.cosmetics;

import java.util.Arrays;
import java.util.Collections;

/** The arms of the player, with their skin. */
final class SkinArm {
    private static final Model[] KNOWN = new Model[16];

    private SkinArm() {}

    /**
     * An arm that is mirrored takes the place of the other one: for the players whose main hand is the left one.
     * The arms of a slim player are in the middle of the place of the usual ones, so that the fist holds the knife.
     */
    static Model get(boolean isRight, boolean isSlim, boolean isMirrored, boolean isSleeve) {
        int index = (isRight ? 1 : 0) | (isSlim ? 2 : 0) | (isMirrored ? 4 : 0) | (isSleeve ? 8 : 0);
        Model known = KNOWN[index];
        return known != null ? known : (KNOWN[index] = make(isRight, isSlim, isMirrored, isSleeve));
    }

    private static Model make(boolean isRight, boolean isSlim, boolean isMirrored, boolean isSleeve) {
        boolean usesRightSkin = isRight != isMirrored;
        float u = usesRightSkin ? 40 : isSleeve ? 48 : 32, v = usesRightSkin ? (isSleeve ? 32 : 16) : 48;
        float width = isSlim ? 3 : 4, grow = isSleeve ? 0.25f : 0;
        float[] faces = {
                u + 4, v + 4, width, 12,             // Front
                u + 8 + width, v + 4, width, 12,     // Back
                u, v + 4, 4, 12,                     // The side of the right hand
                u + 4 + width, v + 4, 4, 12,
                u + 4, v, width, 4,                  // Top
                u + 4 + width, v, width, 4,
        };
        if (isMirrored) {
            float[] before = faces.clone();
            for (int side = 0; side < 6; side++) {
                int from = side == 2 ? 3 : side == 3 ? 2 : side;
                faces[side * 4] = before[from * 4] + before[from * 4 + 2];
                faces[side * 4 + 1] = before[from * 4 + 1];
                faces[side * 4 + 2] = -before[from * 4 + 2];
                faces[side * 4 + 3] = before[from * 4 + 3];
            }
        }
        float left = (isRight ? -6 : 6) - width / 2 - grow;
        Cube cube = new Cube(new Vec3(left, 12 - grow, -2 - grow), new Vec3(width + 2 * grow, 12 + 2 * grow, 4 + 2 * grow), Vec3.ZERO, Vec3.ZERO, faces);
        Bone bone = new Bone("arm", -1, Vec3.ZERO, Vec3.ZERO, false, null, Cube.quadsOf(Collections.singletonList(cube), 64, 64), false);
        return new Model(Texture.SKIN, false, 0, Arrays.asList(bone));
    }
}
