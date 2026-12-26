package net.minecraft.util;

import net.minecraft.client.DeltaTracker;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class Timer implements DeltaTracker {
    float ticksPerSecond;
    private double lastHRTime;
    public int elapsedTicks;
    public float renderPartialTicks;
    public float timerSpeed = 1.0F;
    public float elapsedPartialTicks;
    private long lastSyncSysClock;
    private long lastSyncHRClock;
    private long counter;
    private double timeSyncAdjustment = 1.0D;
    private boolean paused;
    private boolean frozen;
    private float realtimeDeltaTicks;

    public Timer(float tps) {
        this.ticksPerSecond = tps;
        this.lastSyncSysClock = System.currentTimeMillis();
        this.lastSyncHRClock = System.nanoTime() / 1000000L;
    }

    public void updateTimer() {
        long i = System.currentTimeMillis();
        long j = i - this.lastSyncSysClock;
        long k = System.nanoTime() / 1000000L;
        double d0 = (double) k / 1000.0D;

        if (j <= 1000L && j >= 0L) {
            this.counter += j;

            if (this.counter > 1000L) {
                long l = k - this.lastSyncHRClock;
                double d1 = (double) this.counter / (double) l;
                this.timeSyncAdjustment += (d1 - this.timeSyncAdjustment) * 0.20000000298023224D;
                this.lastSyncHRClock = k;
                this.counter = 0L;
            }

            if (this.counter < 0L) {
                this.lastSyncHRClock = k;
            }
        } else {
            this.lastHRTime = d0;
        }

        this.lastSyncSysClock = i;
        double d2 = (d0 - this.lastHRTime) * this.timeSyncAdjustment;
        this.lastHRTime = d0;
        d2 = Mth.clamp(d2, 0.0D, 1.0D);
        this.elapsedPartialTicks = (float) ((double) this.elapsedPartialTicks + d2 * (double) this.timerSpeed * (double) this.ticksPerSecond);
        this.elapsedTicks = (int) this.elapsedPartialTicks;
        this.elapsedPartialTicks -= (float) this.elapsedTicks;

        if (this.elapsedTicks > 20) {
            this.elapsedTicks = 20;
        }

        this.renderPartialTicks = this.elapsedPartialTicks;
        this.realtimeDeltaTicks = (float) d2 * this.timerSpeed;
    }

    public int advanceTime(long timeMs, boolean advanceGameTime) {
        this.updateTimer();
        return advanceGameTime ? this.elapsedTicks : 0;
    }

    public void updatePauseState(boolean pause) {
        this.paused = pause;
    }

    public void updateFrozenState(boolean frozen) {
        this.frozen = frozen;
    }

    @Override
    public float getGameTimeDeltaTicks() {
        return (float) this.elapsedTicks;
    }

    @Override
    public float getGameTimeDeltaPartialTick(boolean ignoreFrozen) {
        if (!ignoreFrozen && this.frozen) {
            return 1.0F;
        }
        return this.renderPartialTicks;
    }

    @Override
    public float getRealtimeDeltaTicks() {
        return this.realtimeDeltaTicks > 7.0F ? 0.5F : this.realtimeDeltaTicks;
    }

    @Override
    public void setSpeed(float speed) {
        this.timerSpeed = speed;
    }
}