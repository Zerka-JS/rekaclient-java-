package rekaclient.cosmetics;

/**
 * The knife in the hand of the player: when it comes out, turns, strikes and goes away.
 * Everything follows the clock of the computer, picture by picture, and not the 20 ticks per second of the game. Each change of
 * movement goes through a Blend, so nothing can jump, whatever the player does and whenever they do it.
 */
public final class KnifeHand {
    static final float SLASH = 0.36f; // Seconds

    /** What the game says before each picture. */
    public static final class Input {
        public Item knife, finish;   // Null when none is chosen
        public Tier tier;            // Of the sword that the game shows, null when it shows something else
        public int slot;             // In the hotbar. Only this and the kind of sword matter: a sword that wears out is still the same one
        public boolean isHeld;       // What the game shows is still what the player holds
        public float raised = 1;     // How high the game shows it, from 0 to 1
        public boolean isSwinging;
        public int swingTime;        // In ticks, as the game counts them
        public boolean wantsInspect; // As long as the key is down
        public boolean isGuarding;   // Blocks with the sword
        public boolean isOtherHandFree = true;
        public boolean holdsLikeCs = true;
        public int fov = Selection.USUAL_HAND_FOV;
        public int size = Selection.USUAL_KNIFE_SIZE;
        public boolean hasTrail;     // The blade leaves light behind it when it strikes
        public int trailColor;       // 0: the one of the knife
    }

    /** How the arms look. */
    public static final class Arms {
        public boolean areShown = true, isSlim, isMirrored; // Mirrored: the main hand is the left one
        public boolean hasSleeve = true, hasOtherSleeve = true; // On the side of the knife, and on the other one
    }

    private enum Clip { NONE, REST, TAKE_OUT, INSPECT, SLASH, SLASH_BACK, GUARD }

    private final Blend blend = new Blend();
    private double clock, last = -1, start;
    private Clip clip = Clip.NONE;
    private Clip lastSlash = Clip.SLASH_BACK;
    private String key = "";
    private boolean wasSwinging, wantedInspect, wasLikeCs;
    private int lastSwing;
    private int way = -1; // To look at the knife: which one
    private Item knife, finish;
    private String lookedAt = "";
    private Tier tier;
    private int fov = Selection.USUAL_HAND_FOV, size = Selection.USUAL_KNIFE_SIZE;
    private float lowered, otherHand = 1; // From 0 to 1
    private HandPose shown; // The last picture
    private float passed; // Since then, in seconds
    private final Trail trail = new Trail();
    private boolean hasTrail;
    private int trailColor;

    /** Forgets everything: the player is another one, or in another world. */
    public void reset() {
        clip = Clip.NONE;
        key = "";
        shown = null;
        lowered = 0;
        blend.clear();
        trail.clear();
    }

    /** The knife must be drawn instead of the item of the game. */
    public boolean isShown() { return clip != Clip.NONE; }

    /** Once for each picture. The time is in seconds, and does not matter while the game is paused. */
    public void update(double time, boolean isPaused, Input input) {
        float step = last < 0 || isPaused ? 0 : (float) Math.max(0, Math.min(0.1, time - last));
        last = time;
        clock += step;
        passed = step;

        boolean strikes = input.isSwinging && (!wasSwinging || input.swingTime < lastSwing);
        wasSwinging = input.isSwinging;
        lastSwing = input.swingTime;
        boolean startsInspect = input.wantsInspect && !wantedInspect;
        wantedInspect = input.wantsInspect;

        if (input.tier == null || input.knife == null) {
            reset();
            return;
        }
        boolean changesHold = input.holdsLikeCs != wasLikeCs || input.fov != fov;
        knife = input.knife;
        finish = input.finish;
        tier = input.tier;
        fov = input.fov;
        size = input.size;
        wasLikeCs = input.holdsLikeCs;
        if (changesHold) { // From the menu
            shown = null;
            blend.clear();
            trail.clear();
        }
        hasTrail = input.hasTrail;
        trailColor = input.trailColor;

        String newKey = tier + "/" + input.slot + "/" + knife.id;
        if (!newKey.equals(key)) {
            key = newKey;
            if (shown != null) shown = lower(shown, ease(lowered), 0); // The place where it really was
            lowered = 0;
            if (!knife.id.equals(lookedAt)) way = -1;
            lookedAt = knife.id;
            play(Clip.TAKE_OUT);
        } else if (input.isGuarding != (clip == Clip.GUARD) && clip != Clip.TAKE_OUT) {
            play(input.isGuarding ? Clip.GUARD : Clip.REST);
        } else if (strikes && input.isHeld && clip != Clip.GUARD) {
            play(lastSlash = lastSlash == Clip.SLASH ? Clip.SLASH_BACK : Clip.SLASH);
        } else if (startsInspect && (clip == Clip.REST || clip == Clip.INSPECT && clock - start > 0.5)) { // Again before the end: the next one
            nextWay(input.isOtherHandFree);
            play(Clip.INSPECT);
        } else if (clock - start >= lengthOf(clip)) {
            play(Clip.REST);
        }

        lowered = follow(lowered, input.isHeld ? 0 : 1 - input.raised, step, 0.12f);
        otherHand = follow(otherHand, input.isOtherHandFree ? 1 : 0, step, 0.2f);

        HandPose pose = poseOf(clip, (float) (clock - start));
        blend.apply(clock, pose);
        shown = pose;
        if (hasTrail) trail.update(clock, this::blade);
        else trail.clear();
    }

