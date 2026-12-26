package betelgeise.hack.aim;

public class WelfordStat {
    public long n = 0;
    public double mean = 0;
    public double m2 = 0;
    public double min = Double.MAX_VALUE;
    public double max = -Double.MAX_VALUE;

    public void add(double x) {
        n++;
        double d = x - mean;
        mean += d / n;
        m2 += d * (x - mean);
        if (x < min) min = x;
        if (x > max) max = x;
    }

    public double variance() { return n < 2 ? 0 : m2 / (n - 1); }
    public double stddev() { return Math.sqrt(variance()); }
    public double safeMean() { return n == 0 ? 0 : mean; }

    public void reset() {
        n = 0; mean = 0; m2 = 0;
        min = Double.MAX_VALUE;
        max = -Double.MAX_VALUE;
    }
}