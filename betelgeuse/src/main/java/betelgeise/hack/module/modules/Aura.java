package betelgeise.hack.module.modules;

import com.google.common.eventbus.Subscribe;
import betelgeise.hack.event.EventFreeLook;
import betelgeise.hack.event.EventTick;
import betelgeise.hack.event.EventUpdate;
import betelgeise.hack.module.Category;
import betelgeise.hack.module.Module;
import betelgeise.hack.settings.impl.BooleanSetting;
import betelgeise.hack.settings.impl.ModeSetting;
import betelgeise.hack.settings.impl.NumberSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.zip.CRC32;

public class Aura extends Module {
    private final ModeSetting  workMode       = new ModeSetting("Mode", "Play",
            "Play", "Record", "Train");
    private final ModeSetting  profileSlot    = new ModeSetting("Profile", "default",
            "default", "hypixel", "mineplex", "local", "custom");
    private final NumberSetting simBotCount    = new NumberSetting("Sim Bots",       3.0,  6.0,  1.0,  1.0);
    private final ModeSetting  simBotMode      = new ModeSetting("Sim Bot Mode", "Mixed",
            "Mixed", "Strafer", "Runner", "Jumper", "Aggressive");
    private final BooleanSetting recordAim     = new BooleanSetting("Record Aim",     true);
    private final BooleanSetting recordAttack  = new BooleanSetting("Record Attack",  true);
    private final BooleanSetting recordRecovery= new BooleanSetting("Record Recovery",true);
    private final BooleanSetting recordWorld   = new BooleanSetting("Record World",   true);
    private final NumberSetting autoStopTicks  = new NumberSetting("Auto Stop",       0.0, 72000.0, 0.0, 600.0);
    private final BooleanSetting saveOnStop    = new BooleanSetting("Save On Stop",   true);
    private final NumberSetting  aimInfluence  = new NumberSetting("Aim Influence",  0.85, 1.0, 0.0, 0.05);
    private final NumberSetting  topK          = new NumberSetting("Top-K",          6.0, 24.0, 2.0, 1.0);
    private final NumberSetting  searchBudget  = new NumberSetting("Search Budget", 800.0, 4000.0, 200.0, 50.0);
    private final NumberSetting  nnHoldTicks   = new NumberSetting("NN Hold Ticks",  4.0, 12.0, 1.0, 1.0);
    private final NumberSetting  noiseMult     = new NumberSetting("Noise Mult",     0.35, 2.0, 0.0, 0.05);
    private final NumberSetting  manualOverride= new NumberSetting("Manual Override",14.0, 60.0, 1.0, 1.0);
    private final NumberSetting  correctionGain= new NumberSetting("Correction",     0.06, 0.5, 0.0, 0.01);
    private final NumberSetting  maxGoodDist   = new NumberSetting("Max Good Dist",  2.5, 10.0, 0.5, 0.1);
    private final BooleanSetting gcdFix        = new BooleanSetting("GCD Fix",       true);
    private final BooleanSetting pixelPlayback = new BooleanSetting("Pixel Playback",true);
    private final BooleanSetting antiPattern   = new BooleanSetting("Anti-Pattern",  true);
    private final NumberSetting  targetCPS       = new NumberSetting("Target CPS",     12.0, 20.0, 1.0, 0.5);
    private final NumberSetting  humanShape      = new NumberSetting("Human Shape",    0.85, 1.5, 0.5, 0.05);
    private final NumberSetting  peakBoost       = new NumberSetting("Peak Boost",     1.20, 2.0, 1.0, 0.05);
    private final NumberSetting  peakThreshold   = new NumberSetting("Peak Threshold", 0.85, 0.95, 0.5, 0.05);
    private final NumberSetting  minIntervalMs   = new NumberSetting("Min Interval",   50.0, 200.0, 50.0, 5.0);
    private final NumberSetting  maxIntervalMs   = new NumberSetting("Max Interval",  550.0, 800.0, 200.0, 10.0);
    private final NumberSetting  jitterScale     = new NumberSetting("Jitter Scale",   0.15, 0.5, 0.0, 0.05);
    private final BooleanSetting useRecovery     = new BooleanSetting("Use Recovery",  true);
    private final BooleanSetting useMarkov       = new BooleanSetting("Use Markov",    true);
    private final BooleanSetting useFactors      = new BooleanSetting("Use Factors",   true);
    private final NumberSetting  attackErrYaw    = new NumberSetting("Attack Err Yaw",  12.0, 30.0, 1.0, 1.0);
    private final NumberSetting  attackErrPitch  = new NumberSetting("Attack Err Pitch",10.0, 30.0, 1.0, 1.0);
    private final NumberSetting  attackReach     = new NumberSetting("Attack Reach",    3.0, 3.2, 2.5, 0.05);
    private final BooleanSetting attackSkipHurt  = new BooleanSetting("Skip If Hurt",   true);
    private final BooleanSetting useRecordedReaction = new BooleanSetting("Use Rec. Reaction", true);
    private final NumberSetting  minReactionMs   = new NumberSetting("Min Reaction",   120.0, 300.0, 80.0, 10.0);
    private final NumberSetting  maxReactionMs   = new NumberSetting("Max Reaction",   260.0, 500.0, 150.0, 10.0);
    private final BooleanSetting learnFromHits   = new BooleanSetting("Learn From Hits",  true);
    private final NumberSetting  hitReward       = new NumberSetting("Hit Reward",        1.02, 1.10, 1.00, 0.005);
    private final NumberSetting  missPenalty     = new NumberSetting("Miss Penalty",      0.98, 1.00, 0.90, 0.005);
    private final BooleanSetting contextClusters = new BooleanSetting("Context Clusters", true);
    private final BooleanSetting activeLearning  = new BooleanSetting("Active Learning",  true);
    private final BooleanSetting confidenceNoise = new BooleanSetting("Confidence Noise", true);
    private final NumberSetting  maxCPS          = new NumberSetting("Max CPS",           20.0, 20.0, 10.0, 0.5);
    private final NumberSetting  maxReach        = new NumberSetting("Max Reach",          3.0, 3.2, 2.5, 0.05);
    private final NumberSetting  maxSnapAngle    = new NumberSetting("Max Snap Angle",    35.0, 45.0, 15.0, 1.0);
    private final NumberSetting  latencyPause    = new NumberSetting("Latency Pause",     150.0, 500.0, 50.0, 10.0);
    private final BooleanSetting postKickTune    = new BooleanSetting("Post-Kick Tune",   true);
    private final BooleanSetting debugLog        = new BooleanSetting("Debug Log",        false);
    private final BooleanSetting hudEnabled     = new BooleanSetting("HUD",              true);
    private final BooleanSetting hudDetailed    = new BooleanSetting("HUD Detailed",     false);
    private final Random rng = new Random();
    private final ProfileDatabase db = new ProfileDatabase();
    private boolean recording = false;
    private int     recordTicks = 0;
    private int     recordedReactionTicks = 3;
    private int     lastSwingTime = 0;
    private int     ticksSinceLastHit = 0;
    private long    lastSimTick = 0;
    private long    pingMs = 0;
    private int     tickJitter = 0;
    private long    lastTickNano = 0;
    private float lastObservedYaw = 0f, lastObservedPitch = 0f;
    private float lastAIYawApplied = 0f, lastAIPitchApplied = 0f;
    private int   nnHoldLeft = 0;
    private float nnHoldYaw = 0f, nnHoldPitch = 0f;
    private float nnNoiseYaw = 0f, nnNoisePitch = 0f;
    private int   reactionCooldown = 0;
    private final Deque<float[]> recentDeltas = new ArrayDeque<>();
    private double[] lastClusterMix = new double[6];
    private long  lastAttackTimeMs = 0L;
    private long  nextAttackDelayMs = 0L;
    private int   comboPosition = 0;
    private int   consecutiveMisses = 0;
    private int   consecutiveHits = 0;
    private long  comboStartMs = 0L;
    private long  hurtRecentUntilMs = 0L;
    private long  knockbackRecentUntilMs = 0L;
    private int   markovState = 1;
    private int   recoveryTicksLeft = 0;
    private float recoveryAimMult = 1.0f;
    private Entity  lockedTarget = null;
    private int     switchCooldown = 0;
    private Vec3    lastKnownTargetPos = null;
    private boolean teleportFlag = false;
    private double lastTargetHealth = -1;
    private int    lastAttackTick = -1;
    private String  hudLine1 = "";
    private String  hudLine2 = "";
    private String  hudLine3 = "";
    private long    lastKickDetectedMs = 0;
    private float   detectedKickPenalty = 1.0f;
    private int     currentTick = 0;
    private boolean warnFlag = false;
    private boolean freezeRecord = false;

    public Aura() {
        super("Aura", Category.FIGHT);

        addSettings(
                workMode, profileSlot,
                simBotCount, simBotMode, recordAim, recordAttack, recordRecovery,
                recordWorld, autoStopTicks, saveOnStop,
                aimInfluence, topK, searchBudget, nnHoldTicks, noiseMult,
                manualOverride, correctionGain, maxGoodDist, gcdFix, pixelPlayback, antiPattern,
                targetCPS, humanShape, peakBoost, peakThreshold, minIntervalMs, maxIntervalMs,
                jitterScale, useRecovery, useMarkov, useFactors,
                attackErrYaw, attackErrPitch, attackReach, attackSkipHurt,
                useRecordedReaction, minReactionMs, maxReactionMs,
                learnFromHits, hitReward, missPenalty, contextClusters, activeLearning, confidenceNoise,
                maxCPS, maxReach, maxSnapAngle, latencyPause, postKickTune, debugLog,
                hudEnabled, hudDetailed
        );

        db.loadAll();
    }

