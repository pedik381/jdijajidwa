package betelgeise.hack.aim;

public class StateSignature {
    public int samples = 0;

    public final WelfordStat velYaw = new WelfordStat();
    public final WelfordStat velPitch = new WelfordStat();
    public final WelfordStat velMag = new WelfordStat();
    public final WelfordStat accMag = new WelfordStat();
    public final WelfordStat accYaw = new WelfordStat();
    public final WelfordStat accPitch = new WelfordStat();

    public final WelfordStat onTgtVelYaw = new WelfordStat();
    public final WelfordStat onTgtVelPitch = new WelfordStat();
    public final WelfordStat onTgtAccYaw = new WelfordStat();
    public final WelfordStat onTgtAccPitch = new WelfordStat();
    public final WelfordStat onTgtTremorYaw = new WelfordStat();
    public final WelfordStat onTgtTremorPitch = new WelfordStat();

    public final WelfordStat closePitchStep = new WelfordStat();
    public final WelfordStat closePitchTremor = new WelfordStat();
    public final WelfordStat closeYawStep = new WelfordStat();
    public final WelfordStat closeYawTremor = new WelfordStat();
    public final WelfordStat closePitchMoveRate = new WelfordStat();

    public double springYaw = 0.35;
    public double dampingYaw = 0.50;
    public double springPitch = 0.30;
    public double dampingPitch = 0.55;
    public int springFits = 0;

    public final WelfordStat noiseYaw = new WelfordStat();
    public final WelfordStat noisePitch = new WelfordStat();
    public final WelfordStat tremorYaw = new WelfordStat();
    public final WelfordStat tremorPitch = new WelfordStat();
    public final WelfordStat dwell = new WelfordStat();
    public final WelfordStat reaction = new WelfordStat();
    public final WelfordStat overshootYaw = new WelfordStat();
    public final WelfordStat overshootPitch = new WelfordStat();
    public final WelfordStat overshootDecay = new WelfordStat();
    public final WelfordStat yawPitchCorr = new WelfordStat();
    public final WelfordStat turnCoupling = new WelfordStat();
    public final WelfordStat absTurnCoupling = new WelfordStat();
    public final WelfordStat pitchBiasByAngle = new WelfordStat();
    public final WelfordStat pitchLazyRate = new WelfordStat();
    public final WelfordStat yawLazyRate = new WelfordStat();
    public final WelfordStat targetMoveYawGain = new WelfordStat();
    public final WelfordStat targetMovePitchGain = new WelfordStat();
    public final WelfordStat selfMoveYawGain = new WelfordStat();
    public final WelfordStat selfMovePitchGain = new WelfordStat();

    public double velCapYaw = 20;
    public double velCapPitch = 8;
    public double accCapYaw = 8;
    public double accCapPitch = 3;

    public final WelfordStat pxVelYaw = new WelfordStat();
    public final WelfordStat pxVelPitch = new WelfordStat();
    public final WelfordStat pxVelMag = new WelfordStat();
    public final WelfordStat pxAccYaw = new WelfordStat();
    public final WelfordStat pxAccPitch = new WelfordStat();
    public final WelfordStat pxAccMag = new WelfordStat();
    public final WelfordStat pxSampleDx = new WelfordStat();
    public final WelfordStat pxSampleDy = new WelfordStat();
    public final WelfordStat pxMicroDx = new WelfordStat();
    public final WelfordStat pxMicroDy = new WelfordStat();

    public final WelfordStat saccadesPerMove = new WelfordStat();
    public final WelfordStat saccadeDuration = new WelfordStat();
    public final WelfordStat saccadeAmplitude = new WelfordStat();
    public final WelfordStat saccadePeakVel = new WelfordStat();
    public final WelfordStat saccadeOvershoot = new WelfordStat();
    public final WelfordStat saccadeUndershoot = new WelfordStat();
    public final WelfordStat saccadePeakAt = new WelfordStat();

    public final WelfordStat fittsIndex = new WelfordStat();
    public final WelfordStat movementTimeTicks = new WelfordStat();
    public final WelfordStat fittsA = new WelfordStat();
    public final WelfordStat fittsB = new WelfordStat();

    public final WelfordStat reactionMeanMs = new WelfordStat();
    public final WelfordStat reactionStdMs = new WelfordStat();
    public final WelfordStat reactionCV = new WelfordStat();

    public final WelfordStat tremorFreqHz = new WelfordStat();
    public final WelfordStat tremorAmpDegY = new WelfordStat();
    public final WelfordStat tremorAmpDegP = new WelfordStat();
    public final WelfordStat tremorAmpPxY = new WelfordStat();
    public final WelfordStat tremorAmpPxP = new WelfordStat();

    public final WelfordStat fatigueRatePerMin = new WelfordStat();
    public final WelfordStat fatigueRecoveryMin = new WelfordStat();
    public final WelfordStat fatigueAtHit = new WelfordStat();
    public final WelfordStat fatigueVelocityGain = new WelfordStat();

    public final WelfordStat comfortPitchDeg = new WelfordStat();
    public final WelfordStat comfortSpreadDeg = new WelfordStat();
    public final WelfordStat gripBiasYaw = new WelfordStat();
    public final WelfordStat gripBiasPitch = new WelfordStat();
    public final WelfordStat gripDriftPx = new WelfordStat();

    public final WelfordStat clickHoldTicks = new WelfordStat();
    public final WelfordStat interClickTicks = new WelfordStat();
    public final WelfordStat clickStreakLen = new WelfordStat();
    public final WelfordStat clickPauseTicks = new WelfordStat();
    public final WelfordStat postHitHesitate = new WelfordStat();

    public final WelfordStat handMmPerSec = new WelfordStat();
    public final WelfordStat handJerk = new WelfordStat();
    public final WelfordStat peakForceVel = new WelfordStat();
}