package betelgeise.hack.event;

public class EventUpdate {

    public enum Stage {
        PRE,
        POST
    }

    private final Stage stage;
    private float yaw;
    private float pitch;
    private boolean onGround;

    public EventUpdate(Stage stage, float yaw, float pitch, boolean onGround) {
        this.stage = stage;
        this.yaw = yaw;
        this.pitch = pitch;
        this.onGround = onGround;
    }

    public Stage getStage() {
        return stage;
    }

    public float getYaw() {
        return yaw;
    }

    public void setYaw(float yaw) {
        this.yaw = yaw;
    }

    public float getPitch() {
        return pitch;
    }

    public void setPitch(float pitch) {
        this.pitch = pitch;
    }

    public boolean isOnGround() {
        return onGround;
    }

    public void setOnGround(boolean onGround) {
        this.onGround = onGround;
    }
}