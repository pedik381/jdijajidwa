package betelgeise.hack.utils;

import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;

public final class SmartRandom {

    public static final int GAUSS = 0, UNIFORM = 1, EXP = 2, PARETO = 3, POISSON = 4;
    private static final int STREAMS = 5;

    private static final Random[] rng = new Random[STREAMS];

    private static final long[] calls = new long[STREAMS];
    private static final double[] sum = new double[STREAMS];
    private static final double[] sumSq = new double[STREAMS];
    private static final double[] min = new double[STREAMS];
    private static final double[] max = new double[STREAMS];
    private static final long[] humanHits = new long[STREAMS];
    private static final long[] humanTries = new long[STREAMS];

    private static final double[] expectLo = { -3.0, 0.0, 0.0, 0.0, 0.0 };
    private static final double[] expectHi = {  3.0, 1.0, 3.0, 5.0, 8.0 };

    static {
        for (int i = 0; i < STREAMS; i++) {
            long seed = ThreadLocalRandom.current().nextLong()
                    ^ (System.nanoTime() << (i * 7))
                    ^ ((long) i * 0x9E3779B97F4A7C15L)
                    ^ (Runtime.getRuntime().freeMemory() * 31L);
            rng[i] = new Random(seed);
            min[i] = Double.MAX_VALUE;
            max[i] = -Double.MAX_VALUE;
        }
    }

    private SmartRandom() {}

    public static double gauss(double sigma) {
        double v = rng[GAUSS].nextGaussian() * sigma;
        track(GAUSS, v / Math.max(1e-9, sigma));
        return v;
    }

    public static double gauss(double mean, double sigma) {
        double v = mean + rng[GAUSS].nextGaussian() * sigma;
        track(GAUSS, (v - mean) / Math.max(1e-9, sigma));
        return v;
    }

    public static double uniform() {
        double v = rng[UNIFORM].nextDouble();
        track(UNIFORM, v);
        return v;
    }

    public static double uniform(double lo, double hi) {
        double v = lo + rng[UNIFORM].nextDouble() * (hi - lo);
        track(UNIFORM, (v - lo) / Math.max(1e-9, hi - lo));
        return v;
    }

    public static int uniformInt(int lo, int hi) {
        if (hi <= lo) return lo;
        int v = lo + rng[UNIFORM].nextInt(hi - lo + 1);
        track(UNIFORM, (double)(v - lo) / (hi - lo));
        return v;
    }

    public static double exp(double mean) {
        double u = 1.0 - rng[EXP].nextDouble();
        double v = -Math.log(u) * mean;
        track(EXP, v / Math.max(1e-9, mean));
        return v;
    }

    public static double pareto(double alpha, double xm) {
        double u = 1.0 - rng[PARETO].nextDouble();
        double v = xm / Math.pow(u, 1.0 / alpha);
        track(PARETO, v / Math.max(1e-9, xm));
        return v;
    }

    public static int poisson(double lambda) {
        double L = Math.exp(-lambda);
        int k = 0;
        double p = 1.0;
        do {
            k++;
            p *= rng[POISSON].nextDouble();
        } while (p > L && k < 100);
        k--;
        track(POISSON, k);
        return k;
    }

    private static void track(int s, double v) {
        calls[s]++;
        sum[s] += v;
        sumSq[s] += v * v;
        if (v < min[s]) min[s] = v;
        if (v > max[s]) max[s] = v;
        humanTries[s]++;
        if (v >= expectLo[s] && v <= expectHi[s]) humanHits[s]++;
    }

    public static void setExpected(int s, double lo, double hi) {
        expectLo[s] = lo;
        expectHi[s] = hi;
    }

    public static double mean(int s) { return calls[s] == 0 ? 0 : sum[s] / calls[s]; }
    public static double variance(int s) {
        if (calls[s] < 2) return 0;
        double m = mean(s);
        return sumSq[s] / calls[s] - m * m;
    }
    public static double stddev(int s) { return Math.sqrt(Math.max(0, variance(s))); }
    public static double min(int s)  { return min[s] == Double.MAX_VALUE ? 0 : min[s]; }
    public static double max(int s)  { return max[s] == -Double.MAX_VALUE ? 0 : max[s]; }
    public static long calls(int s)  { return calls[s]; }

    public static double humanPercent(int s) {
        return humanTries[s] == 0 ? 0 : 100.0 * humanHits[s] / humanTries[s];
    }

    public static boolean suspicious(int s) {
        if (humanTries[s] < 200) return false;
        double p = humanPercent(s);
        return p < 60.0 || p > 99.9;
    }

    public static void maybeRotate(long totalCallsThreshold) {
        long total = 0;
        for (long c : calls) total += c;
        if (total > totalCallsThreshold && (total & 0x3FFF) == 0) {
            for (int i = 0; i < STREAMS; i++) {
                rng[i] = new Random(rng[i].nextLong() ^ System.nanoTime());
            }
        }
    }

    public static String report() {
        StringBuilder sb = new StringBuilder();
        String[] n = {"GAUSS","UNI","EXP","PARETO","POIS"};
        for (int i = 0; i < STREAMS; i++) {
            sb.append(String.format("%s μ=%.2f σ=%.2f [%.2f..%.2f] human=%.1f%%%s",
                    n[i], mean(i), stddev(i), min(i), max(i), humanPercent(i),
                    suspicious(i) ? " ⚠" : ""));
            if (i < STREAMS - 1) sb.append("\n");
        }
        return sb.toString();
    }
}