package rekaclient.cosmetics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** The knife must never jump, whatever happens. */
@Execution(ExecutionMode.CONCURRENT)
class KnifeHandTest {
    /** The game around the hand, with its 20 ticks per second. */
    private static final class Game {
        final KnifeHand hand = new KnifeHand();
        final KnifeHand.Input input = new KnifeHand.Input();
        double time, tick;

        Game(Item knife, boolean isLikeCs, int fov) {
            input.knife = knife;
            input.holdsLikeCs = isLikeCs;
            input.fov = fov;
            input.tier = Tier.IRON;
            input.isHeld = true;
        }

        void frame(double step) {
            time += step;
            for (tick += step * 20; tick >= 1; tick--)
                if (input.isSwinging && ++input.swingTime >= 6) {
                    input.isSwinging = false;
                    input.swingTime = 0;
                }
            hand.update(time, false, input);
        }

        void run(double seconds) { for (double end = time + seconds; time < end; ) frame(1 / 240.0); }

        /** As the game does it: only when half of the last one is done. */
        void click() {
            if (input.isSwinging && input.swingTime < 3) return;
            input.isSwinging = true;
            input.swingTime = -1;
        }

        List<Vec3> points() { return pointsOf(hand.pose(), input.knife, input.holdsLikeCs); }
    }

    /** The ends of the knife, of its parts and of the arms, on the screen. */
    private static List<Vec3> pointsOf(HandPose pose, Item knife, boolean isLikeCs) {
        List<Vec3> points = new ArrayList<>();
        Matrix place;
        if (isLikeCs) {
            Matrix right = ArmMoves.onScreen(pose.right, true), left = ArmMoves.onScreen(pose.left, false);
            for (float y : new float[]{12, 24}) {
                points.add(right.times(new Vec3(6, y, -2)));
                points.add(left.times(new Vec3(-6, y, -2)));
            }
            place = right.times(ArmMoves.of(knife.id).inFist(100));
        } else {
            place = Knives.onScreen(KnifeMoves.of(knife.id), 100, pose.joints.screen());
        }
        Matrix[] parts = Knives.model(knife, null, Tier.IRON).places(0, place, null, pose.joints);
        for (int i = 1; i < parts.length; i++)
            for (Vec3 end : new Vec3[]{new Vec3(-10, 8, 0), new Vec3(8, 8, 0), new Vec3(0, 5, 0.5f)}) points.add(parts[i].times(end));
        return points;
    }

    private static float distance(List<Vec3> a, List<Vec3> b) {
        float worst = 0;
        for (int i = 0; i < a.size(); i++) worst = Math.max(worst, a.get(i).minus(b.get(i)).length());
        return worst;
    }

    private static Stream<Object[]> holds() {
        return Catalog.items(Slot.KNIFE).stream().flatMap(knife -> Stream.of(new Object[]{knife.id, true}, new Object[]{knife.id, false}));
    }

    @ParameterizedTest
    @MethodSource("holds")
    void neverJumps(String id, boolean isLikeCs) {
        Item knife = Catalog.find(Slot.KNIFE, id);
        final double step = 1 / 4000.0; // So short that only a real jump can go far
        for (int seed = 0; seed < 4; seed++) {
            Random random = new Random(seed);
            Game game = new Game(knife, isLikeCs, new int[]{50, 70, 90, 100}[seed]);
            game.frame(step);
            List<Vec3> last = game.points();
            double next = 0.02;
            boolean isLowering = false;
            String event = "start";
            for (int i = 0; i < 80000; i++) {
                if (game.time >= next) {
                    next = game.time + (random.nextInt(3) == 0 ? random.nextDouble() * 2 : random.nextDouble() * 0.25);
                    int what = random.nextInt(12);
                    event = "event " + what + " at " + game.time;
                    if (what < 5) game.click();
                    else if (what < 7) game.input.wantsInspect = !game.input.wantsInspect;
                    else if (what == 7) game.input.slot = random.nextInt(9);
                    else if (what == 8) game.input.isGuarding = !game.input.isGuarding;
                    else if (what == 9) game.input.isOtherHandFree = !game.input.isOtherHandFree;
                    else if (what == 10) game.input.tier = Tier.values()[random.nextInt(7)];
                    else isLowering = !isLowering; // The player took something else, or came back
                }
                game.input.isHeld = !isLowering;
                game.input.raised = (float) Math.max(0, Math.min(1, game.input.raised + (isLowering ? -step : step) * 8));
                game.frame(step);
                List<Vec3> now = game.points();
                float distance = distance(last, now);
                assertTrue(distance < 1, "Seed " + seed + ": " + distance + " units in one picture, after " + event);
                last = now;
            }
        }
    }