    @Override
    public void onEnable() {
        if (mc.player != null) {
            lastObservedYaw   = mc.player.getYRot();
            lastObservedPitch = mc.player.getXRot();
            lastSwingTime     = mc.player.swingTime;
        }
        lastAIYawApplied   = 0f;
        lastAIPitchApplied = 0f;
        nnHoldLeft = 0;
        reactionCooldown = 0;
        recentDeltas.clear();
        lockedTarget = null;
        switchCooldown = 0;
        lastKnownTargetPos = null;
        comboPosition = 0;
        consecutiveHits = 0;
        consecutiveMisses = 0;
        lastAttackTimeMs = 0L;
        nextAttackDelayMs = 0L;
        hurtRecentUntilMs = 0L;
        knockbackRecentUntilMs = 0L;
        markovState = 1;
        recoveryTicksLeft = 0;
        recoveryAimMult = 1.0f;
        recordTicks = 0;
        currentTick = 0;

        if ("Record".equals(workMode.getMode())) {
            startRecordSession();
        } else if ("Train".equals(workMode.getMode())) {
            db.recomputeAll();
            saveDebug("Training done. Aim=" + db.aim.size()
                    + " Attacks=" + db.attacks.size()
                    + " Recovery=" + db.recovery.size());
        }

        log("Aura enabled in " + workMode.getMode() + " mode.");
        super.onEnable();
    }

    @Override
    public void onDisable() {
        if (recording) stopRecordSession();
        EventFreeLook.disable();
        if (mc.options != null && mc.options.keyJump != null)
            mc.options.keyJump.setDown(false);
        log("Aura disabled.");
        super.onDisable();
    }

    @Subscribe
    public void onUpdate(EventUpdate e) {
        if (mc.player == null || mc.level == null) return;
        long nowNano = System.nanoTime();
        if (lastTickNano != 0) {
            long deltaNs = nowNano - lastTickNano;
            double expected = 50_000_000.0;
            tickJitter = (int) Math.round(Math.abs(deltaNs - expected) / 1_000_000.0);
        }
        lastTickNano = nowNano;
        currentTick++;
        if (e.getStage() == EventUpdate.Stage.PRE) {
            handlePre(e);
        } else if (e.getStage() == EventUpdate.Stage.POST) {
            handlePost(e);
        }
    }

    @Subscribe
    public void onTick(EventTick e) {
        if (mc.player == null || mc.level == null) return;
        if (mc.player.hurtTime > 0) hurtRecentUntilMs = System.currentTimeMillis() + 350;
        Vec3 mv = mc.player.getDeltaMovement();
        if (Math.hypot(mv.x, mv.z) > 0.6) knockbackRecentUntilMs = System.currentTimeMillis() + 200;
    }

    private void handlePre(EventUpdate e) {
        float obsYaw   = e.getYaw();
        float obsPitch = e.getPitch();
        float rawDYaw   = wrapDegrees(obsYaw - lastObservedYaw);
        float rawDPitch = obsPitch - lastObservedPitch;
        float manualDYaw   = rawDYaw   - lastAIYawApplied;
        float manualDPitch = rawDPitch - lastAIPitchApplied;
        lastAIYawApplied   = 0f;
        lastAIPitchApplied = 0f;
        Entity target = findTarget();
        lockedTarget = target;
        if ("Record".equals(workMode.getMode())) {
            handleRecordTick(target, manualDYaw, manualDPitch, e);
        } else {
            EventFreeLook.enable(lastObservedYaw, lastObservedPitch);
            handlePlayTick(target, manualDYaw, manualDPitch, e);
        }

        lastObservedYaw   = obsYaw;
        lastObservedPitch = obsPitch;
    }

    private void handlePost(EventUpdate e) {
        if ("Play".equals(workMode.getMode())) {
            attackTickPost();
        }
        updateHud();
    }

    private Entity findTarget() {
        if (mc.player == null || mc.level == null) return null;

        if (switchCooldown > 0) switchCooldown--;
        if (lockedTarget != null && isValidTarget(lockedTarget)
                && mc.player.distanceTo(lockedTarget) <= attackReach.getValue() + 1.5) {
            return lockedTarget;
        }

        Entity best = null;
        double bestDist = attackReach.getValue() + 2.0;

        for (Entity e : mc.level.entitiesForRendering()) {
            if (!isValidTarget(e)) continue;
            double d = mc.player.distanceTo(e);
            if (d < bestDist) {
                bestDist = d;
                best = e;
            }
        }
        return best;
    }

    private boolean isValidTarget(Entity e) {
        if (e == null || e == mc.player) return false;
        if (!(e instanceof Player)) return false;
        if (!(e instanceof LivingEntity le) || !le.isAlive()) return false;
        if (mc.player.isAlliedTo(e)) return false;
        if (!mc.player.hasLineOfSight(e)) return false;
        return true;
    }

    private StateContext buildContext(Entity target, float manualDYaw, float manualDPitch) {
        StateContext c = new StateContext();
        Vec3 eye   = mc.player.getEyePosition();
        Vec3 mv    = mc.player.getDeltaMovement();
        c.myX = mc.player.getX();
        c.myY = mc.player.getY();
        c.myZ = mc.player.getZ();
        c.myVX = (float) mv.x;
        c.myVY = (float) mv.y;
        c.myVZ = (float) mv.z;
        c.myYaw = mc.player.getYRot();
        c.myPitch = mc.player.getXRot();
        c.myHealth = mc.player.getHealth();
        c.myFood = mc.player.getFoodData().getFoodLevel();
        c.mySaturation = mc.player.getFoodData().getSaturationLevel();
        c.myOnGround = mc.player.onGround();
        c.mySprinting = mc.player.isSprinting();
        c.mySneaking = mc.player.isShiftKeyDown();
        c.mySwimming = mc.player.isSwimming();
        c.myFlying = mc.player.getAbilities().flying;
        c.myFallFlying = mc.player.isFallFlying();
        c.myHurtTime = mc.player.hurtTime;
        c.mySwingTime = mc.player.swingTime;
        c.myAttackCooldown = mc.player.getAttackStrengthScale(0.0f);
        c.myFallDistance = mc.player.fallDistance;
        c.myInWater = mc.player.isInWater();
        c.myInLava = mc.player.isInLava();
        c.myInWeb = mc.player.isInPowderSnow;
        c.myBlocking = mc.player.isBlocking();
        c.myUsingItem = mc.player.isUsingItem();
        if (target != null) {
            Vec3 tv = target.getDeltaMovement();
            Vec3 tgt = target.position().add(0, target.getBbHeight() * 0.5, 0);
            c.hasTarget = true;
            c.targetId = target.getId();
            c.targetX = target.getX();
            c.targetY = target.getY();
            c.targetZ = target.getZ();
            c.targetVX = (float) tv.x;
            c.targetVY = (float) tv.y;
            c.targetVZ = (float) tv.z;
            c.targetYaw = target.getYRot();
            c.targetPitch = target.getXRot();
            c.targetHeight = target.getBbHeight();
            c.targetWidth = target.getBbWidth();
            c.targetOnGround = target.onGround();
            c.targetSprinting = target.isSprinting();
            c.targetSneaking = target.isShiftKeyDown();
            c.targetSwimming = target.isSwimming();
            c.targetFallFlying = target.hasPose(Pose.FALL_FLYING);
            c.targetInWater = target.isInWater();

            if (target instanceof LivingEntity le) {
                c.targetHealth = le.getHealth();
                c.targetMaxHealth = le.getMaxHealth();
                c.targetHurtTime = le.hurtTime;
                c.targetDeathTime = le.deathTime;
                c.targetBlocking = le.isBlocking();
                c.targetUsingItem = le.isUsingItem();
            }
            double dx = tgt.x - eye.x;
            double dy = tgt.y - eye.y;
            double dz = tgt.z - eye.z;
            c.distXZ = (float) Math.sqrt(dx * dx + dz * dz);
            c.dist3D = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);

            c.wantYaw   = (float) (Math.atan2(dz, dx) * 180.0 / Math.PI) - 90.0f;
            c.wantPitch = (float) (-(Math.atan2(dy, c.distXZ) * 180.0 / Math.PI));
            c.errYaw   = wrapDegrees(c.wantYaw - c.myYaw);
            c.errPitch = c.wantPitch - c.myPitch;
            float lastErrYaw = c.errYaw;
            float lastErrPitch = c.errPitch;
            if (db.lastCtx != null) {
                lastErrYaw = db.lastCtx.errYaw;
                lastErrPitch = db.lastCtx.errPitch;
            }
            c.dErrYaw   = c.errYaw - lastErrYaw;
            c.dErrPitch = c.errPitch - lastErrPitch;
            double tx = eye.x - tgt.x;
            double ty = eye.y - tgt.y;
            double tz = eye.z - tgt.z;
            double txz = Math.sqrt(tx * tx + tz * tz);
            float wantLookYaw   = (float) (Math.atan2(tz, tx) * 180.0 / Math.PI) - 90.0f;
            float wantLookPitch = (float) (-(Math.atan2(ty, txz) * 180.0 / Math.PI));
            float dLookYaw   = Math.abs(wrapDegrees(wantLookYaw - c.targetYaw));
            float dLookPitch = Math.abs(wantLookPitch - c.targetPitch);
            c.targetLookingAtMe = dLookYaw < 35f && dLookPitch < 30f;
            float dirToMe = (float) (Math.atan2(eye.z - tgt.z, eye.x - tgt.x) * 180.0 / Math.PI) - 90.0f;
            float tvAngle = (float) (Math.atan2(tv.z, tv.x) * 180.0 / Math.PI) - 90.0f;
            c.targetMovingTowardMe = Math.abs(wrapDegrees(dirToMe - tvAngle)) > 120f;
            c.hasLineOfSight = mc.player.hasLineOfSight(target);
        } else {
            c.hasTarget = false;
            c.targetId = -1;
        }

