package rekaclient.cosmetics;

import java.util.Arrays;

/** Draws the cosmetics without the graphics card: the small pictures of the menu, and the icons of the knives. */
public final class Preview {
    private static final int SMOOTHING = 2; // Each pixel is the average of a square of this size
    private static Model mannequin;

    private final int width, height;
    private final int[] colors;
    private final float[] depths;
    private Matrix camera = Matrix.IDENTITY;
    private float zoom = 1, perspective = 90;

    private Preview(int width, int height) {
        this.width = width * SMOOTHING;
        this.height = height * SMOOTHING;
        colors = new int[this.width * this.height];
        depths = new float[colors.length];
        Arrays.fill(depths, -1e9f);
    }

    // ---- What can be shown

    /** A player with everything on. */
    public static Image player(Selection selection, int width, int height, float yaw, double time) {
        Preview preview = new Preview(width, height);
        preview.look(new Vec3(0, 19, 0), yaw, 8, Math.min(height, width * 5 / 4) / 58f);
        if (mannequin == null) mannequin = Model.read("cosmetics/mannequin.bin");
        preview.draw(mannequin, 0, Matrix.IDENTITY, null);
        for (Slot slot : Slot.WORN) {
            Item item = selection.get(slot);
            if (item != null) preview.draw(Catalog.model(item), time, Matrix.IDENTITY, null);
        }
        Item knife = selection.get(Slot.KNIFE);
        if (knife != null) {
            Hold hold = KnifeMoves.of(knife.id).inHand.resized(selection.knifeSize); // The arm of the mannequin is a little raised
            Matrix hand = Matrix.move(5, 22, 0).times(Matrix.turnX(18)).times(Matrix.move(1, -10, -2)).times(Matrix.turnX(-90));
            preview.draw(Knives.model(knife, selection.get(Slot.FINISH), Tier.DIAMOND), 0, hand.times(Knives.inHand(hold)), null);
        }
        return preview.picture();
    }

    /** One thing alone, as large as possible. */
    public static Image item(Item item, Selection selection, int size) {
        if (!item.slot.isInHand()) return fill(Catalog.model(item), size, item.slot.isBehind() ? 160 : -30, item.slot == Slot.AURA ? 28 : 10, new Vec3(0, 20, 0), Matrix.IDENTITY, 0.4);
        Item knife = item.slot == Slot.KNIFE ? item : selection.get(Slot.KNIFE), finish = item.slot == Slot.FINISH ? item : selection.get(Slot.FINISH);
        if (knife == null) knife = Catalog.items(Slot.KNIFE).get(0);
        return fill(Knives.once(knife, finish, Tier.DIAMOND), size, 14, 0, new Vec3(0, 8, 0), Matrix.move(0, 8, 0).times(Matrix.turnZ(-40)).times(Matrix.move(0, -8, 0)), 0);
    }

    static Image alone(Model knife, int size) {
        return fill(knife, size, 180, 0, new Vec3(0, 8, 0), Matrix.move(0, 8, 0).times(Matrix.turnZ(-135)).times(Matrix.move(0, -8, 0)), 0);
    }

    /** As the player sees it: takes the knife out, strikes and looks at it, again and again. */
    public static Image firstPerson(Selection selection, int width, int height, double time) {
        Preview preview = new Preview(width, height);
        Item knife = selection.get(Slot.KNIFE);
        if (knife == null) return preview.picture();
        preview.perspective = 1;
        preview.zoom = preview.height / 2f / (float) Math.tan(Math.toRadians(selection.handFov / 2f));
        preview.camera = Matrix.move(0, 0, 1); // The distance of the camera is counted from there
        Model model = Knives.model(knife, selection.get(Slot.FINISH), Tier.DIAMOND);
        HandPose pose = demonstration(knife, selection.holdsLikeCs, selection.handFov, (float) time);
        if (pose.right != null) {
            Matrix right = ArmMoves.onScreen(pose.right, true);
            preview.draw(mannequinArm(true), 0, right, null);
            preview.draw(mannequinArm(false), 0, ArmMoves.onScreen(pose.left, false), null);
            preview.draw(model, 0, ArmMoves.of(knife.id).knifeOnScreen(pose, selection.knifeSize), pose.joints);
        } else {
            preview.draw(model, 0, Knives.onScreen(KnifeMoves.of(knife.id), selection.knifeSize, pose.joints.screen()), pose.joints);
        }
        return preview.picture();
    }

