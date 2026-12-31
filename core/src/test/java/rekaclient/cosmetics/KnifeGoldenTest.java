package rekaclient.cosmetics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.DataInputStream;
import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The knives are at the same places, and have the same colors, as in the Bedrock version. */
class KnifeGoldenTest {
    private static void check(DataInputStream in, Matrix ours, float tolerance, String what) throws IOException {
        for (int i = 0; i < 12; i++) {
            float wanted = in.readFloat();
            // The numbers of the last column are lengths, the other ones are directions
            assertEquals(wanted, ours.m[i], i % 4 == 3 ? tolerance * 10 : tolerance, what + ", number " + i);
        }
    }

    /** A quarter of a unit is a sixty-fourth of a block. */
    private static void isNear(DataInputStream in, Matrix ours, String what, Vec3... points) throws IOException {
        float[] wanted = new float[12];
        for (int i = 0; i < 12; i++) wanted[i] = in.readFloat();
        for (Vec3 point : points) assertEquals(0, ours.times(point).minus(new Matrix(wanted).times(point)).length(), 0.25f, what);
    }

    private static void check(DataInputStream in, Joints ours, String what) throws IOException {
        for (float value : ours.values) assertEquals(in.readFloat(), value, 0.01f, what);
    }

    @Test
    void movesLikeBedrock() throws IOException {
        try (DataInputStream in = Golden.open("poses.bin")) {
            for (Item knife : Catalog.items(Slot.KNIFE)) {
                KnifeMoves moves = KnifeMoves.of(knife.id);
                ArmMoves arms = ArmMoves.of(knife.id);
                float whole = moves.takeOut.length + moves.inspects[0].length + 2 * 0.4f + 4 * 0.5f;
                for (int i = 0; i < 200; i++) {
                    float time = whole * i / 200;
                    HandPose pose = Preview.demonstration(knife, false, 70, time);
                    check(in, pose.joints, knife.id + " at " + time);
                    check(in, Knives.onScreen(moves, 100, pose.joints.screen()), 0.001f, knife.id + " at " + time);
                }
                Matrix arm = Matrix.move(-5, 2, 0).times(Matrix.turnX(-18)); // In the axes of the player's model of this version of the game
                check(in, Model.TO_PLAYER.times(Knives.inHand(knife, 100, arm, false, false)), 0.001f, knife.id + " in the hand");
                check(in, Model.TO_PLAYER.times(Knives.inHand(knife, 160, arm, false, false)), 0.001f, knife.id + ", larger, in the hand");
                check(in, Knives.onScreen(moves, 160, Preview.demonstration(knife, false, 70, 0.3f).joints.screen()), 0.001f, knife.id + ", larger");
                float all = arms.takeOut.knife.length + arms.inspects.get(0).knife.length + 2 * 0.4f + 4 * 0.5f;
                for (int fov : new int[]{50, 70, 90, 100})
                    for (int i = 0; i < 300; i++) {
                        float time = all * i / 300;
                        String what = knife.id + ", fov " + fov + ", at " + time;
                        HandPose pose = Preview.demonstration(knife, true, fov, time);
                        // The game of Bedrock follows straight lines between some moments of the movement: we are not exactly at the same place
                        Matrix right = ArmMoves.onScreen(pose.right, true);
                        isNear(in, right, what, new Vec3(6, 12, 0), new Vec3(6, 24, 2));
                        isNear(in, ArmMoves.onScreen(pose.left, false), what, new Vec3(-6, 12, 0), new Vec3(-6, 24, 2));
                        isNear(in, right.times(arms.inFist(100)), what, new Vec3(-10, 8, 0), new Vec3(8, 8, 0), new Vec3(0, 6, 0));
                        check(in, pose.joints, what);
                    }
            }
            assertEquals(-1, in.read());
        }
    }

    @Test
    void hasTheSameColors() throws IOException {
        try (DataInputStream in = Golden.open("paint.bin")) {
            for (Item knife : Catalog.items(Slot.KNIFE)) {
                List<Item> finishes = Catalog.items(Slot.FINISH);
                for (int f = -1; f < finishes.size(); f++) {
                    Item finish = f < 0 ? null : finishes.get(f);
                    Image image = Knives.paint(KnifeMesh.get(knife.id), Finish.of(finish), Tier.values()[(f + 1) % 7]);
                    int different = 0, all = 0;
                    for (int i = 0; i < image.pixels.length; i += 53) {
                        int red = in.readUnsignedByte(), green = in.readUnsignedByte(), blue = in.readUnsignedByte(), alpha = in.readUnsignedByte(), ours = image.pixels[i];
                        int gap = Math.max(Math.abs(red - Colors.red(ours)), Math.max(Math.abs(green - Colors.green(ours)), Math.abs(blue - Colors.blue(ours))));
                        if (gap > 2 || alpha != Colors.alpha(ours)) different++;
                        all++;
                    }
                    // The sines are not rounded in the same way: a few pixels at the edge of a pattern may change
                    assertTrue(different <= all * 0.002, knife.id + " with " + (finish == null ? "nothing" : finish.id) + ": " + different + " of " + all + " pixels are different");
                }
            }
            assertEquals(-1, in.read());
        }
    }
}
