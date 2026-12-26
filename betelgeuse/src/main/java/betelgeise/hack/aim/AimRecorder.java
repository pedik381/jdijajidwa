package betelgeise.hack.aim;

import java.util.ArrayList;
import java.util.List;

public class AimRecorder {

    private final AimModel model;
    private final List<TickData> buffer = new ArrayList<>();
    private AimState currentState = AimState.IDLE;
    private long stateStartTick = 0;
    private long tick = 0;
    private long lastFlushTick = 0;
    private long firstAcquireTick = -1;
    private int acquireReactTicks = 0;

    private static class TickData {
        long tick;
        AimState state;
        boolean onTarget;
        double errYaw, errPitch;
        double velYaw, velPitch;
        double accYaw, accPitch;
        double curPitch;
        double dist;
        double targetSpeed, mySpeed;
        boolean overshootYaw, overshootPitch;
        double reaction;
    }

    public AimRecorder(AimModel model) {
        this.model = model;
    }

    public void reset() {
        buffer.clear();
        currentState = AimState.IDLE;
        stateStartTick = 0;
        tick = 0;
        lastFlushTick = 0;
        firstAcquireTick = -1;
        acquireReactTicks = 0;
    }

    public void tick(boolean hasTarget, boolean onTarget,
                     double errYaw, double errPitch,
                     double velYaw, double velPitch, double prevVelYaw, double prevVelPitch,
                     double curPitch, double dist,
                     boolean overshootYaw, boolean overshootPitch,
                     double targetSpeed, double mySpeed, long reactionTicks) {
        tick++;

        double errMag = Math.hypot(errYaw, errPitch);
        double velMag = Math.hypot(velYaw, velPitch);
        double accYaw = velYaw - prevVelYaw;
        double accPitch = velPitch - prevVelPitch;
        double accMag = Math.hypot(accYaw, accPitch);
        boolean overshoot = overshootYaw || overshootPitch;

        AimState newState = classify(hasTarget, onTarget, errMag, velMag, accMag, overshoot, targetSpeed, mySpeed);

        if (newState != currentState) {
            if (currentState != AimState.IDLE && currentState != AimState.DISENGAGE && !buffer.isEmpty()) {
                flushBuffer(currentState, tick - stateStartTick);
            }
            model.recordTransition(currentState, newState);
            currentState = newState;
            stateStartTick = tick;
            buffer.clear();

            if (newState == AimState.ACQUIRE) {
                firstAcquireTick = tick;
                acquireReactTicks = 0;
            } else if (firstAcquireTick >= 0 && currentState == AimState.TRACK) {
                acquireReactTicks = (int) (tick - firstAcquireTick);
                firstAcquireTick = -1;
            }
        }

        TickData td = new TickData();
        td.tick = tick;
        td.state = newState;
        td.onTarget = onTarget;
        td.errYaw = errYaw;
        td.errPitch = errPitch;
        td.velYaw = velYaw;
        td.velPitch = velPitch;
        td.accYaw = accYaw;
        td.accPitch = accPitch;
        td.curPitch = curPitch;
        td.dist = dist;
        td.targetSpeed = targetSpeed;
        td.mySpeed = mySpeed;
        td.overshootYaw = overshootYaw;
        td.overshootPitch = overshootPitch;
        td.reaction = reactionTicks + acquireReactTicks;
        buffer.add(td);

        if (buffer.size() > 2000) {
            flushBuffer(currentState, tick - stateStartTick);
            buffer.clear();
            stateStartTick = tick;
        }
        lastFlushTick = tick;
    }

    public void flush() {
        if (currentState != AimState.IDLE && currentState != AimState.DISENGAGE && !buffer.isEmpty()) {
            flushBuffer(currentState, tick - stateStartTick);
            buffer.clear();
        }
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
        if (currentState == AimState.FLICK && velMag > 5.0 && errMag < 8.0) return AimState.RECOVER;
        if (errMag > 8.0 && accMag > 2.0) return AimState.ACQUIRE;
        if (targetSpeed > 0.15) return AimState.CHASE;
        if (errMag < 3.0 && velMag < 2.0) return AimState.TRACK;
        return AimState.ACQUIRE;
    }