    /** Everything that a knife can do, one thing after the other and again. */
    static HandPose demonstration(Item knife, boolean isLikeCs, int fov, float time) {
        final float slash = 0.4f, rest = 0.5f;
        KnifeMoves moves = KnifeMoves.of(knife.id);
        ArmMoves arms = ArmMoves.of(knife.id);
        Act takeOut = isLikeCs ? arms.takeOut.knife : moves.takeOut, inspect = isLikeCs ? arms.inspects.get(0).knife : moves.inspects[0];
        HandPose pose = new HandPose();
        time %= takeOut.length + inspect.length + 2 * slash + 4 * rest;
        if (time < takeOut.length) {
            if (isLikeCs) arms.pose(arms.takeOut, time, fov, pose);
            else takeOut.addTo(pose.joints, time);
            return pose;
        }
        time -= takeOut.length + rest;
        for (int side = 0; side < 2; side++) {
            if (time >= 0 && time < slash) {
                if (isLikeCs) arms.pose(arms.slashes[side], time / slash, fov, pose);
                else {
                    moves.slashes[side].addTo(pose.joints, time / slash);
                    KnifeMoves.ARM.addTo(pose.joints, time / slash);
                }
                return pose;
            }
            if (time < 0) break;
            time -= slash + rest;
        }
        boolean isInspecting = time > 0 && time < inspect.length;
        if (isLikeCs) {
            if (isInspecting) arms.pose(arms.inspects.get(0), time, fov, pose);
            else arms.rest(fov, pose);
        } else if (isInspecting) {
            inspect.addTo(pose.joints, time);
        }
        return pose;
    }

    private static final Model[] MANNEQUIN_ARMS = new Model[2];

    private static Model mannequinArm(boolean isRight) {
        int index = isRight ? 0 : 1;
        if (MANNEQUIN_ARMS[index] == null) MANNEQUIN_ARMS[index] = Model.read("cosmetics/arm_" + (isRight ? "right" : "left") + ".bin");
        return MANNEQUIN_ARMS[index];
    }

    // ---- Drawing

    private void look(Vec3 target, float yaw, float pitch, float newZoom) {
        // The front of the player is at -z, and the camera looks from +z
        camera = Matrix.turnX(pitch).times(Matrix.turnY(180 + yaw)).times(Matrix.move(target.x, -target.y, -target.z));
        zoom = newZoom * SMOOTHING;
    }

    private void draw(Model model, double time, Matrix place, Joints joints) {
        Matrix[] places = model.places(time, camera.times(place), null, joints);
        Image texture = model.texture.image();
        float[] corners = new float[20];
        for (int i = 0; i < places.length; i++) {
            Bone bone = model.bones[i];
            Matrix matrix = places[i];
            float[] quads = bone.quads;
            for (int at = 0; at < quads.length; at += Bone.QUAD) {
                for (int c = 0; c < 20; c += 5) {
                    float x = quads[at + c], y = quads[at + c + 1], z = quads[at + c + 2];
                    corners[c] = matrix.x(x, y, z);
                    corners[c + 1] = matrix.y(x, y, z);
                    corners[c + 2] = matrix.z(x, y, z);
                    corners[c + 3] = quads[at + c + 3] * texture.width;
                    corners[c + 4] = quads[at + c + 4] * texture.height;
                }
                float light = 1; // The one of the knives is in their texture
                if (!bone.isMesh && !model.glows) light = light(corners);
                for (int c = 0; c < 20; c += 5) project(corners, c);
                drawTriangle(corners, 0, 5, 10, texture, light, bone.isMesh);
                drawTriangle(corners, 0, 10, 15, texture, light, bone.isMesh);
            }
        }
    }

