package betelgeise.hack.aim;

import betelgeise.hack.utils.SmartRandom;

public final class HumanMotion {

    public static final double FITTS_A = 0.100;
    public static final double FITTS_B = 0.150;

    public static double fittsTime(double distance, double targetWidth) {
        if (distance <= 0 || targetWidth <= 0) return FITTS_A;
        double id = log2(2.0 * distance / targetWidth);
        return FITTS_A + FITTS_B * Math.max(0, id);
    }

    public static double fittsIndex(double distance, double targetWidth) {
        if (distance <= 0 || targetWidth <= 0) return 0;
        return log2(2.0 * distance / targetWidth);
    }

    public static double minJerk(double t) {
        t = clamp(t, 0, 1);
        double t2 = t * t, t3 = t2 * t, t4 = t3 * t, t5 = t4 * t;
        return 10 * t3 - 15 * t4 + 6 * t5;
    }

    public static double minJerkVel(double t) {
        t = clamp(t, 0, 1);
        double t2 = t * t, t3 = t2 * t, t4 = t3 * t;
        return 30 * t2 - 60 * t3 + 30 * t4;
    }

    public static double minJerkAcc(double t) {
        t = clamp(t, 0, 1);
        double t2 = t * t, t3 = t2 * t;
        return 60 * t - 180 * t2 + 120 * t3;
    }

    public static double saccadeVelCurve(double t, double peakAt) {
        t = clamp(t, 0, 1);
        peakAt = clamp(peakAt, 0.15, 0.85);
        double w = peakAt < 0.5 ? peakAt * 2 : (1 - peakAt) * 2;
        double x = (t - peakAt) / Math.max(0.02, w);
        return Math.exp(-x * x * 3.5);
    }

    public static double tremor(double timeSec, double freqHz, double amp) {
        double s = Math.sin(2 * Math.PI * freqHz * timeSec);
        double s2 = 0.35 * Math.sin(2 * Math.PI * freqHz * 2.13 * timeSec + 1.7);
        double s3 = 0.15 * Math.sin(2 * Math.PI * freqHz * 3.7 * timeSec + 0.4);
        return amp * (s + s2 + s3);
    }

    public static double reactionSeconds(double meanMs, double cvPercent) {
        double mu = Math.log(Math.max(1.0, meanMs));
        double sigma = Math.max(0.02, cvPercent * 0.01);
        return Math.exp(mu + sigma * SmartRandom.gauss(1.0)) / 1000.0;
    }

    public static double fatigueFactor(double activeSec, double ratePerSec) {
        return Math.exp(-Math.max(0, ratePerSec) * Math.max(0, activeSec));
    }

    public static double comfortBoost(double pitch, double comfortPitch, double spread) {
        double d = (pitch - comfortPitch) / Math.max(0.1, spread);
        return Math.exp(-d * d);
    }

    public static double crossCoupling(double yawVel, double bias) {
        return bias * yawVel;
    }

    public static int saccadeCount(double distanceDeg, double errorDeg) {
        double ratio = distanceDeg / Math.max(0.5, errorDeg);
        if (ratio < 2) return 1;
        if (ratio < 6) return 2;
        if (ratio < 14) return 3 + (SmartRandom.uniformInt(0, 1));
        return 4 + SmartRandom.uniformInt(0, 2);
    }

    public static double residualError(double initErr, int saccades, double attenPer) {
        return initErr * Math.pow(clamp(attenPer, 0.1, 0.95), saccades);
    }

    private static double log2(double x) { return Math.log(x) / Math.log(2); }
    private static double clamp(double v, double lo, double hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }
}