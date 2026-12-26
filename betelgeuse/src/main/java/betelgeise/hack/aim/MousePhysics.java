package betelgeise.hack.aim;

public final class MousePhysics {

    public static final int DEFAULT_DPI = 1600;
    public static final int DEFAULT_POLLING_HZ = 1000;

    public static double f2FromSensitivity(double sens) {
        double f = sens * 0.6 + 0.2;
        return f * f * f * 8.0;
    }

    public static double degreesPerCount(double sens) {
        return f2FromSensitivity(sens);
    }

    public static double degreesPerCountPitch(double sens) {
        return degreesPerCount(sens) * 0.15;
    }

    public static double countsPerMm(double dpi) {
        return dpi / 25.4;
    }

    public static double countsPerCm(double dpi) {
        return dpi / 2.54;
    }

    public static double degreesPerMm(double dpi, double sens) {
        return countsPerMm(dpi) * degreesPerCount(sens);
    }

    public static double mmPerDegree(double dpi, double sens) {
        double d = degreesPerMm(dpi, sens);
        return d > 1e-9 ? 1.0 / d : 0.0;
    }

    public static int pixelsPerDegree(double sens) {
        return (int) Math.max(1, Math.round(1.0 / degreesPerCount(sens)));
    }

    public static int degreesToPixelsYaw(double deg, double sens) {
        return (int) Math.round(deg / degreesPerCount(sens));
    }

    public static int degreesToPixelsPitch(double deg, double sens) {
        return (int) Math.round(deg / degreesPerCountPitch(sens));
    }

    public static double pixelsToDegreesYaw(int px, double sens) {
        return px * degreesPerCount(sens);
    }

    public static double pixelsToDegreesPitch(int px, double sens) {
        return px * degreesPerCountPitch(sens);
    }

    public static int samplesPerTick(int pollingHz) {
        return Math.max(1, pollingHz / 20);
    }

    public static double msPerSample(int pollingHz) {
        return 1000.0 / Math.max(1, pollingHz);
    }

    public static double[] splitTickAcrossSamples(double totalDelta, int samples) {
        double[] out = new double[Math.max(1, samples)];
        for (int i = 0; i < out.length; i++) out[i] = totalDelta / out.length;
        return out;
    }
}