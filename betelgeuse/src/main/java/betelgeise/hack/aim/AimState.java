package betelgeise.hack.aim;

public enum AimState {
    IDLE, ACQUIRE, TRACK, FLICK, RECOVER, OVERSHOOT, TREMOR, MICRO, DISENGAGE, CHASE;

    public static final int COUNT = values().length;
    public static final AimState[] ALL = values();

    public static AimState byId(int id) {
        return (id >= 0 && id < COUNT) ? ALL[id] : IDLE;
    }
}