    @ParameterizedTest
    @MethodSource("holds")
    void comesFromOutsideOfTheScreen(String id, boolean isLikeCs) {
        for (int fov : new int[]{50, 70, 100}) {
            Game game = new Game(Catalog.find(Slot.KNIFE, id), isLikeCs, fov);
            game.frame(0.001);
            double limit = Math.tan(Math.toRadians(fov / 2.0));
            for (Vec3 point : game.points()) assertTrue(point.z > -0.8f || point.y < point.z * limit, "The knife is already there: " + point.x + " " + point.y + " " + point.z);

            game.run(3);
            game.input.isHeld = false;
            game.input.raised = 0;
            game.run(0.3);
            for (Vec3 point : game.points()) assertTrue(point.z > -0.8f || point.y < point.z * limit, "The knife is still there: " + point.x + " " + point.y + " " + point.z);
        }
    }

    @ParameterizedTest
    @MethodSource("holds")
    void comesBackToTheSamePlace(String id, boolean isLikeCs) {
        Item knife = Catalog.find(Slot.KNIFE, id);
        Game game = new Game(knife, isLikeCs, 70);
        game.run(2);
        List<Vec3> rest = game.points();
        HandPose usual = new HandPose();
        if (isLikeCs) ArmMoves.of(id).rest(70, usual);
        assertEquals(0, distance(pointsOf(usual, knife, isLikeCs), rest), 0.01f);

        game.click();
        game.run(0.15);
        assertTrue(distance(rest, game.points()) > 4, "It does not strike");
        game.run(1);
        assertEquals(0, distance(rest, game.points()), 0.01f);

        game.input.wantsInspect = true;
        game.run(2);
        assertTrue(distance(rest, game.points()) > 2, "It does not turn");
        game.run(6); // The key is still down: only once
        assertEquals(0, distance(rest, game.points()), 0.01f);
    }

    private static int waysOf(String id, boolean isLikeCs) { return isLikeCs ? ArmMoves.of(id).inspects.size() : KnifeMoves.of(id).inspects.length; }

    /** Presses the key, then gives where everything is, twenty times per second, until the knife is back. */
    private static List<List<Vec3>> inspect(Game game, String what) {
        final double step = 1 / 4000.0;
        List<List<Vec3>> seen = new ArrayList<>();
        List<Vec3> last = game.points();
        game.input.wantsInspect = true;
        for (int i = 0; i < 6 * 4000; i++) {
            game.frame(step);
            List<Vec3> now = game.points();
            assertTrue(distance(last, now) < 0.25f, what + ": " + distance(last, now) + " units in one picture, at " + i * step);
            if (i % 200 == 0) seen.add(now);
            last = now;
        }
        game.input.wantsInspect = false;
        game.frame(step);
        return seen;
    }

    @ParameterizedTest
    @MethodSource("holds")
    void looksAtItInAnotherWayEachTime(String id, boolean isLikeCs) {
        int ways = waysOf(id, isLikeCs);
        assertEquals(id.equals("karambit") ? 5 : 4, ways);
        assertEquals(ways, waysOf(id, !isLikeCs));
        for (int fov : new int[]{50, 70, 100}) {
            Game game = new Game(Catalog.find(Slot.KNIFE, id), isLikeCs, fov);
            game.run(2);
            List<Vec3> rest = game.points();
            List<List<List<Vec3>>> all = new ArrayList<>();
            for (int way = 0; way <= ways; way++) {
                String what = id + ", way " + way + ", fov " + fov;
                List<List<Vec3>> now = inspect(game, what);
                assertEquals(0, distance(rest, game.points()), 0.01f, what + " does not come back");
                for (int i = 0; i < all.size(); i++) {
                    float most = 0;
                    for (int k = 0; k < now.size(); k++) most = Math.max(most, distance(now.get(k), all.get(i).get(k)));
                    if (way == ways && i == 0) assertEquals(0, most, 0.05f, "After the last one, the first one again");
                    else assertTrue(most > 5, what + " is the same as " + i);
                }
                all.add(now);
            }
        }
    }

    @ParameterizedTest
    @MethodSource("holds")
    void theKeyAlsoGoesToTheNextWay(String id, boolean isLikeCs) {
        Game game = new Game(Catalog.find(Slot.KNIFE, id), isLikeCs, 70), slow = new Game(Catalog.find(Slot.KNIFE, id), isLikeCs, 70);
        for (Game each : new Game[]{game, slow}) {
            each.run(2);
            each.input.wantsInspect = true;
            each.run(each == game ? 1.5 : 7);
            each.input.wantsInspect = false;
            each.run(0.1);
            each.input.wantsInspect = true;
            each.run(2);
        }
        assertEquals(0, distance(game.points(), slow.points()), 0.15f);
    }

