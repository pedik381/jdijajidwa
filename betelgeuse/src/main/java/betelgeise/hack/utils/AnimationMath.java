package betelgeise.hack.utils;

public class AnimationMath {
    public static float fast(float current, float target, float speed) {
        if (current < target) {
            current += speed;
            if (current > target) current = target;
        } else if (current > target) {
            current -= speed;
            if (current < target) current = target;
        }
        return current;
    }

    public static double fast(double current, double target, double speed) {
        if (current < target) {
            current += speed;
            if (current > target) current = target;
        } else if (current > target) {
            current -= speed;
            if (current < target) current = target;
        }
        return current;
    }
}