    /** Where the ends of the blade are at some moment of this movement. */
    private void blade(double time, float[] ends) {
        HandPose pose = shown;
        if (time < clock) blend.apply(time, pose = poseOf(clip, (float) (time - start)));
        pose = lower(pose, ease(lowered), 0);
        Matrix place = pose.right == null ? Knives.onScreen(KnifeMoves.of(knife.id), size, pose.joints.screen()) : ArmMoves.of(knife.id).knifeOnScreen(pose, size);
        Knives.bladeEnds(knife, Knives.model(knife, finish, tier).places(0, place, null, pose.joints), ends);
    }

    /** Each time the player looks at the knife, it moves in another way. The first one of each knife is the usual one. */
    private void nextWay(boolean isOtherHandFree) {
        java.util.List<ArmMoves.Clip> ways = ArmMoves.of(knife.id).inspects;
        way = (way + 1) % ways.size();
        if (ways.get(way).takesBothHands && !isOtherHandFree) way = (way + 1) % ways.size();
    }

    private void play(Clip next) {
        HandPose from = shown;
        if (from != null && clip != Clip.NONE && next != Clip.TAKE_OUT) { // Where the old movement would be now
            from = poseOf(clip, (float) (clock - start));
            blend.apply(clock, from);
        }
        clip = next;
        start = clock;
        if (isSlash(next)) trail.begin(clock);
        else if (next != Clip.REST) trail.clear();
        if (from == null) blend.clear();
        else blend.begin(clock, isSlash(next) ? 0.1f : 0.16f, from, shown, passed, poseOf(clip, 0));
    }

    /** Goes to the target at a constant speed: the whole way takes the given time. */
    private static float follow(float value, float target, float step, float duration) { return value + Math.max(-step / duration, Math.min(step / duration, target - value)); }

    private static float ease(float t) { return t * t * (3 - 2 * t); }

    private static boolean isSlash(Clip clip) { return clip == Clip.SLASH || clip == Clip.SLASH_BACK; }

    private float lengthOf(Clip clip) {
        if (isSlash(clip)) return SLASH;
        KnifeMoves moves = KnifeMoves.of(knife.id);
        ArmMoves arms = ArmMoves.of(knife.id);
        if (clip == Clip.TAKE_OUT) return wasLikeCs ? arms.takeOut.knife.length : moves.takeOut.length;
        if (clip == Clip.INSPECT) return wasLikeCs ? arms.inspects.get(way).knife.length : moves.inspects[way].length;
        return Float.MAX_VALUE;
    }

    private HandPose poseOf(Clip clip, float time) {
        HandPose pose = new HandPose();
        if (wasLikeCs) {
            ArmMoves moves = ArmMoves.of(knife.id);
            if (clip == Clip.TAKE_OUT) moves.pose(moves.takeOut, time, fov, pose);
            else if (clip == Clip.INSPECT) moves.pose(moves.inspects.get(way), time, fov, pose);
            else if (isSlash(clip)) moves.pose(moves.slashes[clip == Clip.SLASH ? 0 : 1], time / SLASH, fov, pose);
            else if (clip == Clip.GUARD) moves.guard(fov, pose);
            else moves.rest(fov, pose);
        } else {
            KnifeMoves moves = KnifeMoves.of(knife.id);
            if (clip == Clip.TAKE_OUT) moves.takeOut.addTo(pose.joints, time);
            else if (clip == Clip.INSPECT) moves.inspects[way].addTo(pose.joints, time);
            else if (isSlash(clip)) {
                moves.slashes[clip == Clip.SLASH ? 0 : 1].addTo(pose.joints, time / SLASH);
                KnifeMoves.ARM.addTo(pose.joints, time / SLASH);
            } else if (clip == Clip.GUARD) {
                System.arraycopy(KnifeMoves.GUARD, 0, pose.joints.values, 0, KnifeMoves.GUARD.length);
            }
        }
        // Everything starts under the screen, whatever the knife and the field of view
        return clip == Clip.TAKE_OUT && time < 0.2f ? lower(pose, 1 - ease(time / 0.2f), 0) : pose;
    }