    /** The knife that goes from one hand to the other one is never next to a hand that does not catch it. */
    @Test
    void landsInTheHands() {
        ArmMoves arms = ArmMoves.of("m9");
        ArmMoves.Clip juggle = arms.inspects.get(1);
        assertTrue(juggle.takesBothHands);
        for (int fov = 50; fov <= 100; fov += 10)
            for (float time : new float[]{0.9f, 1.55f, 2, 2.5f, 2.75f, 3.35f, 3.8f}) {
                HandPose pose = new HandPose();
                arms.pose(juggle, time, fov, pose);
                Vec3 fist = time > 1.5f && time < 2.78f ? pose.left.fist : pose.right.fist;
                Vec3 handle = arms.knifeOnScreen(pose, 100).times(new Vec3(0, 8, 0));
                assertEquals(0, handle.minus(fist).length(), 1.2f, "At " + time + " with fov " + fov);
            }
        Item knife = Catalog.find(Slot.KNIFE, "m9");
        Game game = new Game(knife, true, 70); // Something is in the other hand
        game.input.isOtherHandFree = false;
        game.run(2);
        for (int i = 0; i < 6; i++) {
            game.input.wantsInspect = true;
            for (double end = game.time + 6; game.time < end; ) {
                game.frame(1 / 100.0);
                assertEquals(0, game.hand.pose().joints.get(Joints.SCREEN, Joints.MOVE_X), 0.001f);
            }
            game.input.wantsInspect = false;
            game.frame(0.01);
        }
    }

    /** A sword that wears out, or that the server sends again, is still the same one. Only another place or another sword counts. */
    @Test
    void takesItOutOnlyOnce() {
        Game game = new Game(Catalog.find(Slot.KNIFE, "m9"), true, 70);
        game.run(2);
        List<Vec3> rest = game.points();
        game.input.raised = 0.2f; // The game lowers a sword that has changed, but it is still held
        game.run(0.2);
        assertEquals(0, distance(rest, game.points()), 0.01f);
        game.input.slot = 3;
        game.run(0.1);
        assertTrue(distance(rest, game.points()) > 4);
    }

    @Test
    void strikesOneSideThenTheOther() {
        Game game = new Game(Catalog.find(Slot.KNIFE, "m9"), true, 70);
        game.run(2);
        List<Vec3> before = null;
        for (int i = 0; i < 6; i++) {
            game.click();
            game.run(0.1);
            List<Vec3> now = game.points();
            if (before != null) assertTrue(distance(before, now) > 3, "Twice the same side");
            before = now;
            game.run(0.9);
        }
    }

    /** The old versions of the game block with the sword. */
    @ParameterizedTest
    @MethodSource("holds")
    void raisesTheKnifeToBlock(String id, boolean isLikeCs) {
        Game game = new Game(Catalog.find(Slot.KNIFE, id), isLikeCs, 70);
        game.run(2);
        List<Vec3> rest = game.points();
        game.input.isGuarding = true;
        game.run(0.5);
        List<Vec3> guard = game.points();
        assertTrue(distance(rest, guard) > 3);
        game.run(1);
        assertEquals(0, distance(guard, game.points()), 0.01f);
        game.input.isGuarding = false;
        game.run(0.5);
        assertEquals(0, distance(rest, game.points()), 0.01f);
    }

    /** With a slow computer, with a fast one, or when the game waits. */
    @Test
    void doesNotDependOnTheSpeedOfTheGame() {
        Item knife = Catalog.find(Slot.KNIFE, "butterfly");
        Game fast = new Game(knife, true, 70), slow = new Game(knife, true, 70);
        fast.frame(0);
        slow.frame(0);
        for (int i = 0; i < 700; i++) fast.frame(0.001);
        for (int i = 0; i < 14; i++) slow.frame(0.05);
        assertTrue(distance(fast.points(), slow.points()) < 1.5f);

        List<Vec3> before = slow.points();
        for (int i = 0; i < 100; i++) slow.hand.update(slow.time += 0.05, true, slow.input);
        assertEquals(0, distance(before, slow.points()), 0.001f);
        slow.hand.update(slow.time += 30, false, slow.input); // The window was moved: the computer did nothing else
        assertTrue(distance(before, slow.points()) < 12);
    }

