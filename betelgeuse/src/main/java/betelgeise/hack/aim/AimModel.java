package betelgeise.hack.aim;

import betelgeise.hack.utils.SmartRandom;

public class AimModel {
    public static final int S = AimState.COUNT;

    public final StateSignature[] sigs = new StateSignature[S];
    public final double[][] transitions = new double[S][S];
    public final double[] transitionCounts = new double[S];

    public long totalSamples = 0;
    public long totalTicks = 0;

    private StateSignature[] priorCache = null;

    public AimModel() {
        for (int i = 0; i < S; i++) sigs[i] = new StateSignature();
    }

    private void initPriorFor(AimState s, StateSignature sig) {
        switch (s) {
            case IDLE:
                sig.springYaw = 0.02; sig.dampingYaw = 1.10;
                sig.springPitch = 0.012; sig.dampingPitch = 1.25;
                sig.noiseYaw.mean = 0.020; sig.noisePitch.mean = 0.008;
                sig.tremorYaw.mean = 0.025; sig.tremorPitch.mean = 0.010;
                sig.onTgtVelYaw.mean = 0.45; sig.onTgtVelPitch.mean = 0.16;
                sig.onTgtAccYaw.mean = 0.40; sig.onTgtAccPitch.mean = 0.14;
                sig.onTgtTremorYaw.mean = 0.022; sig.onTgtTremorPitch.mean = 0.008;
                sig.closePitchStep.mean = 0.04; sig.closePitchTremor.mean = 0.005;
                sig.closeYawStep.mean = 0.12; sig.closeYawTremor.mean = 0.012;
                sig.closePitchMoveRate.mean = 0.15;
                sig.velCapYaw = 20; sig.velCapPitch = 8;
                sig.accCapYaw = 8; sig.accCapPitch = 3;
                sig.pitchLazyRate.mean = 0.88; sig.yawLazyRate.mean = 0.75;
                break;
            case ACQUIRE:
                sig.springYaw = 0.35; sig.dampingYaw = 0.55;
                sig.springPitch = 0.18; sig.dampingPitch = 0.78;
                sig.noiseYaw.mean = 0.050; sig.noisePitch.mean = 0.018;
                sig.tremorYaw.mean = 0.035; sig.tremorPitch.mean = 0.012;
                sig.onTgtVelYaw.mean = 0.85; sig.onTgtVelPitch.mean = 0.25;
                sig.onTgtAccYaw.mean = 0.70; sig.onTgtAccPitch.mean = 0.20;
                sig.onTgtTremorYaw.mean = 0.030; sig.onTgtTremorPitch.mean = 0.010;
                sig.closePitchStep.mean = 0.08; sig.closePitchTremor.mean = 0.007;
                sig.closeYawStep.mean = 0.25; sig.closeYawTremor.mean = 0.018;
                sig.closePitchMoveRate.mean = 0.25;
                sig.velCapYaw = 40; sig.velCapPitch = 14;
                sig.accCapYaw = 16; sig.accCapPitch = 6;
                sig.pitchLazyRate.mean = 0.45; sig.yawLazyRate.mean = 0.10;
                break;
            case TRACK:
                sig.springYaw = 0.30; sig.dampingYaw = 0.60;
                sig.springPitch = 0.14; sig.dampingPitch = 0.85;
                sig.noiseYaw.mean = 0.030; sig.noisePitch.mean = 0.012;
                sig.tremorYaw.mean = 0.028; sig.tremorPitch.mean = 0.010;
                sig.onTgtVelYaw.mean = 0.65; sig.onTgtVelPitch.mean = 0.20;
                sig.onTgtAccYaw.mean = 0.50; sig.onTgtAccPitch.mean = 0.16;
                sig.onTgtTremorYaw.mean = 0.024; sig.onTgtTremorPitch.mean = 0.009;
                sig.closePitchStep.mean = 0.05; sig.closePitchTremor.mean = 0.006;
                sig.closeYawStep.mean = 0.18; sig.closeYawTremor.mean = 0.014;
                sig.closePitchMoveRate.mean = 0.20;
                sig.velCapYaw = 12; sig.velCapPitch = 5;
                sig.accCapYaw = 8; sig.accCapPitch = 3;
                sig.pitchLazyRate.mean = 0.65; sig.yawLazyRate.mean = 0.25;
                break;
            case FLICK:
                sig.springYaw = 0.65; sig.dampingYaw = 0.40;
                sig.springPitch = 0.32; sig.dampingPitch = 0.65;
                sig.noiseYaw.mean = 0.080; sig.noisePitch.mean = 0.028;
                sig.tremorYaw.mean = 0.020; sig.tremorPitch.mean = 0.008;
                sig.onTgtVelYaw.mean = 0.90; sig.onTgtVelPitch.mean = 0.28;
                sig.onTgtAccYaw.mean = 0.80; sig.onTgtAccPitch.mean = 0.22;
                sig.onTgtTremorYaw.mean = 0.025; sig.onTgtTremorPitch.mean = 0.010;
                sig.closePitchStep.mean = 0.10; sig.closePitchTremor.mean = 0.008;
                sig.closeYawStep.mean = 0.30; sig.closeYawTremor.mean = 0.020;
                sig.closePitchMoveRate.mean = 0.28;
                sig.velCapYaw = 80; sig.velCapPitch = 24;
                sig.accCapYaw = 25; sig.accCapPitch = 9;
                sig.pitchLazyRate.mean = 0.30; sig.yawLazyRate.mean = 0.05;
                break;
            case RECOVER:
                sig.springYaw = 0.20; sig.dampingYaw = 0.85;
                sig.springPitch = 0.10; sig.dampingPitch = 1.05;
                sig.noiseYaw.mean = 0.030; sig.noisePitch.mean = 0.010;
                sig.tremorYaw.mean = 0.025; sig.tremorPitch.mean = 0.008;
                sig.onTgtVelYaw.mean = 0.60; sig.onTgtVelPitch.mean = 0.18;
                sig.onTgtAccYaw.mean = 0.45; sig.onTgtAccPitch.mean = 0.14;
                sig.onTgtTremorYaw.mean = 0.022; sig.onTgtTremorPitch.mean = 0.008;
                sig.closePitchStep.mean = 0.05; sig.closePitchTremor.mean = 0.005;
                sig.closeYawStep.mean = 0.15; sig.closeYawTremor.mean = 0.012;
                sig.closePitchMoveRate.mean = 0.18;
                sig.velCapYaw = 20; sig.velCapPitch = 7;
                sig.accCapYaw = 10; sig.accCapPitch = 3.5;
                sig.pitchLazyRate.mean = 0.70; sig.yawLazyRate.mean = 0.35;
                break;
            case OVERSHOOT:
                sig.springYaw = 0.45; sig.dampingYaw = 0.35;
                sig.springPitch = 0.20; sig.dampingPitch = 0.65;
                sig.noiseYaw.mean = 0.060; sig.noisePitch.mean = 0.020;
                sig.tremorYaw.mean = 0.035; sig.tremorPitch.mean = 0.012;
                sig.onTgtVelYaw.mean = 0.75; sig.onTgtVelPitch.mean = 0.22;
                sig.onTgtAccYaw.mean = 0.60; sig.onTgtAccPitch.mean = 0.18;
                sig.onTgtTremorYaw.mean = 0.028; sig.onTgtTremorPitch.mean = 0.010;
                sig.closePitchStep.mean = 0.06; sig.closePitchTremor.mean = 0.006;
                sig.closeYawStep.mean = 0.20; sig.closeYawTremor.mean = 0.015;
                sig.closePitchMoveRate.mean = 0.22;
                sig.velCapYaw = 45; sig.velCapPitch = 14;
                sig.accCapYaw = 15; sig.accCapPitch = 5;
                sig.pitchLazyRate.mean = 0.50; sig.yawLazyRate.mean = 0.18;
                break;
            case TREMOR:
                sig.springYaw = 0.70; sig.dampingYaw = 0.70;
                sig.springPitch = 0.25; sig.dampingPitch = 0.95;
                sig.noiseYaw.mean = 0.070; sig.noisePitch.mean = 0.022;
                sig.tremorYaw.mean = 0.065; sig.tremorPitch.mean = 0.018;
                sig.onTgtVelYaw.mean = 0.75; sig.onTgtVelPitch.mean = 0.22;
                sig.onTgtAccYaw.mean = 0.65; sig.onTgtAccPitch.mean = 0.18;
                sig.onTgtTremorYaw.mean = 0.045; sig.onTgtTremorPitch.mean = 0.012;
                sig.closePitchStep.mean = 0.06; sig.closePitchTremor.mean = 0.007;
                sig.closeYawStep.mean = 0.20; sig.closeYawTremor.mean = 0.016;
                sig.closePitchMoveRate.mean = 0.22;
                sig.velCapYaw = 10; sig.velCapPitch = 4;
                sig.accCapYaw = 6; sig.accCapPitch = 2.5;
                sig.pitchLazyRate.mean = 0.60; sig.yawLazyRate.mean = 0.25;
                break;
            case MICRO:
                sig.springYaw = 0.03; sig.dampingYaw = 1.05;
                sig.springPitch = 0.012; sig.dampingPitch = 1.25;
                sig.noiseYaw.mean = 0.018; sig.noisePitch.mean = 0.006;
                sig.tremorYaw.mean = 0.022; sig.tremorPitch.mean = 0.007;
                sig.onTgtVelYaw.mean = 0.40; sig.onTgtVelPitch.mean = 0.12;
                sig.onTgtAccYaw.mean = 0.35; sig.onTgtAccPitch.mean = 0.10;
                sig.onTgtTremorYaw.mean = 0.018; sig.onTgtTremorPitch.mean = 0.006;
                sig.closePitchStep.mean = 0.03; sig.closePitchTremor.mean = 0.004;
                sig.closeYawStep.mean = 0.10; sig.closeYawTremor.mean = 0.010;
                sig.closePitchMoveRate.mean = 0.12;
                sig.velCapYaw = 3; sig.velCapPitch = 1.2;
                sig.accCapYaw = 2; sig.accCapPitch = 0.8;
                sig.pitchLazyRate.mean = 0.88; sig.yawLazyRate.mean = 0.70;
                break;
            case DISENGAGE:
                sig.springYaw = 0.02; sig.dampingYaw = 1.00;
                sig.springPitch = 0.012; sig.dampingPitch = 1.15;
                sig.noiseYaw.mean = 0.020; sig.noisePitch.mean = 0.008;
                sig.tremorYaw.mean = 0.028; sig.tremorPitch.mean = 0.010;
                sig.onTgtVelYaw.mean = 0.50; sig.onTgtVelPitch.mean = 0.16;
                sig.onTgtAccYaw.mean = 0.40; sig.onTgtAccPitch.mean = 0.14;
                sig.onTgtTremorYaw.mean = 0.022; sig.onTgtTremorPitch.mean = 0.008;
                sig.closePitchStep.mean = 0.04; sig.closePitchTremor.mean = 0.005;
                sig.closeYawStep.mean = 0.12; sig.closeYawTremor.mean = 0.012;
                sig.closePitchMoveRate.mean = 0.15;
                sig.velCapYaw = 15; sig.velCapPitch = 6;
                sig.accCapYaw = 8; sig.accCapPitch = 3;
                sig.pitchLazyRate.mean = 0.88; sig.yawLazyRate.mean = 0.75;
                break;
            case CHASE:
                sig.springYaw = 0.45; sig.dampingYaw = 0.50;
                sig.springPitch = 0.20; sig.dampingPitch = 0.75;
                sig.noiseYaw.mean = 0.045; sig.noisePitch.mean = 0.015;
                sig.tremorYaw.mean = 0.032; sig.tremorPitch.mean = 0.010;
                sig.onTgtVelYaw.mean = 0.80; sig.onTgtVelPitch.mean = 0.24;
                sig.onTgtAccYaw.mean = 0.65; sig.onTgtAccPitch.mean = 0.18;
                sig.onTgtTremorYaw.mean = 0.028; sig.onTgtTremorPitch.mean = 0.009;
                sig.closePitchStep.mean = 0.06; sig.closePitchTremor.mean = 0.006;
                sig.closeYawStep.mean = 0.22; sig.closeYawTremor.mean = 0.015;
                sig.closePitchMoveRate.mean = 0.22;
                sig.velCapYaw = 35; sig.velCapPitch = 12;
                sig.accCapYaw = 14; sig.accCapPitch = 5;
                sig.pitchLazyRate.mean = 0.50; sig.yawLazyRate.mean = 0.15;
                break;
        }
        sig.turnCoupling.mean = 0.0;
        sig.absTurnCoupling.mean = 0.025;
        sig.pitchBiasByAngle.mean = 0.0;
        sig.targetMoveYawGain.mean = 1.5;
        sig.targetMovePitchGain.mean = 0.45;
        sig.selfMoveYawGain.mean = 0.6;
        sig.selfMovePitchGain.mean = 0.25;
    }

