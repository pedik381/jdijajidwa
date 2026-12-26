package betelgeise.hack.event;

public class EventFreeLook {
    private static boolean active = false;
    private static boolean movementCorrection = true; 
    private static float yaw;
    private static float pitch;
    private static float freeYaw = 0.0f;
    private static float freePitch = 0.0f;

    public static void enable(float targetYaw, float targetPitch) {
        if (!active) {
            freeYaw = targetYaw;
            freePitch = targetPitch;
        }
        active = true;
        yaw = targetYaw;
        pitch = targetPitch;
    }

    public static void disable() {
        active = false;
    }

    public static boolean isActive() {
        return active;
    }

    public static void setMovementCorrection(boolean enabled) {
        movementCorrection = enabled;
    }

    public static boolean isMovementCorrectionEnabled() {
        return movementCorrection;
    }

    public static void addMouseDelta(double dx, double dy) {
        if (!active) return;
        freeYaw += (float) (dx * 0.15);
        freePitch = (float) Math.max(-90.0, Math.min(90.0, freePitch + (dy * 0.15)));
    }

    public static float getFreeCameraYaw() {
        return freeYaw;
    }

    public static float getFreeCameraPitch() {
        return freePitch;
    }

    public static float getYaw() {
        return yaw;
    }

    public static float getPitch() {
        return pitch;
    }
}