    @Test
    void drawsTheKnifeAndBothArms() {
        for (Item knife : Catalog.items(Slot.KNIFE)) {
            Game game = new Game(knife, true, 70);
            assertFalse(game.hand.isShown());
            game.run(2);
            assertTrue(game.hand.isShown());
            List<String> drawn = new ArrayList<>();
            KnifeHand.Arms arms = new KnifeHand.Arms();
            game.hand.draw(arms, (texture, glows, canGlint, shape) -> {
                float[] box = {99, 99, 99, -99, -99, -99};
                int[] count = {0};
                shape.emit((x, y, z, u, v, nx, ny, nz) -> {
                    float[] p = {x, y, z};
                    for (int i = 0; i < 3; i++) {
                        box[i] = Math.min(box[i], p[i]);
                        box[i + 3] = Math.max(box[i + 3], p[i]);
                    }
                    assertTrue(u >= 0 && u <= 1 && v >= 0 && v <= 1);
                    assertEquals(1, Math.sqrt(nx * nx + ny * ny + nz * nz), 0.05);
                    count[0]++;
                });
                assertEquals(0, count[0] % 4);
                assertTrue(count[0] > 0 && box[5] < 0, "Behind the eyes");
                drawn.add(texture == Texture.SKIN ? "arm" : "knife");
            });
            assertEquals("[arm, arm, knife]", drawn.toString());
            assertNotNull(Knives.icon(knife, null, Tier.GOLDEN, 32));
        }
    }

    /** What the trail draws now: the corners, and the most light. */
    private static float[] trail(Game game, List<Vec3> corners) {
        float[] most = {0};
        game.hand.draw(new KnifeHand.Arms(), new Painter() {
            @Override public void draw(Texture texture, boolean glows, boolean canGlint, Shape shape) {}
            @Override public void paint(Object picture, boolean isSolid, Paint shape) {
                shape.emit((x, y, z, u, v, color) -> {
                    assertFalse(Float.isNaN(x + y + z));
                    corners.add(new Vec3(x, y, z));
                    most[0] = Math.max(most[0], Colors.alpha(color) / 255f);
                });
            }
        });
        return most;
    }

    @ParameterizedTest
    @MethodSource("holds")
    void theTrailFollowsTheBlade(String id, boolean isLikeCs) {
        for (double step : new double[]{1 / 30.0, 1 / 144.0, 1 / 1000.0}) {
            Game game = new Game(Catalog.find(Slot.KNIFE, id), isLikeCs, 70);
            game.input.hasTrail = true;
            game.frame(step);
            for (double end = game.time + 3; game.time < end; ) game.frame(step);
            List<Vec3> corners = new ArrayList<>();
            assertEquals(0, trail(game, corners)[0]); // Only when it strikes
            game.click();
            float most = 0;
            float[] ends = new float[6];
            for (double end = game.time + 0.3; game.time < end; ) {
                game.frame(step);
                corners.clear();
                most = Math.max(most, trail(game, corners)[0]);
                assertTrue(corners.size() <= 35 * 12, corners.size() + " corners"); // The same cost whatever the number of pictures
                if (corners.isEmpty()) continue;
                HandPose pose = game.hand.pose();
                Matrix place = isLikeCs ? ArmMoves.onScreen(pose.right, true).times(ArmMoves.of(id).inFist(100)) : Knives.onScreen(KnifeMoves.of(id), 100, pose.joints.screen());
                Knives.bladeEnds(game.input.knife, Knives.model(game.input.knife, null, Tier.IRON).places(0, place, null, pose.joints), ends);
                float least = Float.MAX_VALUE;
                for (Vec3 corner : corners) least = Math.min(least, corner.minus(new Vec3(ends[0], ends[1], ends[2])).length());
                assertTrue(least < 0.05f, "The light is " + least + " units away from the tip");
            }
            assertTrue(most > 0.6f, "Only " + most + " of light");
            for (double end = game.time + 1; game.time < end; ) game.frame(step);
            corners.clear();
            trail(game, corners);
            assertTrue(corners.isEmpty(), "The light stays");
        }
    }

    @Test
    void theTrailHasTheColorOfTheSkin() {
        int fade = Knives.trailColor(Catalog.find(Slot.FINISH, "fade"), Tier.IRON), steel = Knives.trailColor(null, Tier.IRON);
        assertTrue(Colors.red(fade) > Colors.green(fade) + 60, Integer.toHexString(fade));
        assertTrue(Math.min(Colors.red(steel), Math.min(Colors.green(steel), Colors.blue(steel))) > 190, Integer.toHexString(steel));
        for (Item finish : Catalog.items(Slot.FINISH)) {
            int color = Knives.trailColor(finish, Tier.IRON);
            assertEquals(255, Math.max(Colors.red(color), Math.max(Colors.green(color), Colors.blue(color))), 1);
        }
    }
}