    public StateSignature priorOf(AimState s) {
        if (priorCache == null) {
            priorCache = new StateSignature[S];
            for (int i = 0; i < S; i++) {
                priorCache[i] = new StateSignature();
                initPriorFor(AimState.byId(i), priorCache[i]);
            }
        }
        return priorCache[s.ordinal()];
    }

    public StateSignature getEffective(AimState s) {
        StateSignature sig = sigs[s.ordinal()];
        if (sig.samples >= 50) return sig;
        return priorOf(s);
    }

    public boolean hasData() { return totalSamples > 500; }

    public double[] transitionProb(int from) {
        double[] row = transitions[from];
        double sum = 0;
        for (int i = 0; i < S; i++) sum += row[i];
        if (sum <= 1e-9) {
            double[] uniform = new double[S];
            for (int i = 0; i < S; i++) uniform[i] = 1.0 / S;
            return uniform;
        }
        double[] probs = new double[S];
        for (int i = 0; i < S; i++) probs[i] = row[i] / sum;
        return probs;
    }

    public void recordTransition(AimState from, AimState to) {
        transitions[from.ordinal()][to.ordinal()] += 1.0;
        transitionCounts[from.ordinal()] += 1.0;
        totalTicks++;
    }

    public void sampleEffectiveParams(AimState s, double[] out) {
        StateSignature sig = sigs[s.ordinal()];
        StateSignature prior = priorOf(s);
        double w = Math.min(1.0, sig.samples / 500.0);
        double dw = w * 0.85;
        double pw = 1.0 - dw;
        boolean useSig = sig.samples >= 50;

        double kY = (useSig ? sig.springYaw : prior.springYaw) * dw + prior.springYaw * pw;
        double cY = (useSig ? sig.dampingYaw : prior.dampingYaw) * dw + prior.dampingYaw * pw;
        double nY = (useSig && sig.noiseYaw.n > 0 ? sig.noiseYaw.safeMean() : prior.noiseYaw.mean) * dw + prior.noiseYaw.mean * pw;
        double vcY = (useSig ? sig.velCapYaw : prior.velCapYaw) * dw + prior.velCapYaw * pw;
        double acY = (useSig ? sig.accCapYaw : prior.accCapYaw) * dw + prior.accCapYaw * pw;

        double kP = (useSig ? sig.springPitch : prior.springPitch) * dw + prior.springPitch * pw;
        double cP = (useSig ? sig.dampingPitch : prior.dampingPitch) * dw + prior.dampingPitch * pw;
        double nP = (useSig && sig.noisePitch.n > 0 ? sig.noisePitch.safeMean() : prior.noisePitch.mean) * dw + prior.noisePitch.mean * pw;
        double vcP = (useSig ? sig.velCapPitch : prior.velCapPitch) * dw + prior.velCapPitch * pw;
        double acP = (useSig ? sig.accCapPitch : prior.accCapPitch) * dw + prior.accCapPitch * pw;

        double trY = (useSig && sig.tremorYaw.n > 0 ? sig.tremorYaw.safeMean() : prior.tremorYaw.mean) * dw + prior.tremorYaw.mean * pw;
        double trP = (useSig && sig.tremorPitch.n > 0 ? sig.tremorPitch.safeMean() : prior.tremorPitch.mean) * dw + prior.tremorPitch.mean * pw;

        double tCoup = (useSig && sig.turnCoupling.n > 0 ? sig.turnCoupling.safeMean() : prior.turnCoupling.mean) * dw + prior.turnCoupling.mean * pw;
        double absTCoup = (useSig && sig.absTurnCoupling.n > 0 ? sig.absTurnCoupling.safeMean() : prior.absTurnCoupling.mean) * dw + prior.absTurnCoupling.mean * pw;
        double pBias = (useSig && sig.pitchBiasByAngle.n > 0 ? sig.pitchBiasByAngle.safeMean() : prior.pitchBiasByAngle.mean) * dw + prior.pitchBiasByAngle.mean * pw;

        double pLazy = (useSig && sig.pitchLazyRate.n > 0 ? sig.pitchLazyRate.safeMean() : prior.pitchLazyRate.mean) * dw + prior.pitchLazyRate.mean * pw;
        double yLazy = (useSig && sig.yawLazyRate.n > 0 ? sig.yawLazyRate.safeMean() : prior.yawLazyRate.mean) * dw + prior.yawLazyRate.mean * pw;

        double onVelY = (useSig && sig.onTgtVelYaw.n > 0 ? sig.onTgtVelYaw.safeMean() : prior.onTgtVelYaw.mean) * dw + prior.onTgtVelYaw.mean * pw;
        double onVelP = (useSig && sig.onTgtVelPitch.n > 0 ? sig.onTgtVelPitch.safeMean() : prior.onTgtVelPitch.mean) * dw + prior.onTgtVelPitch.mean * pw;
        double onAccY = (useSig && sig.onTgtAccYaw.n > 0 ? sig.onTgtAccYaw.safeMean() : prior.onTgtAccYaw.mean) * dw + prior.onTgtAccYaw.mean * pw;
        double onAccP = (useSig && sig.onTgtAccPitch.n > 0 ? sig.onTgtAccPitch.safeMean() : prior.onTgtAccPitch.mean) * dw + prior.onTgtAccPitch.mean * pw;
        double onTrY = (useSig && sig.onTgtTremorYaw.n > 0 ? sig.onTgtTremorYaw.safeMean() : prior.onTgtTremorYaw.mean) * dw + prior.onTgtTremorYaw.mean * pw;
        double onTrP = (useSig && sig.onTgtTremorPitch.n > 0 ? sig.onTgtTremorPitch.safeMean() : prior.onTgtTremorPitch.mean) * dw + prior.onTgtTremorPitch.mean * pw;

        double tmYG = (useSig && sig.targetMoveYawGain.n > 0 ? sig.targetMoveYawGain.safeMean() : prior.targetMoveYawGain.mean) * dw + prior.targetMoveYawGain.mean * pw;
        double tmPG = (useSig && sig.targetMovePitchGain.n > 0 ? sig.targetMovePitchGain.safeMean() : prior.targetMovePitchGain.mean) * dw + prior.targetMovePitchGain.mean * pw;
        double smYG = (useSig && sig.selfMoveYawGain.n > 0 ? sig.selfMoveYawGain.safeMean() : prior.selfMoveYawGain.mean) * dw + prior.selfMoveYawGain.mean * pw;
        double smPG = (useSig && sig.selfMovePitchGain.n > 0 ? sig.selfMovePitchGain.safeMean() : prior.selfMovePitchGain.mean) * dw + prior.selfMovePitchGain.mean * pw;

        double clPStep = (useSig && sig.closePitchStep.n > 0 ? sig.closePitchStep.safeMean() : prior.closePitchStep.mean) * dw + prior.closePitchStep.mean * pw;
        double clPTrem = (useSig && sig.closePitchTremor.n > 0 ? sig.closePitchTremor.safeMean() : prior.closePitchTremor.mean) * dw + prior.closePitchTremor.mean * pw;
        double clYStep = (useSig && sig.closeYawStep.n > 0 ? sig.closeYawStep.safeMean() : prior.closeYawStep.mean) * dw + prior.closeYawStep.mean * pw;
        double clYTrem = (useSig && sig.closeYawTremor.n > 0 ? sig.closeYawTremor.safeMean() : prior.closeYawTremor.mean) * dw + prior.closeYawTremor.mean * pw;
        double clPMoveRate = (useSig && sig.closePitchMoveRate.n > 0 ? sig.closePitchMoveRate.safeMean() : prior.closePitchMoveRate.mean) * dw + prior.closePitchMoveRate.mean * pw;

        double stdY = useSig && sig.tremorYaw.n > 2 ? sig.tremorYaw.stddev() : trY * 0.25;
        double stdP = useSig && sig.tremorPitch.n > 2 ? sig.tremorPitch.stddev() : trP * 0.25;
        double stdCoup = useSig && sig.turnCoupling.n > 2 ? sig.turnCoupling.stddev() : 0.02;

        out[0] = kY * (1.0 + SmartRandom.gauss(0.10));
        out[1] = cY * (1.0 + SmartRandom.gauss(0.10));
        out[2] = nY * (1.0 + Math.abs(SmartRandom.gauss(0.15)));
        out[3] = vcY;
        out[4] = acY;

        out[5] = kP * (1.0 + SmartRandom.gauss(0.10));
        out[6] = cP * (1.0 + SmartRandom.gauss(0.10));
        out[7] = nP * (1.0 + Math.abs(SmartRandom.gauss(0.15)));
        out[8] = vcP;
        out[9] = acP;

        out[10] = Math.max(0.001, trY + SmartRandom.gauss(stdY * 0.35));
        out[11] = Math.max(0.0005, trP + SmartRandom.gauss(stdP * 0.35));
        out[12] = tCoup + SmartRandom.gauss(stdCoup * 0.35);
        out[13] = absTCoup;
        out[14] = pBias;
        out[15] = pLazy;
        out[16] = yLazy;
        out[17] = onVelY;
        out[18] = onVelP;
        out[19] = onAccY;
        out[20] = onAccP;
        out[21] = onTrY;
        out[22] = onTrP;
        out[23] = tmYG;
        out[24] = tmPG;
        out[25] = smYG;
        out[26] = smPG;
        out[27] = clPStep;
        out[28] = clPTrem;
        out[29] = clYStep;
        out[30] = clYTrem;
        out[31] = clPMoveRate;
    }

    public String shortStats() {
        StringBuilder sb = new StringBuilder();
        sb.append("samples=").append(totalSamples).append(" ticks=").append(totalTicks);
        sb.append(" src=");
        if (hasData()) sb.append("DATA+PRIOR(85/15)");
        else sb.append("PRIOR");
        return sb.toString();
    }
}