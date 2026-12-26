package betelgeise.hack.aim;

import betelgeise.hack.utils.SmartRandom;

public class AimReplayer {

    private final AimModel model;
    private AimState currentState = AimState.IDLE;
    private AimState prevState = AimState.IDLE;
    private int stateTick = 0;
    private long totalTick = 0;
    private int recoverTicks = 0;
    private int postHitTicks = 0;
    private int onTargetTicks = 0;

    private double velYaw = 0, velPitch = 0;
    private double prevVelYaw = 0, prevVelPitch = 0;
    private double tremYaw = 0, tremPitch = 0;
    private double randomDriftPitch = 0;
    private boolean pitchLazyActive = false;
    private boolean yawLazyActive = false;
    private int lazyTimer = 0;

    private final double[] p = new double[32];

    public AimReplayer(AimModel model) {
        this.model = model;
    }

    public void reset() {
        currentState = AimState.IDLE;
        prevState = AimState.IDLE;
        stateTick = 0;
        totalTick = 0;
        recoverTicks = 0;
        postHitTicks = 0;
        onTargetTicks = 0;
        velYaw = 0; velPitch = 0;
        prevVelYaw = 0; prevVelPitch = 0;
        tremYaw = 0; tremPitch = 0;
        randomDriftPitch = 0;
        pitchLazyActive = false;
        yawLazyActive = false;
        lazyTimer = 0;
    }

    public void decay() {
        velYaw *= 0.5;
        velPitch *= 0.5;
        tremYaw *= 0.5;
        tremPitch *= 0.5;
        randomDriftPitch *= 0.6;
        onTargetTicks = 0;
    }

    public void killVelocity() {
        velYaw = 0;
        velPitch = 0;
    }

    public void postHitTremor() {
        StateSignature sig = model.getEffective(currentState);
        double baseY = sig.onTgtTremorYaw.n > 0 ? sig.onTgtTremorYaw.safeMean()
                : (sig.tremorYaw.n > 0 ? sig.tremorYaw.safeMean() : 0.03);
        double baseP = sig.onTgtTremorPitch.n > 0 ? sig.onTgtTremorPitch.safeMean()
                : (sig.tremorPitch.n > 0 ? sig.tremorPitch.safeMean() : 0.01);
        tremYaw += SmartRandom.gauss(baseY * 1.2);
        tremPitch += SmartRandom.gauss(baseP * 0.9);
        randomDriftPitch += SmartRandom.gauss(baseP * 0.6);
        postHitTicks = 2 + SmartRandom.uniformInt(0, 2);
    }

