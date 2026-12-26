package betelgeise.hack.event;

public class EventMotion extends Event {
    
    public static EventMotion CURRENT;
    private double x;
    private double y;
    private double z;
    private float yaw;
    private float pitch;
    private float renderYaw;
    private float renderPitch;
    private boolean rotationsModified = false; 
    private boolean onGround;
    private boolean alwaysSend;

    public EventMotion(Event.Type type, double x, double y, double z, float yaw, float pitch, boolean onGround) {
        this.setType(type);
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
        this.pitch = pitch;
        this.renderYaw = yaw;
        this.renderPitch = pitch;
        this.onGround = onGround;
        this.alwaysSend = false;
    }
    
    public float getYaw() {
        return this.yaw;
    }

    public void setYaw(float yaw) {
        this.yaw = yaw;
        this.rotationsModified = true;
    }

    public float getPitch() {
        return this.pitch;
    }

    public void setPitch(float pitch) {
        this.pitch = pitch;
        this.rotationsModified = true;
    }

    public float getRenderYaw() {
        return this.renderYaw;
    }

    public void setRenderYaw(float renderYaw) {
        this.renderYaw = renderYaw;
    }

    public float getRenderPitch() {
        return this.renderPitch;
    }

    public void setRenderPitch(float renderPitch) {
        this.renderPitch = renderPitch;
    }

    public boolean areRotationsModified() {
        return this.rotationsModified;
    }

    public double getX() {
        return this.x;
    }

    public void setX(double x) {
        this.x = x;
    }

    public double getY() {
        return this.y;
    }

    public void setY(double y) {
        this.y = y;
    }

    public double getZ() {
        return this.z;
    }

    public void setZ(double z) {
        this.z = z;
    }

    public boolean isOnGround() {
        return this.onGround;
    }

    public void setOnGround(boolean onGround) {
        this.onGround = onGround;
    }

    public boolean isAlwaysSend() {
        return this.alwaysSend;
    }

    public void setAlwaysSend(boolean alwaysSend) {
        this.alwaysSend = alwaysSend;
    }
}