package betelgeise.hack.aim;

public class SpringDamper {

    public static double accel(double x, double v, double k, double c) {
        return k * x - c * v;
    }

    public static double[] fit(double[] x, double[] v, double[] a, int n) {
        if (n < 4) return new double[]{0.35, 0.5};
        double sxx = 0, sxv = 0, svv = 0, sax = 0, sav = 0;
        for (int i = 0; i < n; i++) {
            sxx += x[i] * x[i];
            sxv += -x[i] * v[i];
            svv += v[i] * v[i];
            sax += x[i] * a[i];
            sav += -v[i] * a[i];
        }
        double det = sxx * svv - sxv * sxv;
        if (Math.abs(det) < 1e-6) return new double[]{0.35, 0.5};
        double k = (sax * svv - sxv * sav) / det;
        double c = (sxx * sav - sxv * sax) / det;
        k = Math.max(0.02, Math.min(1.20, k));
        c = Math.max(0.05, Math.min(1.80, c));
        return new double[]{k, c};
    }

    public static double dampingRatio(double k, double c) {
        if (k <= 1e-9) return c > 0 ? 1.0 : 0.0;
        return c / (2.0 * Math.sqrt(k));
    }

    public static double naturalFreq(double k) {
        return k > 0 ? Math.sqrt(k) : 0;
    }

    public static String regime(double zeta) {
        if (zeta < 0.85) return "under";
        if (zeta > 1.15) return "over";
        return "crit";
    }
}