        c.manualDYaw = manualDYaw;
        c.manualDPitch = manualDPitch;
        c.manualMagnitude = (float) Math.hypot(manualDYaw, manualDPitch);
        if (recordWorld.isEnabled() && mc.level != null) {
            BlockPos me = mc.player.blockPosition();
            BlockState bs = mc.level.getBlockState(me.below());
            c.groundBlock = bs.getBlock().toString().hashCode();
            c.lightLevel = mc.level.getMaxLocalRawBrightness(me);
            c.isDay = mc.level.isDay();
            c.biomeHash = mc.level.getBiome(me).toString().hashCode();
        }
        c.pingMs = pingMs;
        c.tickJitter = tickJitter;
        long now = System.currentTimeMillis();
        c.timeSinceLastHitMs = now - lastAttackTimeMs;
        c.timeSinceComboStartMs = now - comboStartMs;
        c.comboPosition = comboPosition;
        c.consecutiveHits = consecutiveHits;
        c.consecutiveMisses = consecutiveMisses;
        c.selfInHurt = mc.player.hurtTime > 0;
        c.knockbackRecently = (now < knockbackRecentUntilMs);
        c.hurtRecently = (now < hurtRecentUntilMs);
        c.contextFlag = computeContextFlag(c, db.lastCtx);
        db.lastCtx = c;

