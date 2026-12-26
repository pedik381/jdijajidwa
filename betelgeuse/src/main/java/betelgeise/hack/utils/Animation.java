package betelgeise.hack.utils;

public class Animation {
    private float value;
    private float target;
    private long lastMS;
    private final float speed;
    private final Direction direction;

    public Animation(float value, float speed, Direction direction) {
        this.value = value;
        this.speed = speed;
        this.direction = direction;
        this.lastMS = System.currentTimeMillis();
        this.target = value;
    }

    public void setValue(float value) {
        this.value = value;
        this.lastMS = System.currentTimeMillis();
    }

    public void setTarget(float target) {
        this.target = target;
    }

    public float getValue() {
        long delta = System.currentTimeMillis() - lastMS;
        if (delta > 0) {
            lastMS = System.currentTimeMillis();
            float step = delta / 1000.0f * speed;
            if (direction == Direction.FORWARDS) {
                value = Math.min(value + step, target);
            } else {
                value = Math.max(value - step, target);
            }
        }
        return value;
    }

    public boolean isFinished() {
        return direction == Direction.FORWARDS ? value >= target : value <= target;
    }
}