    /** Lower on the screen, until it cannot be seen. The other hand can go away alone. */
    private HandPose lower(HandPose pose, float by, float otherHandBy) {
        final float whole = 18 * reach();
        if (by == 0 && otherHandBy == 0) return pose;
        HandPose result = new HandPose();
        System.arraycopy(pose.joints.values, 0, result.joints.values, 0, pose.joints.values.length);
        if (pose.right == null) {
            result.joints.values[Joints.MOVE_Y] -= by * whole;
        } else {
            result.right = new HandPose.Arm(pose.right.fist.plus(new Vec3(0, -by * whole, 0)), pose.right.turn);
            result.left = new HandPose.Arm(pose.left.fist.plus(new Vec3(0, -(by + otherHandBy) * whole, 0)), pose.left.turn);
        }
        return result;
    }

    // ---- Drawing

    /** What is on the screen now, with everything. */
    private HandPose finalPose() { return lower(shown, ease(lowered), 1 - ease(otherHand)); }

    /** How much more the player sees than with the usual field of view. */
    private float reach() { return (float) (Math.tan(Math.toRadians(fov / 2.0)) / Math.tan(Math.toRadians(Selection.USUAL_HAND_FOV / 2.0))); }

    /** Another field of view is the same as things that are larger or smaller across the screen, but not nearer. */
    private Matrix lens(boolean isMirrored) {
        float size = 1 / reach();
        return Matrix.scale(isMirrored ? -size : size, size, 1);
    }

    /** In first person. The axes are the ones of the camera, which looks towards -z, and one unit is a sixteenth of a block. */
    public void draw(Arms arms, Painter painter) {
        if (!isShown() || shown == null) return;
        HandPose pose = finalPose();
        Matrix lens = lens(arms.isMirrored);
        Model model = Knives.model(knife, finish, tier);
        if (pose.right == null) {
            Matrix place = lens.times(Knives.onScreen(KnifeMoves.of(knife.id), size, pose.joints.screen()));
            painter.draw(model.texture, model.glows, true, out -> model.draw(0, place, pose.joints, out));
            drawTrail(lens, painter);
            return;
        }
        Matrix right = lens.times(ArmMoves.onScreen(pose.right, true)), left = lens.times(ArmMoves.onScreen(pose.left, false));
        if (arms.areShown) {
            drawArm(true, right, arms, arms.hasSleeve, painter);
            if (otherHand > 0) drawArm(false, left, arms, arms.hasOtherSleeve, painter);
        }
        Matrix place = lens.times(ArmMoves.of(knife.id).knifeOnScreen(pose, size));
        painter.draw(model.texture, model.glows, true, out -> model.draw(0, place, pose.joints, out));
        drawTrail(lens, painter);
    }

    private void drawTrail(Matrix lens, Painter painter) {
        if (!trail.isShown(clock)) return;
        int color = trailColor != 0 ? trailColor : Knives.trailColor(finish, tier);
        painter.paint(null, false, out -> trail.draw(clock, lens, color, out));
    }

    private static void drawArm(boolean isRight, Matrix place, Arms arms, boolean hasSleeve, Painter painter) {
        painter.draw(Texture.SKIN, false, false, out -> {
            SkinArm.get(isRight, arms.isSlim, arms.isMirrored, false).draw(0, place, null, out);
            if (hasSleeve) SkinArm.get(isRight, arms.isSlim, arms.isMirrored, true).draw(0, place, null, out);
        });
    }

    /** What the parts of the knife do while it comes out, for the third person. Null when nothing moves. */
    public Joints handJoints() {
        if (clip != Clip.TAKE_OUT || knife == null) return null;
        Joints joints = new Joints();
        KnifeMoves.of(knife.id).takeOut.addTo(joints, (float) (clock - start));
        return joints;
    }

    // For the tests
    HandPose pose() { return shown == null ? null : finalPose(); }
}