    /** Both sides are lit: some parts have no thickness. */
    private static float light(float[] c) {
        Vec3 a = new Vec3(c[5] - c[0], c[6] - c[1], c[7] - c[2]), b = new Vec3(c[15] - c[0], c[16] - c[1], c[17] - c[2]);
        Vec3 normal = a.cross(b);
        float length = normal.length();
        if (length < 1e-6f) return 1;
        float front = Math.abs(normal.z) / length, top = Math.abs(normal.y) / length, side = Math.abs(normal.x) / length;
        return Math.max(0.45f, Math.min(1, 0.62f * front + 0.95f * top * top + 0.42f * side * side + 0.32f));
    }

    private void project(float[] corners, int at) {
        float size = zoom * perspective / Math.max(perspective - corners[at + 2], 1);
        corners[at] = width / 2f + corners[at] * size;
        corners[at + 1] = height / 2f - corners[at + 1] * size;
    }

    private static float least(float a, float b, float c) { return Math.min(a, Math.min(b, c)); }
    private static float most(float a, float b, float c) { return Math.max(a, Math.max(b, c)); }
    private static int clamp(int value, int low, int high) { return Math.max(low, Math.min(high, value)); }

    private void drawTriangle(float[] v, int p, int q, int r, Image texture, float light, boolean isMesh) {
        float px = v[p], py = v[p + 1], pz = v[p + 2], qx = v[q] - px, qy = v[q + 1] - py, qz = v[q + 2] - pz, rx = v[r] - px, ry = v[r + 1] - py, rz = v[r + 2] - pz;
        float area = qx * ry - qy * rx;
        if (Math.abs(area) < 1e-6f) return;
        int left = Math.max(0, (int) Math.floor(px + least(0, qx, rx))), right = Math.min(width - 1, (int) Math.ceil(px + most(0, qx, rx)));
        int top = Math.max(0, (int) Math.floor(py + least(0, qy, ry))), bottom = Math.min(height - 1, (int) Math.ceil(py + most(0, qy, ry)));
        if (left > right || top > bottom) return;

        // The texture is read inside of the face only: its edges must not take the color of the neighbours
        float au = v[p + 3], av = v[p + 4], bu = v[q + 3], bv = v[q + 4], cu = v[r + 3], cv = v[r + 4];
        int uLow = Math.max(0, (int) Math.floor(least(au, bu, cu) + 0.001f)), uHigh = Math.min(texture.width - 1, Math.max(uLow, (int) Math.ceil(most(au, bu, cu) - 0.001f) - 1));
        int vLow = Math.max(0, (int) Math.floor(least(av, bv, cv) + 0.001f)), vHigh = Math.min(texture.height - 1, Math.max(vLow, (int) Math.ceil(most(av, bv, cv) - 0.001f) - 1));
        int brightness = (int) (Math.min(light, 1) * 256);

        int reach = 0; // Seen from far away, a pixel is the average of several ones of a fine texture
        if (isMesh) {
            float used = Math.abs((bu - au) * (cv - av) - (bv - av) * (cu - au));
            reach = clamp((int) (Math.sqrt(used / Math.abs(area)) / 2 + 0.3), 0, 3);
        }

        // Everything changes by the same amount from a pixel to the next one
        float stepB = ry / area, stepC = -qy / area;
        float stepZ = stepB * qz + stepC * rz, stepU = stepB * (bu - au) + stepC * (cu - au), stepV = stepB * (bv - av) + stepC * (cv - av);
        for (int y = top; y <= bottom; y++) {
            float dx = left + 0.5f - px, dy = y + 0.5f - py;
            float wb = (dx * ry - dy * rx) / area, wc = (qx * dy - qy * dx) / area;
            float wa = 1 - wb - wc, stepA = -stepB - stepC;
            float first = 0, last = right - left; // The part of the line that is inside of the triangle
            for (int edge = 0; edge < 3; edge++) { // start + step × x ≥ 0
                float start = edge == 0 ? wb : edge == 1 ? wc : wa, step = edge == 0 ? stepB : edge == 1 ? stepC : stepA;
                if (step > 0) first = Math.max(first, -start / step);
                else if (step < 0) last = Math.min(last, -start / step);
                else if (start < 0) last = -1;
            }
            int begin = (int) Math.ceil(first), end = (int) Math.floor(last);
            if (begin > end) continue;

            wb += stepB * begin;
            wc += stepC * begin;
            float depth = pz + wb * qz + wc * rz, u = au + wb * (bu - au) + wc * (cu - au), w = av + wb * (bv - av) + wc * (cv - av);
            int index = y * width + left + begin;
            for (int x = begin; x <= end; x++, index++, depth += stepZ, u += stepU, w += stepV) {
                if (depth <= depths[index]) continue;
                int column = clamp((int) u, uLow, uHigh), row = clamp((int) w, vLow, vHigh);
                int color = texture.pixels[row * texture.width + column];
                if (reach > 0) color = average(texture, column, row, reach, color);
                if (color >>> 24 == 0) continue;
                depths[index] = depth;
                colors[index] = Colors.of(255, Colors.red(color) * brightness >> 8, Colors.green(color) * brightness >> 8, Colors.blue(color) * brightness >> 8);
            }
        }
    }