        return c;
    }

    private byte computeContextFlag(StateContext c, StateContext prev) {
        if (prev == null) return 0;
        byte f = 0;
        if (c.targetId != prev.targetId) f |= 1;
        if (Math.signum(c.targetVX) != Math.signum(prev.targetVX)) f |= 2;
        if (Math.signum(c.targetVZ) != Math.signum(prev.targetVZ)) f |= 2;
        if (Math.signum(c.errYaw) != Math.signum(prev.errYaw) && Math.abs(c.errYaw) > 1f) f |= 4;
        if (Math.signum(c.errPitch) != Math.signum(prev.errPitch) && Math.abs(c.errPitch) > 1f) f |= 4;
        return f;
    }

    private void startRecordSession() {
        recording = true;
        recordTicks = 0;
        ticksSinceLastHit = 0;
        lastSwingTime = mc.player != null ? mc.player.swingTime : 0;
        db.aim.clear();
        db.attacks.clear();
        db.recovery.clear();
        SimServer.start(simBotCount.getValue().intValue(), simBotMode.getMode());
        log("Recording started. Bots=" + simBotCount.getValue().intValue()
                + " mode=" + simBotMode.getMode());
    }

    private void stopRecordSession() {
        recording = false;
        SimServer.stop();
        db.recomputeAll();
        if (saveOnStop.isEnabled()) db.saveAll();
        log("Recording stopped. aim=" + db.aim.size()
                + " attacks=" + db.attacks.size()
                + " recovery=" + db.recovery.size());
    }

    private void handleRecordTick(Entity target, float manualDYaw, float manualDPitch, EventUpdate e) {
        if (!recording) return;
        recordTicks++;

        if (autoStopTicks.getValue() > 0 && recordTicks >= autoStopTicks.getValue()) {
            stopRecordSession();
            return;
        }

        if (recordAim.isEnabled() && target != null) {
            StateContext c = buildContext(target, manualDYaw, manualDPitch);
            AimRecord r = new AimRecord();
            r.ctx = c;
            r.mouseDX = manualDYaw;
            r.mouseDY = manualDPitch;
            r.exactYaw = e.getYaw();
            r.exactPitch = e.getPitch();
            db.aim.add(r);
        }

        boolean attacked = detectAttack();
        if (attacked) {
            if (recordAttack.isEnabled() && target != null) {
                StateContext c = buildContext(target, manualDYaw, manualDPitch);
                AttackRecord r = new AttackRecord();
                r.ctx = c;
                r.intervalFromPrevMs = (int) (System.currentTimeMillis() - lastAttackTimeMs);
                r.comboPosition = comboPosition;
                r.wasCrit = !mc.player.onGround()
                        && mc.player.getDeltaMovement().y < -0.08;
                db.attacks.add(r);
            }
            comboPosition++;
            if (comboPosition > 8) comboPosition = 8;
            lastAttackTimeMs = System.currentTimeMillis();
            ticksSinceLastHit = 0;
            lastAttackTick = currentTick;
        } else {
            ticksSinceLastHit++;
        }

        if (recordRecovery.isEnabled() && target != null) {
            boolean shouldRecord =
                    (mc.player.hurtTime > 0 && mc.player.hurtTime >= 9)
                    || (Math.hypot(mc.player.getDeltaMovement().x, mc.player.getDeltaMovement().z) > 0.6)
                    || (ticksSinceLastHit > 40 && comboPosition > 0);

            if (shouldRecord) {
                RecoveryRecord r = new RecoveryRecord();
                r.ctx = buildContext(target, manualDYaw, manualDPitch);
                r.cause = classifyRecoveryCause();
                r.tickStamp = currentTick;
                db.recovery.add(r);
            }
        }

        updateSimFeedback(target);
    }

    private String classifyRecoveryCause() {
        if (mc.player.hurtTime > 0) return "hurt";
        if (Math.hypot(mc.player.getDeltaMovement().x, mc.player.getDeltaMovement().z) > 0.6)
            return "knockback";
        if (ticksSinceLastHit > 40 && comboPosition > 0) return "combo_break";
        return "unknown";
    }

    private boolean detectAttack() {
        int st = mc.player.swingTime;
        boolean justSwung = st < lastSwingTime;
        lastSwingTime = st;
        return justSwung;
    }

    private void updateSimFeedback(Entity target) {
        if (target instanceof LivingEntity le) {
            double hp = le.getHealth();
            if (lastTargetHealth >= 0 && lastAttackTick >= 0
                    && currentTick - lastAttackTick <= 2) {
                boolean hit = hp < lastTargetHealth - 0.01;
                if (hit) {
                    consecutiveHits++;
                    consecutiveMisses = 0;
                    if (!db.attacks.isEmpty() && learnFromHits.isEnabled()) {
                        db.attacks.get(db.attacks.size() - 1).wasHit = true;
                    }
                } else {
                    consecutiveMisses++;
                    consecutiveHits = 0;
                }
                lastAttackTick = -1;
            }
            lastTargetHealth = hp;
        }
    }

    private void handlePlayTick(Entity target, float manualDYaw, float manualDPitch, EventUpdate e) {
        if (target == null) {
            nnHoldLeft = 0;
            reactionCooldown = 0;
            lastKnownTargetPos = null;
            return;
        }

        checkTeleport(target);
        StateContext ctx = buildContext(target, manualDYaw, manualDPitch);
        if (tickJitter > latencyPause.getValue()) {
            applyDeltaToEvent(e, manualDYaw, manualDPitch);
            lastAIYawApplied = 0f;
            lastAIPitchApplied = 0f;
            return;
        }
        int clusterId = -1;
        double[] clusterMix = null;
        if (contextClusters.isEnabled() && db.clusters.length == 6) {
            clusterMix = computeClusterMix(ctx);
            clusterId = argmax(clusterMix);
            lastClusterMix = clusterMix;
        }
        float reactionDelta = 0f;
        if (reactionCooldown > 0) {
            reactionCooldown--;
            reactionDelta = 0f;
        } else if (ctx.contextFlag != 0 && useRecordedReaction.isEnabled()) {
            reactionCooldown = db.reactionTicks + rng.nextInt(Math.max(1, db.reactionJitterTicks));
        }
        float aiYaw = 0f, aiPitch = 0f;
        if (reactionCooldown == 0 && !db.aim.isEmpty()) {
            if (nnHoldLeft > 0) {
                nnHoldLeft--;
                float nY = (float) rng.nextGaussian() * nnNoiseYaw * noiseMult.getValue().floatValue();
                float nP = (float) rng.nextGaussian() * nnNoisePitch * noiseMult.getValue().floatValue();
                aiYaw   = nnHoldYaw   + nY;
                aiPitch = nnHoldPitch + nP;
            } else {
                float[] result = knnLookup(ctx, clusterId, clusterMix);
                aiYaw   = result[0];
                aiPitch = result[1];
                nnHoldYaw = result[0];
                nnHoldPitch = result[1];
                nnNoiseYaw = result[2];
                nnNoisePitch = result[3];
                nnHoldLeft = (int) nnHoldTicks.getValue().floatValue();
            }
        } else if (db.aim.isEmpty()) {
            aiYaw   = ctx.errYaw * 0.35f;
            aiPitch = ctx.errPitch * 0.35f;
        }
        aiYaw   += ctx.errYaw * correctionGain.getValue().floatValue();
        aiPitch += ctx.errPitch * correctionGain.getValue().floatValue();
        if (antiPattern.isEnabled()) {
            pushDelta(aiYaw, aiPitch);
            if (isCyclic()) {
                aiYaw   += (float) (rng.nextDouble() - 0.5) * 0.15f;
                aiPitch += (float) (rng.nextDouble() - 0.5) * 0.12f;
            }
        }
        if (useRecovery.isEnabled() && recoveryTicksLeft > 0) {
            recoveryTicksLeft--;
            aiYaw   *= recoveryAimMult;
            aiPitch *= recoveryAimMult;
        }
        float snapMax = maxSnapAngle.getValue().floatValue();
        aiYaw   = clamp(aiYaw, -snapMax, snapMax);
        aiPitch = clamp(aiPitch, -snapMax, snapMax);
        float w = aimInfluence.getValue().floatValue();
        w *= Math.max(0f, 1f - ctx.manualMagnitude / manualOverride.getValue().floatValue());
        w *= detectedKickPenalty;
        if (activeLearning.isEnabled() && clusterMix != null) {
            double cover = coverageScore(clusterMix);
            w *= (float) (0.5 + 0.5 * cover);
        }

        float finalDYaw   = manualDYaw   + aiYaw   * w;
        float finalDPitch = manualDPitch + aiPitch * w;

        if (gcdFix.isEnabled()) {
            double f2 = getF2();
            finalDYaw   = snapToPixelGrid(finalDYaw, f2);
            finalDPitch = snapToPixelGrid(finalDPitch, f2);
        }

        float newYaw   = e.getYaw() + finalDYaw;
        float newPitch = clampPitch(e.getPitch() + finalDPitch);
        e.setYaw(newYaw);
        e.setPitch(newPitch);
        mc.player.setYRot(newYaw);
        mc.player.setXRot(newPitch);

        lastAIYawApplied   = finalDYaw   - manualDYaw;
        lastAIPitchApplied = finalDPitch - manualDPitch;
        if (reactionCooldown == 0) {
            planAttack(target, ctx);
        }
    }

    private void applyDeltaToEvent(EventUpdate e, float manualDYaw, float manualDPitch) {
        if (gcdFix.isEnabled()) {
            double f2 = getF2();
            manualDYaw   = snapToPixelGrid(manualDYaw, f2);
            manualDPitch = snapToPixelGrid(manualDPitch, f2);
        }
        float newYaw   = e.getYaw() + manualDYaw;
        float newPitch = clampPitch(e.getPitch() + manualDPitch);
        e.setYaw(newYaw);
        e.setPitch(newPitch);
        mc.player.setYRot(newYaw);
        mc.player.setXRot(newPitch);
    }

    private float[] knnLookup(StateContext ctx, int clusterId, double[] clusterMix) {
        List<Integer> candidates = strideSample(db.aim.size(), searchBudget.getValue().intValue());
        int K = Math.max(2, Math.min((int) topK.getValue().floatValue(), candidates.size()));

        int[]    bestIdx = new int[K];
        double[] bestDist = new double[K];
        Arrays.fill(bestDist, Double.MAX_VALUE);
        Arrays.fill(bestIdx, -1);

        for (int i : candidates) {
            AimRecord r = db.aim.get(i);
            if (contextClusters.isEnabled() && clusterId >= 0) {
                if (db.aimCluster[i] != clusterId && clusterMix[db.aimCluster[i]] < 0.15) continue;
            }

            double d = stateDistance(ctx, r.ctx);
            if (activeLearning.isEnabled() && db.aimWeights != null) {
                d /= Math.max(0.2, db.aimWeights[i]);
            }
            int worst = 0;
            for (int k = 1; k < K; k++) if (bestDist[k] > bestDist[worst]) worst = k;
            if (d < bestDist[worst]) {
                bestDist[worst] = d;
                bestIdx[worst] = i;
            }
        }
        double wSum = 0, wy = 0, wp = 0;
        for (int k = 0; k < K; k++) {
            if (bestIdx[k] < 0) continue;
            AimRecord r = db.aim.get(bestIdx[k]);
            double w = 1.0 / (1.0 + bestDist[k]);
            wy += w * r.mouseDX;
            wp += w * r.mouseDY;
            wSum += w;
        }

        if (wSum < 1e-6) {
            return new float[]{ ctx.errYaw * 0.35f, ctx.errPitch * 0.35f, 0.15f, 0.10f };
        }

        float meanY = (float) (wy / wSum);
        float meanP = (float) (wp / wSum);
        double varY = 0, varP = 0; int n = 0;
        for (int k = 0; k < K; k++) {
            if (bestIdx[k] < 0) continue;
            AimRecord r = db.aim.get(bestIdx[k]);
            double dy = r.mouseDX - meanY;
            double dp = r.mouseDY - meanP;
            varY += dy * dy;
            varP += dp * dp;
            n++;
        }
        double stdY = n > 1 ? Math.sqrt(varY / n) : 0.15;
        double stdP = n > 1 ? Math.sqrt(varP / n) : 0.10;
        stdY = clampD(stdY, 0.03, 0.7);
        stdP = clampD(stdP, 0.03, 0.5);
        if (confidenceNoise.isEnabled()) {
            double avgDist = 0; int cnt = 0;
            for (double d : bestDist) if (d < Double.MAX_VALUE) { avgDist += d; cnt++; }
            avgDist /= Math.max(1, cnt);
            double conf = 1.0 / (1.0 + avgDist);
            double boost = 1.0 + (1.0 - conf) * 0.8;
            stdY *= boost;
            stdP *= boost;
        }

        return new float[]{
                meanY, meanP,
                (float) stdY, (float) stdP
        };
    }

    private double stateDistance(StateContext a, StateContext b) {
        double dDist   = Math.abs(a.dist3D - b.dist3D);
        double dHeight = Math.abs(a.targetHeight - b.targetHeight);
        double dMyVel  = Math.hypot(a.myVX - b.myVX, a.myVZ - b.myVZ);
        double dTVel   = Math.hypot(a.targetVX - b.targetVX, a.targetVZ - b.targetVZ);
        double dErrY   = Math.abs(a.errYaw - b.errYaw);
        double dErrP   = Math.abs(a.errPitch - b.errPitch);
        double dPhase  = (a.contextFlag != 0) == (b.contextFlag != 0) ? 0.0 : 0.8;

        double dState = 0;
        if (a.myOnGround != b.myOnGround) dState += 1;
        if (a.mySprinting != b.mySprinting) dState += 1;
        if (a.targetOnGround != b.targetOnGround) dState += 1;
        if (a.targetSprinting != b.targetSprinting) dState += 1;
        if (a.targetLookingAtMe != b.targetLookingAtMe) dState += 1;

        return dDist * 3.0
                + dHeight * 2.0
                + dState * 1.5
                + dMyVel * 1.6
                + dTVel * 1.0
                + dErrY * 0.9
                + dErrP * 0.7
                + dPhase * 1.0;
    }
    private void planAttack(Entity target, StateContext ctx) {
        long now = System.currentTimeMillis();
        if (now - lastAttackTimeMs < nextAttackDelayMs) return;
        if (Math.abs(ctx.errYaw) > attackErrYaw.getValue()) return;
        if (Math.abs(ctx.errPitch) > attackErrPitch.getValue()) return;
        if (ctx.dist3D > attackReach.getValue()) return;
        if (attackSkipHurt.isEnabled() && ctx.selfInHurt) return;
        nextAttackDelayMs = computeNextAttackDelay(ctx);
        lastAttackTimeMs = now;
        sendAttack(target);
        comboPosition++;
        if (comboPosition > 8) comboPosition = 8;
        if (comboPosition == 1) comboStartMs = now;
    }

    private long computeNextAttackDelay(StateContext ctx) {
        if (db.attacks.isEmpty()) {
            return (long) (1000.0 / targetCPS.getValue());
        }
        int srcIdx;
        if (useMarkov.isEnabled() && db.markovMatrix != null) {
            srcIdx = sampleFromMarkov();
        } else {
            srcIdx = rng.nextInt(db.attacks.size());
        }
        AttackRecord src = db.attacks.get(srcIdx);
        double recorded = src.intervalFromPrevMs;
        if (recorded <= 0) recorded = db.meanIntervalMs;
        double recordedMean = Math.max(50.0, db.meanIntervalMs);
        double targetMean   = 1000.0 / Math.max(1.0, Math.min(maxCPS.getValue(), targetCPS.getValue()));

        double n = recorded / recordedMean;
        double gamma = humanShape.getValue();
        double shaped = Math.pow(Math.max(0.05, n), gamma);
        double peakTh = peakThreshold.getValue();
        if (n < peakTh) {
            shaped *= peakBoost.getValue();
        }
        shaped *= targetMean;
        if (useFactors.isEnabled()) {
            long now = System.currentTimeMillis();
            if (now < hurtRecentUntilMs) shaped *= db.factorHurt;
            if (now < knockbackRecentUntilMs) shaped *= db.factorKnockback;
            if (consecutiveMisses > 0) shaped *= db.factorMiss;
            if (consecutiveHits >= 3) shaped *= db.factorStreak;
            if (!mc.player.onGround()) shaped *= db.factorSelfAir;
            if (ctx.hasTarget && !ctx.targetOnGround) shaped *= db.factorTargetAir;
            if (pingMs > 100) shaped *= db.factorPing;
            if (ctx.comboPosition == 1) shaped *= db.factorComboStart;
        }
        double js = jitterScale.getValue();
        shaped *= (1.0 + (rng.nextDouble() - 0.5) * 2.0 * js);
        long minI = (long) minIntervalMs.getValue().longValue();
        long maxI = (long) maxIntervalMs.getValue().longValue();
        long out = (long) shaped;
        if (out < minI) out = minI;
        if (out > maxI) out = maxI;
        markovState = classifyInterval(out, targetMean);

        return out;
    }

    private int sampleFromMarkov() {
        double[] row = db.markovMatrix[markovState];
        double r = rng.nextDouble();
        double acc = 0;
        int bucket = 0;
        for (int i = 0; i < row.length; i++) {
            acc += row[i];
            if (r <= acc) { bucket = i; break; }
        }
        double mean = Math.max(50.0, db.meanIntervalMs);
        double lo = bucket == 0 ? 0 : db.bucketEdges[bucket - 1];
        double hi = bucket < db.bucketEdges.length ? db.bucketEdges[bucket] : Double.MAX_VALUE;

        for (int tries = 0; tries < 200; tries++) {
            int idx = rng.nextInt(db.attacks.size());
            double iv = db.attacks.get(idx).intervalFromPrevMs;
            double n = iv / mean;
            if (n >= lo && n < hi) return idx;
        }
        return rng.nextInt(db.attacks.size());
    }

    private int classifyInterval(long ms, double mean) {
        double n = ms / mean;
        if (n < 0.70) return 0;
        if (n < 0.95) return 1;
        if (n < 1.25) return 2;
        return 3;
    }

    private void attackTickPost() {
        if (lastAttackTick >= 0 && currentTick - lastAttackTick == 1) {
            Entity t = lockedTarget;
            if (t instanceof LivingEntity le) {
                double hpNow = le.getHealth();
                if (lastTargetHealth >= 0) {
                    boolean hit = hpNow < lastTargetHealth - 0.01;
                    if (hit) {
                        consecutiveHits++;
                        consecutiveMisses = 0;
                        if (learnFromHits.isEnabled()) reinforce(true);
                    } else {
                        consecutiveMisses++;
                        consecutiveHits = 0;
                        if (learnFromHits.isEnabled()) reinforce(false);
                    }
                }
                lastTargetHealth = hpNow;
            }
            lastAttackTick = -1;
        }
    }

    private void sendAttack(Entity target) {
        if (target == null) return;
        mc.player.attack(target);
        mc.player.swing(InteractionHand.MAIN_HAND);
        lastAttackTick = currentTick;
    }
    private void reinforce(boolean hit) {
        if (db.aimWeights == null) return;
        StateContext ctx = db.lastCtx;
        if (ctx == null) return;
        List<Integer> cand = strideSample(db.aim.size(), Math.min(200, db.aim.size()));
        int K = (int) topK.getValue().intValue();
        int[] idx = new int[K];
        double[] dist = new double[K];
        Arrays.fill(dist, Double.MAX_VALUE);
        Arrays.fill(idx, -1);

        for (int i : cand) {
            double d = stateDistance(ctx, db.aim.get(i).ctx);
            int worst = 0;
            for (int k = 1; k < K; k++) if (dist[k] > dist[worst]) worst = k;
            if (d < dist[worst]) { dist[worst] = d; idx[worst] = i; }
        }

        double reward = hit ? hitReward.getValue() : missPenalty.getValue();
        for (int i : idx) {
            if (i < 0) continue;
            db.aimWeights[i] = (float) Math.min(10.0, Math.max(0.1, db.aimWeights[i] * reward));
        }
    }
    
    private void checkTeleport(Entity target) {
        Vec3 cur = target.position();
        if (lastKnownTargetPos == null) {
            lastKnownTargetPos = cur;
            teleportFlag = false;
            return;
        }
        double jump = cur.distanceTo(lastKnownTargetPos);
        lastKnownTargetPos = cur;
        teleportFlag = jump > 3.0;
        if (teleportFlag) {
            nnHoldLeft = 0;
            reactionCooldown = 0;
        }
    }

    private void pushDelta(float dy, float dp) {
        recentDeltas.addLast(new float[]{dy, dp});
        if (recentDeltas.size() > 8) recentDeltas.removeFirst();
    }

    private boolean isCyclic() {
        if (recentDeltas.size() < 6) return false;
        float[] arr = new float[recentDeltas.size() * 2];
        int i = 0;
        for (float[] d : recentDeltas) { arr[i++] = d[0]; arr[i++] = d[1]; }
        double mean = 0;
        for (float v : arr) mean += v;
        mean /= arr.length;
        double var = 0;
        for (float v : arr) { double dx = v - mean; var += dx * dx; }
        var /= arr.length;
        return var < 0.02;
    }

    public void detectKickAndTune() {
        if (!postKickTune.isEnabled()) return;
        long now = System.currentTimeMillis();
        if (now - lastKickDetectedMs < 30_000) return;
        lastKickDetectedMs = now;
        detectedKickPenalty = Math.max(0.3f, detectedKickPenalty - 0.15f);
        double cps = targetCPS.getValue();
        if (cps > 8) targetCPS.setValue(cps * 0.9);
        noiseMult.setValue(Math.min(2.0, noiseMult.getValue() + 0.2));
        log("Kick detected. Tuning down: CPS=" + targetCPS.getValue()
                + " Noise=" + noiseMult.getValue());
    }

    private void updateHud() {
        if (!hudEnabled.isEnabled()) return;

        if (recording) {
            hudLine1 = String.format("§bREC §fAim=%d Atk=%d Rec=%d T=%d",
                    db.aim.size(), db.attacks.size(), db.recovery.size(), recordTicks);
            hudLine2 = String.format("§7CPS=%.1f | Px/tick avg=%.2f/%.2f",
                    db.runningCPS, db.runningPxY, db.runningPxP);
        } else if ("Play".equals(workMode.getMode())) {
            hudLine1 = String.format("§aAura §fCPS=%.1f | Hold=%d | Rxn=%d",
                    targetCPS.getValue(), nnHoldLeft, reactionCooldown);
            hudLine2 = String.format("§7W=%.2f | S=%d | H=%d | M=%d",
                    aimInfluence.getValue(), consecutiveHits, comboPosition, consecutiveMisses);
        } else {
            hudLine1 = "§eAura §7(Train)";
            hudLine2 = "§7aim=" + db.aim.size();
        }

        if (hudDetailed.isEnabled() && mc.player != null) {
            hudLine3 = String.format("§7Cluster=%d | Jump=%d | Ping=%d",
                    argmax(lastClusterMix), tickJitter, pingMs);
        }
    }

    public String[] getHudLines() {
        return new String[]{ hudLine1, hudLine2, hudLine3 };
    }

    private double[] computeClusterMix(StateContext c) {
        double[] out = new double[6];
        if (db.clusters == null || db.clusters.length != 6) {
            Arrays.fill(out, 1.0 / 6);
            return out;
        }
        double sum = 0;
        for (int i = 0; i < 6; i++) {
            double d = clusterDistance(c, db.clusters[i]);
            out[i] = 1.0 / (1.0 + d);
            sum += out[i];
        }
        if (sum < 1e-9) { Arrays.fill(out, 1.0 / 6); return out; }
        for (int i = 0; i < 6; i++) out[i] /= sum;
        return out;
    }

    private double clusterDistance(StateContext c, double[] centroid) {
        double d0 = c.dist3D - centroid[0];
        double d1 = Math.hypot(c.targetVX, c.targetVZ) - centroid[1];
        double d2 = Math.hypot(c.myVX, c.myVZ) - centroid[2];
        double d3 = Math.hypot(c.errYaw, c.errPitch) - centroid[3];
        double d4 = c.myVY - centroid[4];
        double d5 = c.targetY - c.myY - centroid[5];
        return Math.sqrt(d0*d0 + d1*d1 + d2*d2 + d3*d3 + d4*d4 + d5*d5);
    }

    private double coverageScore(double[] mix) {
        double max = 0;
        for (double v : mix) if (v > max) max = v;
        return max;
    }

    private double getF2() {
        double sens = 0.5;
        if (mc.options != null && mc.options.sensitivity() != null) {
            sens = mc.options.sensitivity().get();
        }
        double f = sens * 0.6 + 0.2;
        double f1 = f * f * f * 8.0;
        return f1 * 0.15;
    }

    private float snapToPixelGrid(float delta, double f2) {
        if (f2 <= 1e-9) return delta;
        long px = Math.round(delta / f2);
        return (float) (px * f2);
    }

    private List<Integer> strideSample(int size, int budget) {
        if (budget >= size) {
            List<Integer> all = new ArrayList<>(size);
            for (int i = 0; i < size; i++) all.add(i);
            return all;
        }
        List<Integer> out = new ArrayList<>(budget);
        double stride = (double) size / budget;
        for (int i = 0; i < budget; i++) {
            int idx = (int) (i * stride);
            if (idx < size) out.add(idx);
        }
        return out;
    }

    private static int argmax(double[] arr) {
        if (arr == null || arr.length == 0) return -1;
        int best = 0;
        for (int i = 1; i < arr.length; i++) if (arr[i] > arr[best]) best = i;
        return best;
    }

    private static float wrapDegrees(float v) {
        v %= 360.0F;
        if (v >= 180.0F) v -= 360.0F;
        if (v < -180.0F) v += 360.0F;
        return v;
    }
    private static float clampPitch(float p) { return Math.max(-90f, Math.min(90f, p)); }
    private static float clamp(float v, float a, float b) { return Math.max(a, Math.min(b, v)); }
    private static double clampD(double v, double a, double b) { return Math.max(a, Math.min(b, v)); }

    private void log(String s) {
        if (debugLog.isEnabled() && mc.player != null) {
            mc.player.displayClientMessage(Component.literal("§b[Aura] §f" + s), false);
        }
    }
    private void saveDebug(String s) {
        if (mc.player != null) {
            mc.player.displayClientMessage(Component.literal("§b[Aura] §f" + s), false);
        }
    }
    
    public static class StateContext {
        public boolean hasTarget;
        public int targetId = -1;
        public double myX, myY, myZ;
        public float  myVX, myVY, myVZ;
        public float  myYaw, myPitch;
        public float  myHealth, myFood, mySaturation, myExhaustion;
        public boolean myOnGround, mySprinting, mySneaking, mySwimming;
        public boolean myFlying, myFallFlying, myInWater, myInLava, myInWeb;
        public int    myHurtTime, mySwingTime;
        public float  myAttackCooldown, myFallDistance;
        public boolean myBlocking, myUsingItem;
        public double targetX, targetY, targetZ;
        public float  targetVX, targetVY, targetVZ;
        public float  targetYaw, targetPitch;
        public float  targetHeight, targetWidth;
        public boolean targetOnGround, targetSprinting, targetSneaking;
        public boolean targetSwimming, targetFallFlying, targetInWater;
        public float  targetHealth, targetMaxHealth;
        public int    targetHurtTime, targetDeathTime;
        public boolean targetBlocking, targetUsingItem;
        public boolean targetLookingAtMe, targetMovingTowardMe;
        public float distXZ, dist3D;
        public float wantYaw, wantPitch;
        public float errYaw, errPitch;
        public float dErrYaw, dErrPitch;
        public boolean hasLineOfSight;
        public float manualDYaw, manualDPitch, manualMagnitude;
        public int groundBlock;
        public int lightLevel;
        public boolean isDay;
        public int biomeHash;
        public long pingMs;
        public int  tickJitter;
        public long timeSinceLastHitMs;
        public long timeSinceComboStartMs;
        public int  comboPosition;
        public int  consecutiveHits, consecutiveMisses;
        public boolean selfInHurt, knockbackRecently, hurtRecently;

        public byte contextFlag;
    }

    public static class AimRecord {
        public StateContext ctx;
        public float mouseDX, mouseDY;
        public float exactYaw, exactPitch;
    }

    public static class AttackRecord {
        public StateContext ctx;
        public int  intervalFromPrevMs;
        public int  comboPosition;
        public boolean wasCrit;
        public boolean wasHit;
    }

    public static class RecoveryRecord {
        public StateContext ctx;
        public String cause;
        public int    tickStamp;
    }

    public static class ProfileDatabase {
        public List<AimRecord>      aim      = new ArrayList<>();
        public List<AttackRecord>   attacks  = new ArrayList<>();
        public List<RecoveryRecord> recovery = new ArrayList<>();

        public float[]  aimWeights;
        public int[]    aimCluster;

        public double[][] clusters;
        public double[][] markovMatrix;
        public double[]   bucketEdges; 

        public StateContext lastCtx;
        public int    reactionTicks = 3;
        public int    reactionJitterTicks = 1;
        public double meanIntervalMs = 200.0;
        public double stdIntervalMs  = 60.0;
        public double p10IntervalMs  = 120.0;
        public double p90IntervalMs  = 320.0;
        public double peakStartRatio = 0.75;
        public double peakEndRatio   = 1.25;
        public double medianSpeedYaw = 2.0, p90SpeedYaw = 22.0;
        public double medianSpeedPitch = 1.5, p90SpeedPitch = 16.0;
        public double factorHurt        = 1.35;
        public double factorKnockback   = 1.30;
        public double factorMiss        = 0.90;
        public double factorStreak      = 0.97;
        public double factorSelfAir     = 0.92;
        public double factorTargetAir   = 0.97;
        public double factorPing        = 1.15;
        public double factorComboStart  = 1.10;
        public double runningCPS = 0;
        public double runningPxY = 0, runningPxP = 0;

        private static final Path ROOT = Paths.get("config", "aura");
        private String profileName = "default";

        public void setProfile(String name) {
            this.profileName = name;
        }

        private Path fileFor() {
            return ROOT.resolve("AuraProfile_" + profileName + ".bin");
        }

        public void loadAll() {
            try { Files.createDirectories(ROOT); } catch (IOException ignored) {}
            Path f = fileFor();
            if (!Files.exists(f)) return;
            try (DataInputStream in = new DataInputStream(
                    new BufferedInputStream(Files.newInputStream(f)))) {
                AuraProfileIO.read(in, this);
            } catch (IOException ex) {
                ex.printStackTrace();
            }
        }

        public void saveAll() {
            try { Files.createDirectories(ROOT); } catch (IOException ignored) {}
            try (DataOutputStream out = new DataOutputStream(
                    new BufferedOutputStream(Files.newOutputStream(fileFor())))) {
                AuraProfileIO.write(out, this);
            } catch (IOException ex) {
                ex.printStackTrace();
            }
        }
        
        public void recomputeAll() {
            recomputeClusters();
            recomputeMarkov();
            recomputeIntervals();
            recomputeReaction();
            recomputeSpeeds();
            recomputeFactors();
            if (aimWeights == null || aimWeights.length != aim.size()) {
                aimWeights = new float[aim.size()];
                Arrays.fill(aimWeights, 1.0f);
            }
            if (aimCluster == null || aimCluster.length != aim.size()) {
                aimCluster = new int[aim.size()];
                assignClusters();
            }
        }

        private void recomputeIntervals() {
            if (attacks.isEmpty()) return;
            List<Double> list = new ArrayList<>();
            for (AttackRecord a : attacks) {
                if (a.intervalFromPrevMs > 0) list.add((double) a.intervalFromPrevMs);
            }
            if (list.isEmpty()) return;
            Collections.sort(list);
            meanIntervalMs = list.stream().mapToDouble(d -> d).average().orElse(200.0);
            p10IntervalMs = list.get(Math.max(0, (int) (list.size() * 0.10)));
            p90IntervalMs = list.get(Math.min(list.size() - 1, (int) (list.size() * 0.90)));
            double var = 0;
            for (double v : list) var += (v - meanIntervalMs) * (v - meanIntervalMs);
            stdIntervalMs = Math.sqrt(var / list.size());
        }

        private void recomputeReaction() {
            if (aim.size() < 20) return;
            List<Integer> delays = new ArrayList<>();
            for (int i = 1; i < aim.size() - 1; i++) {
                if (aim.get(i).ctx.contextFlag != 0) {
                    for (int j = 1; j <= 20 && i + j < aim.size(); j++) {
                        float mag = Math.abs(aim.get(i + j).mouseDX)
                                + Math.abs(aim.get(i + j).mouseDY);
                        if (mag > 1.0f) { delays.add(j); break; }
                    }
                }
            }
            if (delays.isEmpty()) return;
            Collections.sort(delays);
            reactionTicks = delays.get(delays.size() / 2);
            double mean = delays.stream().mapToInt(x -> x).average().orElse(3);
            double v = 0;
            for (int d : delays) v += (d - mean) * (d - mean);
            reactionJitterTicks = (int) Math.max(0, Math.round(Math.sqrt(v / delays.size())));
            reactionTicks = Math.max(1, reactionTicks);
        }

        private void recomputeSpeeds() {
            if (aim.isEmpty()) return;
            List<Double> sy = new ArrayList<>();
            List<Double> sp = new ArrayList<>();
            for (AimRecord r : aim) {
                sy.add((double) Math.abs(r.mouseDX));
                sp.add((double) Math.abs(r.mouseDY));
            }
            Collections.sort(sy); Collections.sort(sp);
            medianSpeedYaw   = sy.get(sy.size() / 2);
            medianSpeedPitch = sp.get(sp.size() / 2);
            p90SpeedYaw   = sy.get(Math.min(sy.size() - 1, (int) (sy.size() * 0.9)));
            p90SpeedPitch = sp.get(Math.min(sp.size() - 1, (int) (sp.size() * 0.9)));
        }

        private void recomputeFactors() {
            if (attacks.size() < 10) return;
            List<Double> hurt = new ArrayList<>();
            List<Double> normal = new ArrayList<>();
            List<Double> miss = new ArrayList<>();
            List<Double> streak = new ArrayList<>();
            for (AttackRecord a : attacks) {
                double iv = a.intervalFromPrevMs;
                if (iv <= 0) continue;
                if (a.ctx.selfInHurt) hurt.add(iv);
                else if (a.ctx.knockbackRecently) hurt.add(iv);
                else normal.add(iv);
                if (a.ctx.consecutiveMisses > 0) miss.add(iv);
                if (a.ctx.consecutiveHits >= 3) streak.add(iv);
            }
            double base = avg(normal);
            if (base <= 0) base = meanIntervalMs;
            if (!hurt.isEmpty())   factorHurt   = clampD(avg(hurt) / base, 1.0, 2.5);
            if (!miss.isEmpty())   factorMiss   = clampD(avg(miss) / base, 0.5, 1.5);
            if (!streak.isEmpty()) factorStreak = clampD(avg(streak) / base, 0.5, 1.5);
        }

        private void recomputeMarkov() {
            if (attacks.size() < 8) {
                markovMatrix = new double[][] {
                        {0.25, 0.35, 0.25, 0.15},
                        {0.20, 0.40, 0.25, 0.15},
                        {0.20, 0.35, 0.30, 0.15},
                        {0.15, 0.30, 0.35, 0.20}
                };
                bucketEdges = new double[]{ 0.70, 0.95, 1.25 };
                return;
            }
            double mean = Math.max(50.0, meanIntervalMs);
            int[][] mat = new int[4][4];
            int prevBucket = -1;
            for (AttackRecord a : attacks) {
                double n = a.intervalFromPrevMs / mean;
                int bucket = n < 0.70 ? 0 : n < 0.95 ? 1 : n < 1.25 ? 2 : 3;
                if (prevBucket >= 0) mat[prevBucket][bucket]++;
                prevBucket = bucket;
            }
            markovMatrix = new double[4][4];
            for (int i = 0; i < 4; i++) {
                int total = 0;
                for (int j = 0; j < 4; j++) total += mat[i][j];
                if (total == 0) {
                    for (int j = 0; j < 4; j++) markovMatrix[i][j] = 0.25;
                } else {
                    for (int j = 0; j < 4; j++) markovMatrix[i][j] = mat[i][j] / (double) total;
                }
            }
            bucketEdges = new double[]{ 0.70, 0.95, 1.25 };
        }

        private void recomputeClusters() {
            if (aim.size() < 12) {
                clusters = new double[6][6];
                for (int i = 0; i < 6; i++) {
                    double[] c = new double[6];
                    c[0] = 2.0 + i * 0.6;
                    c[1] = 0.3 + i * 0.05;
                    c[2] = 0.3;
                    c[3] = 3.0 + i * 2;
                    c[4] = 0;
                    c[5] = 0;
                    clusters[i] = c;
                }
                return;
            }
            double[][] centers = new double[6][6];
            for (int i = 0; i < 6; i++) {
                AimRecord r = aim.get(rngCluster(i, aim.size()));
                centers[i] = toVec(r.ctx);
            }
            for (int iter = 0; iter < 20; iter++) {
                double[][] sums = new double[6][6];
                int[] counts = new int[6];
                for (AimRecord r : aim) {
                    double[] v = toVec(r.ctx);
                    int best = 0;
                    double bd = Double.MAX_VALUE;
                    for (int c = 0; c < 6; c++) {
                        double d = vecDist(v, centers[c]);
                        if (d < bd) { bd = d; best = c; }
                    }
                    for (int k = 0; k < 6; k++) sums[best][k] += v[k];
                    counts[best]++;
                }
                for (int c = 0; c < 6; c++) {
                    if (counts[c] == 0) continue;
                    for (int k = 0; k < 6; k++) centers[c][k] = sums[c][k] / counts[c];
                }
            }
            clusters = centers;
        }

        private int rngCluster(int seed, int max) {
            return (int) (Math.abs((long) (seed * 2654435761L + 0x9E3779B9L) % max));
        }

        private double[] toVec(StateContext c) {
            return new double[] {
                    c.dist3D,
                    Math.hypot(c.targetVX, c.targetVZ),
                    Math.hypot(c.myVX, c.myVZ),
                    Math.hypot(c.errYaw, c.errPitch),
                    c.myVY,
                    c.targetY - c.myY
            };
        }

        private double vecDist(double[] a, double[] b) {
            double s = 0;
            for (int i = 0; i < a.length; i++) {
                double d = a[i] - b[i];
                s += d * d;
            }
            return Math.sqrt(s);
        }

        private void assignClusters() {
            if (clusters == null) return;
            for (int i = 0; i < aim.size(); i++) {
                double[] v = toVec(aim.get(i).ctx);
                int best = 0; double bd = Double.MAX_VALUE;
                for (int c = 0; c < 6; c++) {
                    double d = vecDist(v, clusters[c]);
                    if (d < bd) { bd = d; best = c; }
                }
                aimCluster[i] = best;
            }
        }

        private static double avg(List<Double> l) {
            if (l.isEmpty()) return 0;
            double s = 0;
            for (double v : l) s += v;
            return s / l.size();
        }
    }

    public static final class AuraProfileIO {
        private static final long MAGIC = 0x41555241324B3235L;
        private static final int  VERSION = 2;

        public static void write(DataOutputStream out, ProfileDatabase db) throws IOException {
            ByteArrayOutputStream hBuf = new ByteArrayOutputStream(512);
            DataOutputStream h = new DataOutputStream(hBuf);
            h.writeLong(MAGIC);
            h.writeInt(VERSION);
            h.writeInt(0);
            h.writeLong(System.currentTimeMillis());
            h.writeLong(System.currentTimeMillis());
            writeString(h, db != null ? "default" : "", 32);
            writeString(h, "unknown", 32);
            h.writeLong(db.aim.size());
            h.writeLong(db.attacks.size());
            h.writeLong(db.recovery.size());
            h.writeLong(0); h.writeLong(0);
            h.writeLong(0); h.writeLong(0);
            h.writeLong(0); h.writeLong(0);
            h.writeLong(0); h.writeLong(0);
            h.writeLong(0); h.writeLong(0);
            h.writeLong(0); h.writeLong(0);
            while (hBuf.size() < 512) h.writeByte(0);
            out.write(hBuf.toByteArray());
            out.writeInt(db.reactionTicks);
            out.writeInt(db.reactionJitterTicks);
            out.writeDouble(db.meanIntervalMs);
            out.writeDouble(db.stdIntervalMs);
            out.writeDouble(db.p10IntervalMs);
            out.writeDouble(db.p90IntervalMs);
            out.writeDouble(db.medianSpeedYaw);
            out.writeDouble(db.p90SpeedYaw);
            out.writeDouble(db.medianSpeedPitch);
            out.writeDouble(db.p90SpeedPitch);
            out.writeDouble(db.factorHurt);
            out.writeDouble(db.factorKnockback);
            out.writeDouble(db.factorMiss);
            out.writeDouble(db.factorStreak);
            out.writeDouble(db.factorSelfAir);
            out.writeDouble(db.factorTargetAir);
            out.writeDouble(db.factorPing);
            out.writeDouble(db.factorComboStart);
            out.writeDouble(db.peakStartRatio);
            out.writeDouble(db.peakEndRatio);

            out.writeInt(db.aim.size());
            for (AimRecord r : db.aim) {
                writeContext(out, r.ctx);
                out.writeFloat(r.mouseDX);
                out.writeFloat(r.mouseDY);
                out.writeFloat(r.exactYaw);
                out.writeFloat(r.exactPitch);
            }

            out.writeInt(db.attacks.size());
            for (AttackRecord r : db.attacks) {
                writeContext(out, r.ctx);
                out.writeInt(r.intervalFromPrevMs);
                out.writeInt(r.comboPosition);
                out.writeBoolean(r.wasCrit);
                out.writeBoolean(r.wasHit);
            }

            out.writeInt(db.recovery.size());
            for (RecoveryRecord r : db.recovery) {
                writeContext(out, r.ctx);
                writeString(out, r.cause == null ? "" : r.cause, 16);
                out.writeInt(r.tickStamp);
            }

            if (db.clusters == null) {
                out.writeInt(0);
            } else {
                out.writeInt(db.clusters.length);
                for (double[] c : db.clusters) {
                    out.writeInt(c.length);
                    for (double v : c) out.writeDouble(v);
                }
            }

            if (db.markovMatrix == null) out.writeInt(0);
            else {
                out.writeInt(db.markovMatrix.length);
                for (double[] row : db.markovMatrix) {
                    out.writeInt(row.length);
                    for (double v : row) out.writeDouble(v);
                }
            }
            if (db.bucketEdges == null) out.writeInt(0);
            else {
                out.writeInt(db.bucketEdges.length);
                for (double v : db.bucketEdges) out.writeDouble(v);
            }

            if (db.aimWeights == null) out.writeInt(0);
            else {
                out.writeInt(db.aimWeights.length);
                for (float v : db.aimWeights) out.writeFloat(v);
            }
            if (db.aimCluster == null) out.writeInt(0);
            else {
                out.writeInt(db.aimCluster.length);
                for (int v : db.aimCluster) out.writeInt(v);
            }

            out.writeLong(0L);
        }

        public static void read(DataInputStream in, ProfileDatabase db) throws IOException {
            byte[] header = new byte[512];
            in.readFully(header);
            DataInputStream h = new DataInputStream(new ByteArrayInputStream(header));
            long magic = h.readLong();
            if (magic != MAGIC) return;
            int version = h.readInt();
            h.readInt();
            h.readLong();
            h.readLong();
            readString(h, 32);
            readString(h, 32);
            long aimCount = h.readLong();
            long atkCount = h.readLong();
            long recCount = h.readLong();

            db.reactionTicks = in.readInt();
            db.reactionJitterTicks = in.readInt();
            db.meanIntervalMs = in.readDouble();
            db.stdIntervalMs  = in.readDouble();
            db.p10IntervalMs  = in.readDouble();
            db.p90IntervalMs  = in.readDouble();
            db.medianSpeedYaw = in.readDouble();
            db.p90SpeedYaw    = in.readDouble();
            db.medianSpeedPitch = in.readDouble();
            db.p90SpeedPitch    = in.readDouble();
            db.factorHurt = in.readDouble();
            db.factorKnockback = in.readDouble();
            db.factorMiss = in.readDouble();
            db.factorStreak = in.readDouble();
            db.factorSelfAir = in.readDouble();
            db.factorTargetAir = in.readDouble();
            db.factorPing = in.readDouble();
            db.factorComboStart = in.readDouble();
            db.peakStartRatio = in.readDouble();
            db.peakEndRatio   = in.readDouble();

            db.aim.clear();
            int aimN = in.readInt();
            for (int i = 0; i < aimN; i++) {
                AimRecord r = new AimRecord();
                r.ctx = readContext(in);
                r.mouseDX = in.readFloat();
                r.mouseDY = in.readFloat();
                r.exactYaw = in.readFloat();
                r.exactPitch = in.readFloat();
                db.aim.add(r);
            }

            db.attacks.clear();
            int atkN = in.readInt();
            for (int i = 0; i < atkN; i++) {
                AttackRecord r = new AttackRecord();
                r.ctx = readContext(in);
                r.intervalFromPrevMs = in.readInt();
                r.comboPosition = in.readInt();
                r.wasCrit = in.readBoolean();
                r.wasHit = in.readBoolean();
                db.attacks.add(r);
            }

            db.recovery.clear();
            int recN = in.readInt();
            for (int i = 0; i < recN; i++) {
                RecoveryRecord r = new RecoveryRecord();
                r.ctx = readContext(in);
                r.cause = readString(in, 16);
                r.tickStamp = in.readInt();
                db.recovery.add(r);
            }

            int cN = in.readInt();
            if (cN > 0) {
                db.clusters = new double[cN][];
                for (int i = 0; i < cN; i++) {
                    int sz = in.readInt();
                    double[] arr = new double[sz];
                    for (int k = 0; k < sz; k++) arr[k] = in.readDouble();
                    db.clusters[i] = arr;
                }
            }

            int mN = in.readInt();
            if (mN > 0) {
                db.markovMatrix = new double[mN][];
                for (int i = 0; i < mN; i++) {
                    int sz = in.readInt();
                    double[] arr = new double[sz];
                    for (int k = 0; k < sz; k++) arr[k] = in.readDouble();
                    db.markovMatrix[i] = arr;
                }
            }
            int bN = in.readInt();
            if (bN > 0) {
                db.bucketEdges = new double[bN];
                for (int i = 0; i < bN; i++) db.bucketEdges[i] = in.readDouble();
            }

            int wN = in.readInt();
            if (wN > 0) {
                db.aimWeights = new float[wN];
                for (int i = 0; i < wN; i++) db.aimWeights[i] = in.readFloat();
            }
            int clN = in.readInt();
            if (clN > 0) {
                db.aimCluster = new int[clN];
                for (int i = 0; i < clN; i++) db.aimCluster[i] = in.readInt();
            }
            in.readLong();
        }

        private static void writeContext(DataOutputStream o, StateContext c) throws IOException {
            if (c == null) { c = new StateContext(); }
            o.writeBoolean(c.hasTarget);
            o.writeInt(c.targetId);
            o.writeDouble(c.myX); o.writeDouble(c.myY); o.writeDouble(c.myZ);
            o.writeFloat(c.myVX); o.writeFloat(c.myVY); o.writeFloat(c.myVZ);
            o.writeFloat(c.myYaw); o.writeFloat(c.myPitch);
            o.writeFloat(c.myHealth); o.writeFloat(c.myFood);
            o.writeFloat(c.mySaturation); o.writeFloat(c.myExhaustion);
            o.writeBoolean(c.myOnGround); o.writeBoolean(c.mySprinting);
            o.writeBoolean(c.mySneaking); o.writeBoolean(c.mySwimming);
            o.writeBoolean(c.myFlying); o.writeBoolean(c.myFallFlying);
            o.writeBoolean(c.myInWater); o.writeBoolean(c.myInLava);
            o.writeBoolean(c.myInWeb);
            o.writeInt(c.myHurtTime); o.writeInt(c.mySwingTime);
            o.writeFloat(c.myAttackCooldown); o.writeFloat(c.myFallDistance);
            o.writeBoolean(c.myBlocking); o.writeBoolean(c.myUsingItem);

            o.writeDouble(c.targetX); o.writeDouble(c.targetY); o.writeDouble(c.targetZ);
            o.writeFloat(c.targetVX); o.writeFloat(c.targetVY); o.writeFloat(c.targetVZ);
            o.writeFloat(c.targetYaw); o.writeFloat(c.targetPitch);
            o.writeFloat(c.targetHeight); o.writeFloat(c.targetWidth);
            o.writeBoolean(c.targetOnGround); o.writeBoolean(c.targetSprinting);
            o.writeBoolean(c.targetSneaking); o.writeBoolean(c.targetSwimming);
            o.writeBoolean(c.targetFallFlying); o.writeBoolean(c.targetInWater);
            o.writeFloat(c.targetHealth); o.writeFloat(c.targetMaxHealth);
            o.writeInt(c.targetHurtTime); o.writeInt(c.targetDeathTime);
            o.writeBoolean(c.targetBlocking); o.writeBoolean(c.targetUsingItem);
            o.writeBoolean(c.targetLookingAtMe); o.writeBoolean(c.targetMovingTowardMe);

            o.writeFloat(c.distXZ); o.writeFloat(c.dist3D);
            o.writeFloat(c.wantYaw); o.writeFloat(c.wantPitch);
            o.writeFloat(c.errYaw); o.writeFloat(c.errPitch);
            o.writeFloat(c.dErrYaw); o.writeFloat(c.dErrPitch);
            o.writeBoolean(c.hasLineOfSight);

            o.writeFloat(c.manualDYaw); o.writeFloat(c.manualDPitch);
            o.writeFloat(c.manualMagnitude);

            o.writeInt(c.groundBlock); o.writeInt(c.lightLevel);
            o.writeBoolean(c.isDay); o.writeInt(c.biomeHash);

            o.writeLong(c.pingMs); o.writeInt(c.tickJitter);

            o.writeLong(c.timeSinceLastHitMs); o.writeLong(c.timeSinceComboStartMs);
            o.writeInt(c.comboPosition); o.writeInt(c.consecutiveHits);
            o.writeInt(c.consecutiveMisses);
            o.writeBoolean(c.selfInHurt); o.writeBoolean(c.knockbackRecently);
            o.writeBoolean(c.hurtRecently);

            o.writeByte(c.contextFlag);
        }

        private static StateContext readContext(DataInputStream i) throws IOException {
            StateContext c = new StateContext();
            c.hasTarget = i.readBoolean();
            c.targetId = i.readInt();
            c.myX = i.readDouble(); c.myY = i.readDouble(); c.myZ = i.readDouble();
            c.myVX = i.readFloat(); c.myVY = i.readFloat(); c.myVZ = i.readFloat();
            c.myYaw = i.readFloat(); c.myPitch = i.readFloat();
            c.myHealth = i.readFloat(); c.myFood = i.readFloat();
            c.mySaturation = i.readFloat(); c.myExhaustion = i.readFloat();
            c.myOnGround = i.readBoolean(); c.mySprinting = i.readBoolean();
            c.mySneaking = i.readBoolean(); c.mySwimming = i.readBoolean();
            c.myFlying = i.readBoolean(); c.myFallFlying = i.readBoolean();
            c.myInWater = i.readBoolean(); c.myInLava = i.readBoolean();
            c.myInWeb = i.readBoolean();
            c.myHurtTime = i.readInt(); c.mySwingTime = i.readInt();
            c.myAttackCooldown = i.readFloat(); c.myFallDistance = i.readFloat();
            c.myBlocking = i.readBoolean(); c.myUsingItem = i.readBoolean();

            c.targetX = i.readDouble(); c.targetY = i.readDouble(); c.targetZ = i.readDouble();
            c.targetVX = i.readFloat(); c.targetVY = i.readFloat(); c.targetVZ = i.readFloat();
            c.targetYaw = i.readFloat(); c.targetPitch = i.readFloat();
            c.targetHeight = i.readFloat(); c.targetWidth = i.readFloat();
            c.targetOnGround = i.readBoolean(); c.targetSprinting = i.readBoolean();
            c.targetSneaking = i.readBoolean(); c.targetSwimming = i.readBoolean();
            c.targetFallFlying = i.readBoolean(); c.targetInWater = i.readBoolean();
            c.targetHealth = i.readFloat(); c.targetMaxHealth = i.readFloat();
            c.targetHurtTime = i.readInt(); c.targetDeathTime = i.readInt();
            c.targetBlocking = i.readBoolean(); c.targetUsingItem = i.readBoolean();
            c.targetLookingAtMe = i.readBoolean(); c.targetMovingTowardMe = i.readBoolean();

            c.distXZ = i.readFloat(); c.dist3D = i.readFloat();
            c.wantYaw = i.readFloat(); c.wantPitch = i.readFloat();
            c.errYaw = i.readFloat(); c.errPitch = i.readFloat();
            c.dErrYaw = i.readFloat(); c.dErrPitch = i.readFloat();
            c.hasLineOfSight = i.readBoolean();

            c.manualDYaw = i.readFloat(); c.manualDPitch = i.readFloat();
            c.manualMagnitude = i.readFloat();

            c.groundBlock = i.readInt(); c.lightLevel = i.readInt();
            c.isDay = i.readBoolean(); c.biomeHash = i.readInt();

            c.pingMs = i.readLong(); c.tickJitter = i.readInt();

            c.timeSinceLastHitMs = i.readLong(); c.timeSinceComboStartMs = i.readLong();
            c.comboPosition = i.readInt(); c.consecutiveHits = i.readInt();
            c.consecutiveMisses = i.readInt();
            c.selfInHurt = i.readBoolean(); c.knockbackRecently = i.readBoolean();
            c.hurtRecently = i.readBoolean();

            c.contextFlag = i.readByte();
            return c;
        }

        private static void writeString(DataOutputStream o, String s, int len) throws IOException {
            byte[] b = s.getBytes(java.nio.charset.StandardCharsets.UTF_8);
            byte[] out = new byte[len];
            System.arraycopy(b, 0, out, 0, Math.min(b.length, len));
            o.write(out);
        }
        private static String readString(DataInputStream i, int len) throws IOException {
            byte[] b = new byte[len];
            i.readFully(b);
            int end = 0;
            while (end < len && b[end] != 0) end++;
            return new String(b, 0, end, java.nio.charset.StandardCharsets.UTF_8);
        }
    }
    
    public static final class SimServer {
        private static final AtomicBoolean running = new AtomicBoolean(false);
        private static int bots = 0;
        private static String mode = "Mixed";

        public static void start(int count, String m) {
            running.set(true);
            bots = count;
            mode = m;
        }
        public static void stop() {
            running.set(false);
        }
        public static boolean isRunning() { return running.get(); }
    }

    public boolean isRecording() { return recording; }
    public ProfileDatabase getDatabase() { return db; }
}