    private void flushBuffer(AimState state, long dwellTicks) {
        if (buffer.size() < 4) { buffer.clear(); return; }
        StateSignature sig = model.sigs[state.ordinal()];
        int n = buffer.size();

        double[] xa = new double[n];
        double[] va = new double[n];
        double[] aa = new double[n];
        double[] xp = new double[n];
        double[] vp = new double[n];
        double[] ap = new double[n];

        for (int i = 0; i < n; i++) {
            TickData td = buffer.get(i);
            xa[i] = td.errYaw;
            va[i] = td.velYaw;
            aa[i] = td.accYaw;
            xp[i] = td.errPitch;
            vp[i] = td.velPitch;
            ap[i] = td.accPitch;

            double absVY = Math.abs(td.velYaw);
            double absVP = Math.abs(td.velPitch);

            sig.velYaw.add(absVY);
            sig.velPitch.add(absVP);
            sig.velMag.add(Math.hypot(td.velYaw, td.velPitch));
            sig.accYaw.add(Math.abs(td.accYaw));
            sig.accPitch.add(Math.abs(td.accPitch));
            sig.accMag.add(Math.hypot(td.accYaw, td.accPitch));
            if (td.reaction > 0) sig.reaction.add(td.reaction);

            if (td.onTarget) {
                sig.onTgtVelYaw.add(absVY);
                sig.onTgtVelPitch.add(absVP);
                sig.onTgtAccYaw.add(Math.abs(td.accYaw));
                sig.onTgtAccPitch.add(Math.abs(td.accPitch));
                if (Math.abs(td.errYaw) < 1.5 && Math.abs(td.errPitch) < 1.5) {
                    sig.onTgtTremorYaw.add(absVY);
                    sig.onTgtTremorPitch.add(absVP);
                }
            }

            if (td.dist > 0.0 && td.dist < 2.6) {
                sig.closePitchStep.add(absVP);
                sig.closeYawStep.add(absVY);
                sig.closePitchMoveRate.add(absVP > 0.025 ? 1.0 : 0.0);
                if (td.onTarget) {
                    sig.closePitchTremor.add(absVP);
                    sig.closeYawTremor.add(absVY);
                }
            }

            if (td.targetSpeed > 0.04) {
                sig.targetMoveYawGain.add(Math.min(6.0, absVY / td.targetSpeed));
                sig.targetMovePitchGain.add(Math.min(2.5, absVP / td.targetSpeed));
            }
            if (td.mySpeed > 0.04) {
                sig.selfMoveYawGain.add(Math.min(4.0, absVY / td.mySpeed));
                sig.selfMovePitchGain.add(Math.min(1.8, absVP / td.mySpeed));
            }

            if (Math.abs(td.errPitch) < 2.5) {
                sig.pitchLazyRate.add(absVP < 0.06 ? 1.0 : 0.0);
            }
            if (Math.abs(td.errYaw) < 2.5) {
                sig.yawLazyRate.add(absVY < 0.12 ? 1.0 : 0.0);
            }

            if (absVY > 1.5 && Math.abs(td.errPitch) < 2.5) {
                double ratio = td.velPitch / absVY;
                sig.turnCoupling.add(Math.max(-0.35, Math.min(0.35, ratio)));
                sig.absTurnCoupling.add(Math.min(0.35, Math.abs(ratio)));
                if (Math.abs(td.curPitch) > 5.0) {
                    double angleSign = Math.signum(td.curPitch);
                    sig.pitchBiasByAngle.add(Math.max(-0.35, Math.min(0.35, ratio * angleSign)));
                }
            }

            if (td.onTarget && Math.abs(td.errYaw) < 1.5 && Math.abs(td.errPitch) < 1.5) {
                sig.tremorYaw.add(absVY);
                sig.tremorPitch.add(absVP);
            }
        }

        double[] fitY = SpringDamper.fit(xa, va, aa, n);
        double[] fitP = SpringDamper.fit(xp, vp, ap, n);
        double kY = fitY[0];
        double cY = Math.max(fitY[1], 0.15);
        double kP = Math.min(fitP[0], 0.45);
        double cP = Math.max(fitP[1], 0.35);

        if (sig.springFits < 3) {
            sig.springYaw = kY;
            sig.dampingYaw = cY;
            sig.springPitch = kP;
            sig.dampingPitch = cP;
        } else {
            double alpha = 0.25;
            sig.springYaw = sig.springYaw * (1 - alpha) + kY * alpha;
            sig.dampingYaw = sig.dampingYaw * (1 - alpha) + cY * alpha;
            sig.springPitch = sig.springPitch * (1 - alpha) + kP * alpha;
            sig.dampingPitch = sig.dampingPitch * (1 - alpha) + cP * alpha;
        }
        sig.springFits++;

        double noiseSumY = 0;
        double noiseSumP = 0;
        for (int i = 0; i < n; i++) {
            double predY = SpringDamper.accel(xa[i], va[i], kY, cY);
            double predP = SpringDamper.accel(xp[i], vp[i], kP, cP);
            noiseSumY += Math.abs(aa[i] - predY);
            noiseSumP += Math.abs(ap[i] - predP);
        }
        sig.noiseYaw.add(noiseSumY / n);
        sig.noisePitch.add(noiseSumP / n);

        sig.dwell.add(dwellTicks);

        double meanY = 0, meanP = 0;
        for (int i = 0; i < n; i++) { meanY += va[i]; meanP += vp[i]; }
        meanY /= n; meanP /= n;
        double num = 0, dx2 = 0, dy2 = 0;
        for (int i = 0; i < n; i++) {
            double dx = va[i] - meanY;
            double dy = vp[i] - meanP;
            num += dx * dy;
            dx2 += dx * dx;
            dy2 += dy * dy;
        }
        if (dx2 > 1e-9 && dy2 > 1e-9) {
            sig.yawPitchCorr.add(num / Math.sqrt(dx2 * dy2));
        }

        if (sig.velYaw.max > sig.velCapYaw) sig.velCapYaw = sig.velYaw.max;
        if (sig.velPitch.max > sig.velCapPitch) sig.velCapPitch = sig.velPitch.max;
        if (sig.accYaw.max > sig.accCapYaw) sig.accCapYaw = sig.accYaw.max;
        if (sig.accPitch.max > sig.accCapPitch) sig.accCapPitch = sig.accPitch.max;

        sig.samples += n;
        model.totalSamples += n;

        for (int i = 0; i < n; i++) {
            TickData td = buffer.get(i);
            if (td.overshootYaw && Math.abs(va[i]) > 0.1) {
                sig.overshootYaw.add(Math.abs(xa[i]));
            }
            if (td.overshootPitch && Math.abs(vp[i]) > 0.1) {
                sig.overshootPitch.add(Math.abs(xp[i]));
            }
        }
    }

    public AimState getCurrentState() { return currentState; }
    public long getTicks() { return tick; }
    public int getBufferSize() { return buffer.size(); }
    public long getLastFlushTick() { return lastFlushTick; }
}