    private static int average(Image texture, int column, int row, int reach, int usual) {
        int red = 0, green = 0, blue = 0, count = 0;
        for (int i = -reach; i <= reach; i++)
            for (int j = -reach; j <= reach; j++) {
                int other = texture.get(column + i, row + j);
                if (other >>> 24 == 0) continue;
                red += Colors.red(other);
                green += Colors.green(other);
                blue += Colors.blue(other);
                count++;
            }
        return count == 0 ? usual : Colors.of(255, red / count, green / count, blue / count);
    }

    private Image picture() {
        Image result = new Image(width / SMOOTHING, height / SMOOTHING);
        for (int y = 0; y < result.height; y++)
            for (int x = 0; x < result.width; x++) {
                int red = 0, green = 0, blue = 0, count = 0;
                for (int i = 0; i < SMOOTHING * SMOOTHING; i++) {
                    int color = colors[(y * SMOOTHING + i / SMOOTHING) * width + x * SMOOTHING + i % SMOOTHING];
                    if (color == 0) continue;
                    red += Colors.red(color);
                    green += Colors.green(color);
                    blue += Colors.blue(color);
                    count++;
                }
                if (count > 0) result.set(x, y, Colors.of(255 * count / (SMOOTHING * SMOOTHING), red / count, green / count, blue / count));
            }
        return result;
    }

    private static Image fill(Model model, int size, float yaw, float pitch, Vec3 target, Matrix place, double time) {
        float zoom = size / 90f;
        for (int attempt = 0; ; attempt++) {
            Preview preview = new Preview(size, size);
            preview.look(target, yaw, pitch, zoom);
            preview.draw(model, time, place, null);
            Image picture = preview.picture();
            if (attempt == 2) return picture;

            int left = size, right = -1, top = size, bottom = -1;
            for (int y = 0; y < size; y++)
                for (int x = 0; x < size; x++) {
                    if (picture.get(x, y) >>> 24 == 0) continue;
                    left = Math.min(left, x);
                    right = Math.max(right, x);
                    top = Math.min(top, y);
                    bottom = Math.max(bottom, y);
                }
            if (right < left) return picture;
            // Moves the target to the middle of what was drawn: only the axes of the picture count
            float half = size / 2f, shiftX = ((left + right + 1) / 2f - half) / zoom, shiftY = (half - (top + bottom + 1) / 2f) / zoom;
            Vec3 shift = Matrix.turnY(-180 - yaw).times(Matrix.turnX(-pitch)).times(new Vec3(shiftX, shiftY, 0));
            target = new Vec3(target.x - shift.x, target.y + shift.y, target.z + shift.z);
            zoom *= size * 0.92f / (Math.max(right - left, bottom - top) + 1);
        }
    }
}