    public double[] step(boolean hasTarget, boolean onTarget,
                          double errYaw, double errPitch,
                          double curPitch, double dist,
                          double targetSpeed, double mySpeed, boolean overshoot,
                          float pitchScale, float noiseMult, float tremorBase,
                          double hitboxProximity) {

        double errMag = Math.hypot(errYaw, errPitch);
        double velMag = Math.hypot(velYaw, velPitch);
        double accMag = Math.hypot(velYaw - prevVelYaw, velPitch - prevVelPitch);

        if (onTarget) onTargetTicks++;
        else onTargetTicks = 0;

        AimState proposed = classify(hasTarget, onTarget, errMag, velMag, accMag, overshoot, targetSpeed, mySpeed);

        int minStateTicks = onTarget ? 3 : 2;
        if (proposed != currentState && stateTick > minStateTicks) {
            double[] probs = model.transitionProb(currentState.ordinal());
            double total = 0;
            double[] weighted = new double[AimState.COUNT];
            for (int i = 0; i < AimState.COUNT; i++) {
                weighted[i] = probs[i];
                if (AimState.byId(i) == proposed) weighted[i] += 0.30;
                total += weighted[i];
            }
            double r = SmartRandom.uniform() * total;
            int pick = 0;
            for (int i = 0; i < AimState.COUNT; i++) {
                r -= weighted[i];
                if (r <= 0) { pick = i; break; }
            }
            AimState picked = AimState.byId(pick);

            if (onTarget) {
                if (picked == AimState.FLICK || picked == AimState.ACQUIRE
                        || picked == AimState.CHASE || picked == AimState.OVERSHOOT
                        || picked == AimState.IDLE || picked == AimState.DISENGAGE) {
                    picked = velMag > 3.0 ? AimState.RECOVER
                            : (targetSpeed > 0.10 || errMag > 1.5 ? AimState.TREMOR : AimState.MICRO);
                }
            }
            proposed = picked;
        }

        if (proposed != currentState) {
            prevState = currentState;
            currentState = proposed;
            stateTick = 0;
            if (currentState == AimState.FLICK) {
                tremYaw *= 0.3;
                tremPitch *= 0.3;
            }
            if (currentState == AimState.RECOVER) {
                recoverTicks = 4 + SmartRandom.uniformInt(0, 4);
            }
        }
        stateTick++;
        totalTick++;
        if (recoverTicks > 0) recoverTicks--;
        if (postHitTicks > 0) postHitTicks--;

        double prox = clamp(hitboxProximity, 0.0, 1.0);
        double dampCurve = Math.pow(1.0 - prox, 1.8);
        double deadzoneCurve = prox > 0.85 ? 0.0 : clamp((0.85 - prox) / 0.85, 0.0, 1.0);
        double tightScale = dampCurve * deadzoneCurve;

        double closeFactor = dist > 0.0 ? clamp((dist - 1.15) / 1.65, 0.08, 1.0) : 1.0;
        double closePitchCurve = Math.pow(closeFactor, 1.65);

        model.sampleEffectiveParams(currentState, p);
        double kY = p[0];
        double cY = p[1];
        double noiseAmpY = p[2] * noiseMult;
        double velCapY = p[3];
        double accCapY = p[4];

        double kP = p[5] * closePitchCurve;
        double cP = p[6];
        double noiseAmpP = p[7] * noiseMult * closePitchCurve;
        double velCapP = p[8] * closePitchCurve;
        double accCapP = p[9] * closePitchCurve;

        double recTremY = p[10];
        double recTremP = p[11] * closePitchCurve;
        double turnCoup = p[12];
        double absTurnCoup = p[13];
        double pitchAngleBias = p[14];
        double pitchLazyProb = p[15];
        double yawLazyProb = p[16];

        double onVelY = p[17];
        double onVelP = p[18] * closePitchCurve;
        double onAccY = p[19];
        double onAccP = p[20] * closePitchCurve;
        double onTrY = p[21];
        double onTrP = p[22] * closePitchCurve;

        double tmYG = p[23];
        double tmPG = p[24];
        double smYG = p[25];
        double smPG = p[26];

        double clPStep = p[27];
        double clPTrem = p[28];
        double clYStep = p[29];
        double clYTrem = p[30];
        double clPMoveRate = p[31];

        double moveActivity = Math.min(1.0, targetSpeed * 4.5 + mySpeed * 2.5);
        double tMoveScaleY = 0.25 + 0.75 * Math.min(1.5, targetSpeed * tmYG);
        double tMoveScaleP = 0.15 + 0.85 * Math.min(1.4, targetSpeed * tmPG);
        double sMoveScaleY = 0.40 + 0.60 * Math.min(1.4, mySpeed * smYG);
        double sMoveScaleP = 0.20 + 0.80 * Math.min(1.3, mySpeed * smPG);

        if (lazyTimer-- <= 0) {
            lazyTimer = 4 + SmartRandom.uniformInt(0, 6);
            double lazyBoost = (1.0 - moveActivity * 0.55);
            pitchLazyActive = Math.abs(errPitch) < 3.0
                    && SmartRandom.uniform() < Math.min(0.96, pitchLazyProb * lazyBoost);
            yawLazyActive = onTarget && Math.abs(errYaw) < 2.5
                    && SmartRandom.uniform() < Math.min(0.92, yawLazyProb * lazyBoost * 0.85);
        }
        if (Math.abs(errPitch) > 3.5) pitchLazyActive = false;
        if (!onTarget || Math.abs(errYaw) > 3.0) yawLazyActive = false;

        double effKY = kY;
        double effKP = kP;
        double effNoiseY = noiseAmpY;
        double effNoiseP = noiseAmpP;

        if (onTarget) {
            double activityScale = 0.35 + 0.65 * moveActivity;
            double fatigue = Math.min(0.45, onTargetTicks / 280.0);

            effKY *= activityScale * (1.0 - fatigue);
            effKP *= (0.20 + 0.80 * moveActivity) * (1.0 - fatigue);
            effNoiseY *= (0.45 + 0.55 * moveActivity) * tMoveScaleY * sMoveScaleY;
            effNoiseP *= (0.25 + 0.75 * moveActivity) * tMoveScaleP * sMoveScaleP;

            velCapY = Math.min(velCapY, Math.max(0.5, onVelY * (0.45 + 0.55 * moveActivity)));
            velCapP = Math.min(velCapP, Math.max(0.08, onVelP * (0.25 + 0.75 * moveActivity)));
            accCapY = Math.min(accCapY, Math.max(0.4, onAccY * (0.45 + 0.55 * moveActivity)));
            accCapP = Math.min(accCapP, Math.max(0.06, onAccP * (0.25 + 0.75 * moveActivity)));

            if (currentState == AimState.MICRO) {
                velCapY = Math.min(velCapY, Math.max(0.4, onVelY * 0.75));
                velCapP = Math.min(velCapP, Math.max(0.06, onVelP * 0.65));
            } else if (currentState == AimState.TREMOR) {
                velCapY = Math.min(velCapY, onVelY * (0.8 + targetSpeed * 6.0));
                velCapP = Math.min(velCapP, onVelP * (0.6 + targetSpeed * 4.0));
            }
        } else {
            effNoiseY *= tMoveScaleY * sMoveScaleY;
            effNoiseP *= tMoveScaleP * sMoveScaleP;
        }

        if (yawLazyActive) {
            effKY *= 0.06;
            effNoiseY *= 0.35;
        }
        if (pitchLazyActive) {
            effKP *= 0.02;
            effNoiseP *= 0.20;
        }

        if (onTarget) {
            effKY *= tightScale;
            effKP *= tightScale;
            effNoiseY *= tightScale;
            effNoiseP *= tightScale;
            velCapY *= tightScale;
            velCapP *= tightScale;
            accCapY *= Math.max(0.0, dampCurve);
            accCapP *= Math.max(0.0, dampCurve);
        }

        double ax = effKY * errYaw - cY * velYaw;
        double ap = effKP * errPitch - cP * velPitch;

        ax += SmartRandom.gauss(effNoiseY);
        ap += SmartRandom.gauss(effNoiseP);

        double absVelY = Math.abs(velYaw);
        if (absVelY > 1.2) {
            double angleFactor = clamp(curPitch / 45.0, -1.5, 1.5);
            double handDrift = (turnCoup + pitchAngleBias * angleFactor + SmartRandom.gauss(absTurnCoup * 0.35)) * absVelY;
            double stateCouplingScale = (onTarget ? 0.15 * tightScale : 0.55) * closePitchCurve;
            ap += handDrift * stateCouplingScale;
        }

        if (!onTarget && Math.abs(velPitch) > 0.5) {
            ax += velPitch * SmartRandom.gauss(0.020);
        }

        ax = clamp(ax, -accCapY, accCapY);
        ap = clamp(ap, -accCapP, accCapP);

        prevVelYaw = velYaw;
        prevVelPitch = velPitch;
        velYaw += ax;
        velPitch += ap;

        if (Math.abs(velYaw) > velCapY) velYaw = Math.signum(velYaw) * velCapY;
        if (Math.abs(velPitch) > velCapP) velPitch = Math.signum(velPitch) * velCapP;

        if (yawLazyActive) velYaw *= 0.45;
        if (pitchLazyActive) velPitch *= 0.30;

        if (onTarget) {
            double dampFactorY = moveActivity < 0.15 ? 0.30 : 0.45;
            double dampFactorP = moveActivity < 0.15 ? 0.22 : 0.35;
            if (Math.abs(errYaw) < 1.2 && Math.abs(velYaw) < 1.5) velYaw *= dampFactorY;
            if (Math.abs(errPitch) < 1.2 && Math.abs(velPitch) < 1.2) velPitch *= dampFactorP;
            if (prox > 0.85) {
                velYaw = 0.0;
                velPitch = 0.0;
            } else {
                velYaw *= tightScale;
                velPitch *= tightScale * closePitchCurve;
            }
        }

        double tremMult = noiseMult * (tremorBase / 0.06);
        switch (currentState) {
            case TREMOR:    tremMult *= 1.3; break;
            case IDLE:      tremMult *= 1.1; break;
            case MICRO:     tremMult *= 0.8; break;
            case FLICK:     tremMult *= 0.45; break;
            case RECOVER:   tremMult *= 0.65; break;
            case DISENGAGE: tremMult *= 1.1; break;
            default: break;
        }

        double baseTremY = onTarget ? onTrY : recTremY;
        double baseTremP = onTarget ? onTrP : recTremP;

        if (onTarget) {
            double actTrem = 0.30 + 0.70 * moveActivity;
            tremMult *= actTrem * tightScale;
        }

        if (postHitTicks > 0) tremMult *= 1.5;

        double targetTremY = baseTremY * tremMult;
        double targetTremP = baseTremP * tremMult * closePitchCurve;

        tremYaw = tremYaw * 0.78 + SmartRandom.gauss(targetTremY * 0.42);
        tremPitch = tremPitch * 0.75 + SmartRandom.gauss(targetTremP * 0.35);

        boolean allowCloseDrift = dist > 0.0 && dist < 2.6
                && SmartRandom.uniform() < clPMoveRate * (0.25 + 0.75 * moveActivity) * tightScale;
        if (allowCloseDrift) {
            double driftAmp = Math.max(clPTrem, clPStep * 0.15) * (0.3 + 0.7 * moveActivity) * tightScale;
            randomDriftPitch = randomDriftPitch * 0.72 + SmartRandom.gauss(driftAmp);
        } else {
            randomDriftPitch *= 0.65;
        }

        if (onTarget && prox > 0.85) {
            tremYaw = 0.0;
            tremPitch = 0.0;
            randomDriftPitch = 0.0;
        }

        double outY = velYaw + tremYaw;
        double outP = (velPitch + randomDriftPitch) * pitchScale + tremPitch;

        return new double[]{outY, outP};
    }

