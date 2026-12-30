package rekaclient.legacy;

import net.minecraft.entity.Entity;
import rekaclient.Reka;

/** Looks around without turning the player. */
public final class Look {
    private Look() {}

    /** The camera takes the angles of the entity: it gets ours for this time. */
    public static void with(Entity camera, Runnable work) {
        if (camera == null || !Reka.mods.freeLook.isLooking()) {
            work.run();
            return;
        }
        float yaw = camera.yaw, yawBefore = camera.prevYaw, pitch = camera.pitch, pitchBefore = camera.prevPitch;
        camera.yaw = camera.prevYaw = Reka.mods.freeLook.yaw();
        camera.pitch = camera.prevPitch = Reka.mods.freeLook.pitch();
        try {
            work.run();
        } finally {
            camera.yaw = yaw;
            camera.prevYaw = yawBefore;
            camera.pitch = pitch;
            camera.prevPitch = pitchBefore;
        }
    }
}