    private AimState classify(boolean hasTarget, boolean onTarget, double errMag, double velMag,
                               double accMag, boolean overshoot, double targetSpeed, double mySpeed) {
        if (!hasTarget) return currentState == AimState.IDLE ? AimState.IDLE : AimState.DISENGAGE;

        if (onTarget) {
            if (velMag > 3.0 && errMag < 3.0) return AimState.RECOVER;
            if (currentState == AimState.MICRO) {
                if (targetSpeed > 0.10 || errMag > 2.0) return AimState.TREMOR;
                return AimState.MICRO;
            }
            if (currentState == AimState.TREMOR) {
                if (targetSpeed < 0.06 && errMag < 0.8) return AimState.MICRO;
                return AimState.TREMOR;
            }
            if (targetSpeed > 0.10 || errMag > 1.5) return AimState.TREMOR;
            return AimState.MICRO;
        }

        if (overshoot) return AimState.OVERSHOOT;
        if (errMag > 15.0) return AimState.FLICK;
        if (prevState == AimState.FLICK && velMag > 5.0 && errMag < 8.0) return AimState.RECOVER;
        if (errMag > 8.0 && accMag > 2.0) return AimState.ACQUIRE;
        if (targetSpeed > 0.15) return AimState.CHASE;
        if (errMag < 3.0 && velMag < 2.0) return AimState.TRACK;
        return AimState.ACQUIRE;
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    public AimState getCurrentState() { return currentState; }
    public AimState getPrevState() { return prevState; }
    public int getStateTick() { return stateTick; }
    public long getTotalTick() { return totalTick; }
    public double getVelYaw() { return velYaw; }
    public double getVelPitch() { return velPitch; }
    public double getVelMag() { return Math.hypot(velYaw, velPitch); }
    public int getPostHitTicks() { return postHitTicks; }
}