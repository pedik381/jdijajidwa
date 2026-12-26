package betelgeise.hack.module.modules;

import com.google.common.eventbus.Subscribe;
import betelgeise.hack.event.EventUpdate;
import betelgeise.hack.event.PacketReceiveEvent;
import betelgeise.hack.event.PacketSendEvent;
import betelgeise.hack.module.Category;
import betelgeise.hack.module.Module;
import betelgeise.hack.settings.impl.BooleanSetting;
import betelgeise.hack.settings.impl.ModeSetting;
import betelgeise.hack.settings.impl.NumberSetting;
import betelgeise.hack.utils.RotationUtils;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ServerboundPongPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ServerboundChatPacket;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

public class KillAura extends Module {

    private final ModeSetting rotationMode = new ModeSetting("Mode", "Record", "Record", "Replay");
    private final ModeSetting pvpMode = new ModeSetting("PvP", "1.8", "1.8", "1.9");

    private final NumberSetting range = new NumberSetting("Range", 20.0, 40.0, 2.5, 0.01);
    private final NumberSetting hitReach = new NumberSetting("Hit Reach", 2.95, 2.98, 2.5, 0.01);
    private final NumberSetting attackCooldown = new NumberSetting("Attack Cooldown", 1.0, 1.0, 0.9, 0.001);
    private final NumberSetting critFallDist = new NumberSetting("Crit Fall Speed", 0.10, 0.5, 0.05, 0.01);
    private final NumberSetting critWaitMax = new NumberSetting("Crit Wait", 12.0, 20.0, 0.0, 1.0);
    private final BooleanSetting autoJumpCrit = new BooleanSetting("Auto Jump", true);
    private final NumberSetting jumpChance = new NumberSetting("Jump Chance", 0.85, 0.95, 0.5, 0.05);
    private final BooleanSetting forceCritHold = new BooleanSetting("Force Crit On Jump", true);
    private final BooleanSetting ignoreFakeNpc = new BooleanSetting("Ignore NPC", true);
    private final NumberSetting microDelayPct = new NumberSetting("Micro Delay %", 0.05, 0.2, 0.0, 0.01);
    private final BooleanSetting debugChat = new BooleanSetting("Debug Chat", false);
    private final BooleanSetting rotationEnabled = new BooleanSetting("Rotation", true);
    private final BooleanSetting autoSprintReset = new BooleanSetting("Auto Sprint Reset", true);
    private final BooleanSetting grimBypass = new BooleanSetting("Grim Bypass", true);
    private final BooleanSetting intaveBypass = new BooleanSetting("Intave Bypass", true);
    private final NumberSetting intaveAttackRange = new NumberSetting("Intave Range", 2.85, 2.95, 2.5, 0.01);
    private final NumberSetting targetSwitchDelay = new NumberSetting("Target Delay", 2.0, 5.0, 0.0, 1.0);
    private final NumberSetting cpsTarget = new NumberSetting("CPS Target", 22.0, 50.0, 6.0, 0.5);
    private final NumberSetting cpsVariance = new NumberSetting("CPS Variance", 0.12, 0.3, 0.02, 0.01);
    private final BooleanSetting cpsSkew = new BooleanSetting("CPS Skew", true);
    private final BooleanSetting cpsBurst = new BooleanSetting("CPS Burst", true);
    private final NumberSetting cpsBurstChance = new NumberSetting("Burst Chance", 0.07, 0.2, 0.0, 0.01);
    private final BooleanSetting polarBypass = new BooleanSetting("Polar Bypass", false);
    private final NumberSetting packetDelayTicks = new NumberSetting("Packet Delay", 2.0, 6.0, 0.0, 1.0);
    private final NumberSetting packetDuplicateChance = new NumberSetting("Packet Dup %", 0.15, 0.5, 0.0, 0.05);
    private final NumberSetting maxBufferedPackets = new NumberSetting("Max Buffer", 64.0, 200.0, 16.0, 4.0);

    public static final Random rng = new Random();
    private final Map<UUID, Long> entityFirstSeen = new HashMap<>();
    private int botsSkipped = 0;

    private Entity currentTarget = null;
    private Entity lockedTarget = null;
    private Entity lastTargetRef = null;
    private int hitTicks = 0;
    private int attackMicroDelay = 0;
    private int critWait = 0;
    private int jumpCooldown = 0;
    private int critStreak = 0;
    private boolean autoJumpHeld = false;
    private float critFallJitter = 0f;
    private int jumpPreDelay = 0;
    private long lastAttackTimeMs = 0L;
    private int sprintResetTicks = 0;

    private float lastYaw = 0f, lastPitch = 0f;
    private boolean hasLastRotation = false;

    private float lastDeltaYaw = 0f, lastDeltaPitch = 0f;
    private boolean overshotRecently = false;
    private long lastTargetSwitchTime = 0L;
    private float currentAimHeight = 0.75f;
    private int aimHeightChangeCooldown = 0;
    private int idleRotationTicks = 0;

    private final List<AimRecord> records = new ArrayList<>();
    private final AimProfile profile = new AimProfile();
    private final AimML ml = new AimML();
    private boolean profileDirty = true;

    private long lastClickTimeMs = 0L;
    private int clicksThisSecond = 0;
    private long secondWindowStart = 0L;
    private int burstTicks = 0;

    private final List<BufferedPacket> bufferedPackets = new ArrayList<>();
    private boolean flushingPacket = false;

    private static class BufferedPacket {
        final Packet<?> packet;
        int remaining;
        BufferedPacket(Packet<?> p, int r) { this.packet = p; this.remaining = r; }
    }

    private static class AimRecord {
        final float dYaw, dPitch;
        final float aimX, aimZ;
        final float aimHeightRatio;
        final boolean w, a, s, d, jump, sneak, sprint, onGround, sprintingKey;
        final float attackStrength;
        final boolean critReady;
        final double distance;
        final boolean targetSwitched;
        final boolean validAim;
        final boolean targetInAir;
        final boolean targetSprinting;
        final boolean targetSneaking;
        AimRecord(float dYaw, float dPitch, float aimX, float aimZ, float aimHeightRatio,
                  boolean w, boolean a, boolean s, boolean d, boolean jump, boolean sneak,
                  boolean sprint, boolean onGround, boolean sprintingKey, float attackStrength,
                  boolean critReady, double distance, boolean targetSwitched, boolean validAim,
                  boolean targetInAir, boolean targetSprinting, boolean targetSneaking) {
            this.dYaw = dYaw; this.dPitch = dPitch;
            this.aimX = aimX; this.aimZ = aimZ; this.aimHeightRatio = aimHeightRatio;
            this.w = w; this.a = a; this.s = s; this.d = d;
            this.jump = jump; this.sneak = sneak; this.sprint = sprint;
            this.onGround = onGround; this.sprintingKey = sprintingKey;
            this.attackStrength = attackStrength; this.critReady = critReady;
            this.distance = distance; this.targetSwitched = targetSwitched;
            this.validAim = validAim;
            this.targetInAir = targetInAir;
            this.targetSprinting = targetSprinting;
            this.targetSneaking = targetSneaking;
        }
    }

    private static class AimProfile {
        float meanSpeed = 5.0f;
        float stdSpeed = 2.0f;
        float medianSpeed = 4.0f;
        float jitterAmt = 0.15f;
        float bezierAmt = 0.05f;
        float maxAccel = 6.0f;
        float saccadeRatio = 0.15f;
        float smallAngleSpeed = 2.0f;
        float largeAngleSpeed = 10.0f;
        float contextW = 1.0f;
        float contextSprint = 1.0f;
        float contextJump = 1.0f;
        float contextGround = 1.0f;
        float contextAir = 1.0f;
        float contextTargetSprint = 1.0f;
        float contextTargetSneak = 1.0f;
        float meanAimX = 0.0f;
        float meanAimZ = 0.0f;
        float stdAimX = 0.05f;
        float stdAimZ = 0.05f;
        float meanAimHeight = 0.75f;
        float stdAimHeight = 0.1f;
        float overshootProb = 0.1f;
        float overshootAmount = 0.1f;
        int sampleCount = 0;
        int airSampleCount = 0;
        int targetSprintSampleCount = 0;
    }

    private static class AimML {
        private static class Gene {
            float speedMult = 1.0f;
            float jitterMult = 1.0f;
            float bezierMult = 1.0f;
            float overshootMult = 1.0f;
            float aimHeightOffset = 0.0f;
            float aimXOffset = 0.0f;
            float aimZOffset = 0.0f;
        }

        private final List<Gene> genes = new ArrayList<>();
        private int currentGeneIndex = 0;

        void ingest(AimProfile profile) {
            if (genes.size() < 16) {
                Gene g = new Gene();
                genes.add(g);
            } else {
                Gene g = genes.get(rng.nextInt(genes.size()));
                float rate = 0.05f;
                g.speedMult *= 0.98f + rng.nextFloat() * 0.04f;
                g.jitterMult *= 0.95f + rng.nextFloat() * 0.1f;
                g.bezierMult *= 0.95f + rng.nextFloat() * 0.1f;
                g.overshootMult *= 0.95f + rng.nextFloat() * 0.1f;
                g.aimHeightOffset += (rng.nextFloat() - 0.5f) * rate * 0.05f;
                g.aimXOffset += (rng.nextFloat() - 0.5f) * rate * 0.05f;
                g.aimZOffset += (rng.nextFloat() - 0.5f) * rate * 0.05f;
            }
        }

        Gene nextGene(float mutationStrength) {
            if (genes.isEmpty()) {
                Gene g = new Gene();
                genes.add(g);
                return g;
            }
            currentGeneIndex = (currentGeneIndex + 1) % genes.size();
            Gene parent = genes.get(currentGeneIndex);
            Gene child = new Gene();
            child.speedMult = clamp(parent.speedMult * (1f + (rng.nextFloat() - 0.5f) * 2f * mutationStrength), 0.7f, 1.3f);
            child.jitterMult = clamp(parent.jitterMult * (1f + (rng.nextFloat() - 0.5f) * 2f * mutationStrength), 0.5f, 1.5f);
            child.bezierMult = clamp(parent.bezierMult * (1f + (rng.nextFloat() - 0.5f) * 2f * mutationStrength), 0.5f, 1.5f);
            child.overshootMult = clamp(parent.overshootMult * (1f + (rng.nextFloat() - 0.5f) * 2f * mutationStrength), 0.5f, 1.5f);
            child.aimHeightOffset = clamp(parent.aimHeightOffset + (rng.nextFloat() - 0.5f) * mutationStrength * 0.1f, -0.3f, 0.3f);
            child.aimXOffset = clamp(parent.aimXOffset + (rng.nextFloat() - 0.5f) * mutationStrength * 0.05f, -0.15f, 0.15f);
            child.aimZOffset = clamp(parent.aimZOffset + (rng.nextFloat() - 0.5f) * mutationStrength * 0.05f, -0.15f, 0.15f);
            return child;
        }

        private static float clamp(float v, float lo, float hi) {
            return v < lo ? lo : (v > hi ? hi : v);
        }
    }

    public KillAura() {
        super("KillAura", Category.FIGHT);
        addSettings(rotationMode, pvpMode, range, hitReach, attackCooldown, critFallDist, critWaitMax,
                autoJumpCrit, jumpChance, forceCritHold, ignoreFakeNpc,
                microDelayPct, debugChat, rotationEnabled, autoSprintReset,
                grimBypass, intaveBypass, intaveAttackRange,
                targetSwitchDelay,
                cpsTarget, cpsVariance, cpsSkew, cpsBurst, cpsBurstChance,
                polarBypass, packetDelayTicks, packetDuplicateChance, maxBufferedPackets);
    }

    @Subscribe
    public void onUpdate(EventUpdate e) {
        if (mc.player == null || mc.level == null) return;
        if (e.getStage() == EventUpdate.Stage.PRE) handlePre(e);
        else if (e.getStage() == EventUpdate.Stage.POST) handlePost();
    }

    @Subscribe
    public void onPacketSend(PacketSendEvent event) {
        if (mc.player == null || mc.getConnection() == null) return;
        if (flushingPacket) return;
        if (!polarBypass.isEnabled()) return;
        Packet<?> packet = event.getPacket();
    }

    @Subscribe
    public void onPacketReceive(PacketReceiveEvent event) {
        if (mc.player == null) return;
        if (!polarBypass.isEnabled()) return;
        Packet<?> packet = event.getPacket();
        if (packet instanceof ClientboundSetEntityMotionPacket velocityPacket) {
            if (velocityPacket.getId() == mc.player.getId()) {
                event.setCancelled(true);
            }
        }
        if (packet instanceof ClientboundPlayerPositionPacket) {
        }
    }

    private boolean shouldBufferPacket(Packet<?> packet) {
        if (packet instanceof ServerboundPlayerActionPacket) return true;
        if (packet instanceof ServerboundUseItemPacket) return true;
        return false;
    }

    private void flushBufferedPackets() {
        if (mc.getConnection() == null || bufferedPackets.isEmpty()) return;
        Iterator<BufferedPacket> it = bufferedPackets.iterator();
        while (it.hasNext()) {
            BufferedPacket bp = it.next();
            if (bp.remaining <= 0) {
                flushingPacket = true;
                try {
                    mc.getConnection().send(bp.packet);
                    if (rng.nextFloat() < packetDuplicateChance.getValue()) {
                        try { mc.getConnection().send(bp.packet); } catch (Throwable ignored) {}
                    }
                } catch (Throwable ignored) {
                } finally {
                    flushingPacket = false;
                }
                it.remove();
            } else {
                bp.remaining--;
            }
        }
    }

    private void handlePre(EventUpdate e) {
        if (autoJumpHeld && mc.options.keyJump.isDown()) {
            mc.options.keyJump.setDown(false);
            autoJumpHeld = false;
        }
        if (jumpCooldown > 0) jumpCooldown--;
        if (attackMicroDelay > 0) attackMicroDelay--;
        if (hitTicks > 0) hitTicks--;
        if (sprintResetTicks > 0) sprintResetTicks--;
        if (burstTicks > 0) burstTicks--;

        flushBufferedPackets();

        currentTarget = findTarget();

        if (rotationMode.is("Record")) {
            recordHumanAim();
        } else if (rotationMode.is("Replay")) {
            if (currentTarget != null && rotationEnabled.isEnabled() && mc.screen == null) {
                if (profileDirty || profile.sampleCount == 0) {
                    computeProfile();
                    profileDirty = false;
                }
                applyReplayRotation(currentTarget, e);
            } else {
                syncRotationFromPlayer();
                idleRotationTicks++;
            }
        }

        if (debugChat.isEnabled() && System.currentTimeMillis() - lastAttackTimeMs > 2000L) {
            sendDebug(currentTarget);
        }
    }

    private void syncRotationFromPlayer() {
        lastYaw = mc.player.getYRot();
        lastPitch = mc.player.getXRot();
        lastDeltaYaw = 0f;
        lastDeltaPitch = 0f;
        hasLastRotation = true;
    }

    private void recordHumanAim() {
        float yaw = mc.player.getYRot();
        float pitch = mc.player.getXRot();
        if (hasLastRotation) {
            float dYaw = Mth.wrapDegrees(yaw - lastYaw);
            float dPitch = pitch - lastPitch;
            float mag = (float) Math.sqrt(dYaw * dYaw + dPitch * dPitch);
            if (mag > 0.05f && mag < 30f) {
                float aimX = 0f, aimZ = 0f, aimHeightRatio = currentAimHeight;
                boolean validAim = false;
                boolean targetInAir = false;
                boolean targetSprinting = false;
                boolean targetSneaking = false;
                if (currentTarget != null) {
                    targetInAir = !currentTarget.onGround();
                    targetSprinting = currentTarget.isSprinting();
                    targetSneaking = currentTarget.isShiftKeyDown();
                    AABB bb = currentTarget.getBoundingBox();
                    Vec3 eye = mc.player.getEyePosition();
                    Vec3 look = RotationUtils.getVectorFromRotation(yaw, pitch);
                    var clip = bb.clip(eye, eye.add(look.scale(range.getValue())));
                    if (clip.isPresent()) {
                        Vec3 hit = clip.get();
                        float boxCenterX = (float) ((bb.minX + bb.maxX) * 0.5);
                        float boxCenterZ = (float) ((bb.minZ + bb.maxZ) * 0.5);
                        float width = (float) (bb.maxX - bb.minX);
                        float depth = (float) (bb.maxZ - bb.minZ);
                        if (width > 0.001f && depth > 0.001f) {
                            aimX = (float) (hit.x - boxCenterX) / width;
                            aimZ = (float) (hit.z - boxCenterZ) / depth;
                            aimHeightRatio = (float) ((hit.y - bb.minY) / bb.getYsize());
                            validAim = true;
                        }
                    }
                }
                records.add(new AimRecord(
                        dYaw, dPitch, aimX, aimZ, aimHeightRatio,
                        mc.options.keyUp.isDown(), mc.options.keyLeft.isDown(),
                        mc.options.keyDown.isDown(), mc.options.keyRight.isDown(),
                        mc.options.keyJump.isDown(), mc.options.keyShift.isDown(),
                        mc.options.keySprint.isDown(), mc.player.onGround(),
                        mc.player.isSprinting(), mc.player.getAttackStrengthScale(0.5f),
                        critReady(), currentTarget != null ? mc.player.distanceTo(currentTarget) : 0,
                        currentTarget != lastTargetRef, validAim,
                        targetInAir, targetSprinting, targetSneaking
                ));
                if (records.size() > 4000) records.remove(0);
                profileDirty = true;
            }
        }
        lastYaw = yaw;
        lastPitch = pitch;
        hasLastRotation = true;
    }

    private void computeProfile() {
        if (records.size() < 20) {
            profile.sampleCount = 0;
            return;
        }
        int n = records.size();
        float[] mags = new float[n];
        float sum = 0f;
        int smallCount = 0, largeCount = 0;
        float smallSum = 0f, largeSum = 0f;
        float wSum = 0f, wSpeed = 0f;
        float sprintSum = 0f, sprintSpeed = 0f;
        float jumpSum = 0f, jumpSpeed = 0f;
        float groundSum = 0f, groundSpeed = 0f;
        float airSum = 0f, airSpeed = 0f;
        float tSprintSum = 0f, tSprintSpeed = 0f;
        float tSneakSum = 0f, tSneakSpeed = 0f;
        float aimXSum = 0f, aimZSum = 0f, aimHeightSum = 0f;
        int aimCount = 0;

        for (int i = 0; i < n; i++) {
            AimRecord r = records.get(i);
            float m = (float) Math.sqrt(r.dYaw * r.dYaw + r.dPitch * r.dPitch);
            mags[i] = m;
            sum += m;
            if (m < 3f) { smallSum += m; smallCount++; }
            else if (m > 8f) { largeSum += m; largeCount++; }
            if (r.w) { wSum += m; wSpeed++; }
            if (r.sprint || r.sprintingKey) { sprintSum += m; sprintSpeed++; }
            if (r.jump) { jumpSum += m; jumpSpeed++; }
            if (r.onGround) { groundSum += m; groundSpeed++; }
            if (r.targetInAir) { airSum += m; airSpeed++; }
            if (r.targetSprinting) { tSprintSum += m; tSprintSpeed++; }
            if (r.targetSneaking) { tSneakSum += m; tSneakSpeed++; }
            if (r.validAim) {
                aimXSum += r.aimX; aimZSum += r.aimZ; aimHeightSum += r.aimHeightRatio;
                aimCount++;
            }
        }
        profile.meanSpeed = sum / n;
        profile.smallAngleSpeed = smallCount > 0 ? smallSum / smallCount : profile.meanSpeed * 0.5f;
        profile.largeAngleSpeed = largeCount > 0 ? largeSum / largeCount : profile.meanSpeed * 1.8f;
        profile.contextW = wSpeed > 0 ? wSum / wSpeed / Math.max(0.01f, profile.meanSpeed) : 1f;
        profile.contextSprint = sprintSpeed > 0 ? sprintSum / sprintSpeed / Math.max(0.01f, profile.meanSpeed) : 1f;
        profile.contextJump = jumpSpeed > 0 ? jumpSum / jumpSpeed / Math.max(0.01f, profile.meanSpeed) : 1f;
        profile.contextGround = groundSpeed > 0 ? groundSum / groundSpeed / Math.max(0.01f, profile.meanSpeed) : 1f;
        profile.contextAir = airSpeed > 0 ? airSum / airSpeed / Math.max(0.01f, profile.meanSpeed) : 1f;
        profile.contextTargetSprint = tSprintSpeed > 0 ? tSprintSum / tSprintSpeed / Math.max(0.01f, profile.meanSpeed) : 1f;
        profile.contextTargetSneak = tSneakSpeed > 0 ? tSneakSum / tSneakSpeed / Math.max(0.01f, profile.meanSpeed) : 1f;

        profile.contextW = clamp(profile.contextW, 0.5f, 1.5f);
        profile.contextSprint = clamp(profile.contextSprint, 0.5f, 1.5f);
        profile.contextJump = clamp(profile.contextJump, 0.5f, 1.5f);
        profile.contextGround = clamp(profile.contextGround, 0.5f, 1.5f);
        profile.contextAir = clamp(profile.contextAir, 0.5f, 1.5f);
        profile.contextTargetSprint = clamp(profile.contextTargetSprint, 0.5f, 1.5f);
        profile.contextTargetSneak = clamp(profile.contextTargetSneak, 0.5f, 1.5f);

        if (aimCount > 0) {
            profile.meanAimX = aimXSum / aimCount;
            profile.meanAimZ = aimZSum / aimCount;
            profile.meanAimHeight = aimHeightSum / aimCount;
            profile.meanAimX = clamp(profile.meanAimX, -0.5f, 0.5f);
            profile.meanAimZ = clamp(profile.meanAimZ, -0.5f, 0.5f);
            profile.meanAimHeight = clamp(profile.meanAimHeight, 0.3f, 0.95f);
        }

        float varSum = 0f;
        for (float m : mags) { float d = m - profile.meanSpeed; varSum += d * d; }
        profile.stdSpeed = (float) Math.sqrt(varSum / n);

        float[] sorted = mags.clone();
        java.util.Arrays.sort(sorted);
        profile.medianSpeed = sorted[n / 2];

        float jitterSum = 0f;
        for (int i = 1; i < n - 1; i++) {
            AimRecord prev = records.get(i - 1);
            AimRecord cur = records.get(i);
            AimRecord next = records.get(i + 1);
            float sYaw = (prev.dYaw + cur.dYaw + next.dYaw) / 3f;
            float sPitch = (prev.dPitch + cur.dPitch + next.dPitch) / 3f;
            float rYaw = cur.dYaw - sYaw;
            float rPitch = cur.dPitch - sPitch;
            jitterSum += rYaw * rYaw + rPitch * rPitch;
        }
        profile.jitterAmt = clamp((float) Math.sqrt(jitterSum / Math.max(1, n - 2)), 0.02f, 0.8f);

        float perpSum = 0f;
        int perpCount = 0;
        for (int i = 1; i < n - 1; i++) {
            AimRecord prev = records.get(i - 1);
            AimRecord cur = records.get(i);
            AimRecord next = records.get(i + 1);
            float chYaw = next.dYaw - prev.dYaw;
            float chPitch = next.dPitch - prev.dPitch;
            float chLen = (float) Math.sqrt(chYaw * chYaw + chPitch * chPitch);
            if (chLen > 0.15f) {
                float nx = -chPitch / chLen;
                float ny = chYaw / chLen;
                float perp = Math.abs(cur.dYaw * nx + cur.dPitch * ny);
                perpSum += perp;
                perpCount++;
            }
        }
        profile.bezierAmt = clamp(perpCount > 0 ? perpSum / perpCount : 0f, 0.0f, 0.5f);

        float maxA = 0f;
        for (int i = 1; i < n; i++) {
            AimRecord prev = records.get(i - 1);
            AimRecord cur = records.get(i);
            float aYaw = cur.dYaw - prev.dYaw;
            float aPitch = cur.dPitch - prev.dPitch;
            float a = (float) Math.sqrt(aYaw * aYaw + aPitch * aPitch);
            if (a > maxA) maxA = a;
        }
        profile.maxAccel = clamp(maxA > 0.1f ? maxA : 4.0f, 1.0f, 15.0f);

        int sac = 0;
        float sacThr = profile.meanSpeed * 2f;
        for (float m : mags) if (m > sacThr) sac++;
        profile.saccadeRatio = clamp((float) sac / n, 0f, 0.6f);

        int overCount = 0;
        for (int i = 1; i < n - 1; i++) {
            AimRecord prev = records.get(i - 1);
            AimRecord cur = records.get(i);
            AimRecord next = records.get(i + 1);
            float expected = (prev.dYaw + next.dYaw) * 0.5f;
            if (Math.abs(cur.dYaw) > Math.abs(expected) * 1.2f && Math.abs(cur.dYaw) > 1.0f) overCount++;
        }
        profile.overshootProb = n > 2 ? clamp((float) overCount / (n - 2), 0f, 0.5f) : 0.1f;
        profile.overshootAmount = profile.overshootProb * 0.25f;

        if (aimCount > 1) {
            float xVar = 0f, zVar = 0f, hVar = 0f;
            for (AimRecord r : records) {
                if (r.validAim) {
                    float dx = r.aimX - profile.meanAimX;
                    float dz = r.aimZ - profile.meanAimZ;
                    float dh = r.aimHeightRatio - profile.meanAimHeight;
                    xVar += dx * dx; zVar += dz * dz; hVar += dh * dh;
                }
            }
            profile.stdAimX = clamp((float) Math.sqrt(xVar / aimCount), 0.01f, 0.3f);
            profile.stdAimZ = clamp((float) Math.sqrt(zVar / aimCount), 0.01f, 0.3f);
            profile.stdAimHeight = clamp((float) Math.sqrt(hVar / aimCount), 0.02f, 0.3f);
        }

        profile.sampleCount = n;
        profile.airSampleCount = (int) airSpeed;
        profile.targetSprintSampleCount = (int) tSprintSpeed;
        ml.ingest(profile);
    }

    private static float clamp(float v, float lo, float hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    private void applyReplayRotation(Entity target, EventUpdate e) {
        if (!hasLastRotation) syncRotationFromPlayer();

        if (aimHeightChangeCooldown > 0) {
            aimHeightChangeCooldown--;
        } else {
            currentAimHeight = profile.meanAimHeight + (rng.nextFloat() - 0.5f) * 2f * profile.stdAimHeight;
            currentAimHeight = Mth.clamp(currentAimHeight, 0.4f, 0.95f);
            aimHeightChangeCooldown = 100 + rng.nextInt(200);
        }

        AimML.Gene gene = ml.nextGene(0.05f);

        boolean targetInAir = !target.onGround();
        boolean targetSprinting = target.isSprinting();
        boolean targetSneaking = target.isShiftKeyDown();

        AABB bb = target.getBoundingBox();
        double width = bb.maxX - bb.minX;
        double depth = bb.maxZ - bb.minZ;
        double height = bb.getYsize();
        double boxCenterX = (bb.minX + bb.maxX) * 0.5;
        double boxCenterZ = (bb.minZ + bb.maxZ) * 0.5;

        double centerX, centerY, centerZ;
        if (targetInAir) {
            centerX = boxCenterX;
            centerZ = boxCenterZ;
            centerY = bb.minY + height * 0.5;
        } else {
            double offsetX = (profile.meanAimX + gene.aimXOffset) * width;
            double offsetZ = (profile.meanAimZ + gene.aimZOffset) * depth;
            offsetX += rng.nextGaussian() * profile.stdAimX * width * 0.5;
            offsetZ += rng.nextGaussian() * profile.stdAimZ * depth * 0.5;
            centerX = boxCenterX + offsetX;
            centerZ = boxCenterZ + offsetZ;
            centerY = bb.minY + height * Mth.clamp(currentAimHeight + gene.aimHeightOffset, 0.3f, 0.98f);
        }

        Vec3 aimPoint = new Vec3(centerX, centerY, centerZ);
        Vec3 eye = mc.player.getEyePosition();
        double diffX = aimPoint.x - eye.x;
        double diffY = aimPoint.y - eye.y;
        double diffZ = aimPoint.z - eye.z;
        double diffXZ = Math.sqrt(diffX * diffX + diffZ * diffZ);

        float idealYaw = (float) (Math.toDegrees(Math.atan2(diffZ, diffX)) - 90.0);
        float idealPitch = (float) (-Math.toDegrees(Math.atan2(diffY, diffXZ)));
        idealPitch = Mth.clamp(idealPitch, -89.95f, 89.95f);

        float deltaYaw = Mth.wrapDegrees(idealYaw - lastYaw);
        float deltaPitch = idealPitch - lastPitch;
        float angleDist = (float) Math.sqrt(deltaYaw * deltaYaw + deltaPitch * deltaPitch);

        if (angleDist < 0.02f) return;

        float baseSpeed;
        if (angleDist < 4f) baseSpeed = profile.smallAngleSpeed;
        else if (angleDist > 20f) baseSpeed = profile.largeAngleSpeed;
        else {
            float t = (angleDist - 4f) / 16f;
            baseSpeed = profile.smallAngleSpeed + (profile.largeAngleSpeed - profile.smallAngleSpeed) * t;
        }

        float contextMult = 1f;
        if (mc.options.keyUp.isDown()) contextMult *= profile.contextW;
        if (mc.player.isSprinting() || mc.options.keySprint.isDown()) contextMult *= profile.contextSprint;
        if (mc.options.keyJump.isDown()) contextMult *= profile.contextJump;
        if (mc.player.onGround()) contextMult *= profile.contextGround;
        if (targetInAir) contextMult *= profile.contextAir;
        if (targetSprinting) contextMult *= profile.contextTargetSprint;
        if (targetSneaking) contextMult *= profile.contextTargetSneak;
        baseSpeed *= contextMult * gene.speedMult;

        float speedVar = 0.9f + rng.nextFloat() * 0.2f;
        float maxDelta = Math.min(baseSpeed * speedVar, 20f);
        deltaYaw = Mth.clamp(deltaYaw, -maxDelta, maxDelta);
        deltaPitch = Mth.clamp(deltaPitch, -maxDelta, maxDelta);

        if (profile.maxAccel > 0.1f) {
            deltaYaw = clampAccel(deltaYaw, lastDeltaYaw, profile.maxAccel);
            deltaPitch = clampAccel(deltaPitch, lastDeltaPitch, profile.maxAccel);
        }

        if (angleDist > 3f && profile.bezierAmt > 0.02f) {
            float curve = profile.bezierAmt * 0.12f * gene.bezierMult;
            float perpYaw = -deltaPitch * curve;
            float perpPitch = deltaYaw * curve;
            deltaYaw += perpYaw;
            deltaPitch += perpPitch;
        }

        if (angleDist > 5f && !overshotRecently && profile.overshootProb > 0.05f) {
            float over = 1f + profile.overshootAmount * gene.overshootMult;
            deltaYaw *= over;
            deltaPitch *= over;
            overshotRecently = true;
        } else if (angleDist < 1.5f) {
            overshotRecently = false;
        }

        if (profile.jitterAmt > 0.005f) {
            deltaYaw += (float) rng.nextGaussian() * profile.jitterAmt * 0.5f * gene.jitterMult;
            deltaPitch += (float) rng.nextGaussian() * profile.jitterAmt * 0.5f * gene.jitterMult;
        }

        if (angleDist > 2f) {
            float logFactor = (float) (Math.log(angleDist + 1f) / Math.log(30f));
            logFactor = Mth.clamp(logFactor, 0.5f, 1.0f);
            deltaYaw *= logFactor;
            deltaPitch *= logFactor;
        }

        float gcd = (float) (Math.pow(mc.options.sensitivity().get() * 0.6 + 0.2, 3.0) * 8.0 * 0.15);
        if (gcd > 0f) {
            float origYaw = deltaYaw;
            float origPitch = deltaPitch;
            deltaYaw = Math.round(deltaYaw / gcd) * gcd;
            deltaPitch = Math.round(deltaPitch / gcd) * gcd;
            if (deltaYaw == 0f && origYaw != 0f) deltaYaw = origYaw > 0f ? gcd : -gcd;
            if (deltaPitch == 0f && origPitch != 0f) deltaPitch = origPitch > 0f ? gcd : -gcd;
        }

        if (Math.abs(deltaYaw) < 0.001f && Math.abs(deltaPitch) < 0.001f) return;

        float newYaw = lastYaw + deltaYaw;
        float newPitch = Mth.clamp(lastPitch + deltaPitch, -89.95f, 89.95f);
        newYaw = applyFractionalFix(newYaw, false);
        newPitch = applyFractionalFix(newPitch, true);

        e.setYaw(newYaw);
        e.setPitch(newPitch);
        mc.player.setYRot(newYaw);
        mc.player.setXRot(newPitch);
        mc.player.yRotO = newYaw;
        mc.player.xRotO = newPitch;

        lastYaw = newYaw;
        lastPitch = newPitch;
        lastDeltaYaw = deltaYaw;
        lastDeltaPitch = deltaPitch;
        idleRotationTicks = 0;
    }

    private float clampAccel(float newDelta, float lastDelta, float maxA) {
        float diff = newDelta - lastDelta;
        if (diff > maxA) diff = maxA;
        if (diff < -maxA) diff = -maxA;
        return lastDelta + diff;
    }

    private float applyFractionalFix(float angle, boolean isPitch) {
        if (isPitch && Math.abs(Math.abs(angle) - 90f) < 0.02f) {
            return angle > 0 ? 89.95f : -89.95f;
        }
        float[] exacts = {0f, 90f, 180f, 270f, -90f, -180f, -270f, 360f, -360f};
        for (float ex : exacts) {
            if (Math.abs(angle - ex) < 0.02f) {
                return angle + (rng.nextBoolean() ? 0.05f : -0.05f);
            }
        }
        return angle;
    }

    private Entity findTarget() {
        if (lockedTarget != null) {
            if (isValidTarget(lockedTarget) && mc.player.distanceTo(lockedTarget) <= range.getValue())
                return lockedTarget;
            lockedTarget = null;
        }
        Entity best = null;
        double bestDist = range.getValue();
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof Player)) continue;
            UUID uuid = e.getUUID();
            if (uuid != null) entityFirstSeen.putIfAbsent(uuid, System.currentTimeMillis());
            if (!isValidTarget(e)) continue;
            double d = mc.player.distanceTo(e);
            if (d < bestDist) { bestDist = d; best = e; }
        }
        if (best != null) {
            if (best != lastTargetRef) {
                if (lastTargetRef != null && isValidTarget(lastTargetRef)
                        && mc.player.distanceTo(lastTargetRef) <= range.getValue()
                        && targetSwitchDelay.getValue() > 0) {
                    long elapsed = System.currentTimeMillis() - lastTargetSwitchTime;
                    if (elapsed < (long) (targetSwitchDelay.getValue() * 50)) {
                        return lastTargetRef;
                    }
                }
                lastTargetSwitchTime = System.currentTimeMillis();
                lastTargetRef = best;
                overshotRecently = false;
                aimHeightChangeCooldown = 0;
                lastDeltaYaw = 0f;
                lastDeltaPitch = 0f;
            }
            lockedTarget = best;
        }
        return lockedTarget;
    }

    private boolean isValidTarget(Entity e) {
        if (e == null || e == mc.player) return false;
        if (!(e instanceof Player)) return false;
        if (!(e instanceof LivingEntity le) || !le.isAlive() || le.isDeadOrDying() || le.getHealth() <= 0) return false;
        if (ignoreFakeNpc.isEnabled() && isLocalBot(e)) { botsSkipped++; return false; }
        return mc.player.distanceTo(e) <= range.getValue();
    }

    private boolean isLocalBot(Entity e) {
        if (!(e instanceof Player)) return false;
        UUID uuid = e.getUUID();
        if (uuid == null) return true;
        if (mc.getConnection() != null) {
            PlayerInfo info = mc.getConnection().getPlayerInfo(uuid);
            if (info == null) return true;
            if (info.getProfile() == null || info.getProfile().getName() == null || info.getProfile().getName().isEmpty())
                return true;
        }
        String name = e.getName().getString();
        if (name == null || name.isEmpty()) return true;
        String lower = name.toLowerCase();
        if (lower.contains("npc") || lower.contains("bot") || lower.contains("citizen")
                || lower.contains("fakeplayer") || lower.contains("anticheat")
                || lower.contains("sentinel") || lower.contains("guard")) return true;
        Long firstSeen = entityFirstSeen.get(uuid);
        if (firstSeen != null) {
            long age = System.currentTimeMillis() - firstSeen;
            if (age < 1500) {
                float angleTo = getWantYaw(e);
                float angleDiff = Math.abs(RotationUtils.yawdiff(angleTo, mc.player.getYRot()));
                if (angleDiff > 150 && mc.player.distanceTo(e) < 10) return true;
            }
        }
        return false;
    }

    private void handlePost() {
        if (currentTarget == null) return;
        handleAttacks(currentTarget);
    }

    private void handleAttacks(Entity target) {
        if (pvpMode.is("1.8")) handleAttacks18(target);
        else handleAttacks19(target);
    }

    private void handleAttacks19(Entity target) {
        double dist = mc.player.distanceTo(target);
        if (dist > range.getValue()) return;
        double reach = Math.min(hitReach.getValue(), 2.98);
        if (!rayHits(target, mc.player.getYRot(), mc.player.getXRot(), reach)) return;
        if (intaveBypass.isEnabled() && dist > intaveAttackRange.getValue()) return;

        boolean userJump = mc.options.keyJump.isDown() && !autoJumpHeld;
        float str = mc.player.getAttackStrengthScale(0.5f);
        boolean holdCrit = forceCritHold.isEnabled() && mc.options.keyJump.isDown() && !autoJumpHeld;

        if (autoJumpCrit.isEnabled() && !userJump && jumpCooldown == 0 && mc.player.onGround()
                && str >= 0.2f && critPossible()) {
            if (jumpPreDelay > 0) jumpPreDelay--;
            else if (rng.nextFloat() < jumpChance.getValue()) {
                mc.options.keyJump.setDown(true);
                autoJumpHeld = true;
                critFallJitter = (float) ((rng.nextDouble() - 0.5) * 0.01);
            } else jumpPreDelay = 1 + rng.nextInt(2);
        }

        if (hitTicks > 0) return;
        if (str < attackCooldown.getValue().floatValue()) { critWait = 0; return; }

        if (autoSprintReset.isEnabled() && mc.player.isSprinting()
                && !mc.player.onGround() && critPossible() && sprintResetTicks == 0) {
            sprintResetTicks = 2;
            mc.player.setSprinting(false);
            return;
        }

        if (sprintResetTicks > 0) return;

        if (holdCrit && !critReady()) {
            critWait++;
            if (critWait < critWaitMax.getValue()) return;
        }

        if (attackMicroDelay > 0) return;
        if (rng.nextDouble() < microDelayPct.getValue()) {
            attackMicroDelay = 1;
            return;
        }

        boolean wasCrit = critReady();
        sendAttack19(target);
        critWait = 0;

        int baseTicks = getAttackCooldownTicks();
        hitTicks = baseTicks + rng.nextInt(3);

        if (wasCrit) {
            critStreak++;
            if (critStreak >= 4) { jumpCooldown = 5 + rng.nextInt(4); critStreak = 0; }
        } else {
            critStreak = 0;
            jumpCooldown = 3 + rng.nextInt(2);
        }
    }

    private void handleAttacks18(Entity target) {
        double dist = mc.player.distanceTo(target);
        if (dist > range.getValue()) return;
        double reach = Math.min(hitReach.getValue(), 2.98);
        if (!rayHits(target, mc.player.getYRot(), mc.player.getXRot(), reach)) return;
        if (intaveBypass.isEnabled() && dist > intaveAttackRange.getValue()) return;

        long now = System.currentTimeMillis();
        if (now - lastClickTimeMs < nextClickDelayMs()) return;
        if (!canClickNow()) return;

        sendAttack19(target);
        lastClickTimeMs = now;
        registerClick(now);
    }

    private long nextClickDelayMs() {
        if (cpsBurst.isEnabled() && burstTicks > 0) {
            return (long) (1000.0 / (cpsTarget.getValue() * 1.35)) + rng.nextInt(8) - 4;
        }
        if (cpsBurst.isEnabled() && rng.nextFloat() < cpsBurstChance.getValue()) {
            burstTicks = 3 + rng.nextInt(5);
        }
        double base = cpsTarget.getValue();
        double var = base * cpsVariance.getValue();
        double raw = base + rng.nextGaussian() * var;
        if (cpsSkew.isEnabled()) raw += (rng.nextDouble() - 0.5) * var * 0.6;
        raw = Mth.clamp(raw, 6.0, 16.5);
        double delay = 1000.0 / raw;
        if (cpsSkew.isEnabled() && rng.nextFloat() < 0.05f) delay *= 1.35 + rng.nextFloat() * 0.4;
        if (polarBypass.isEnabled()) {
            delay *= 0.85;
            if (rng.nextFloat() < 0.1f) delay *= 0.5;
        }
        return (long) Math.max(35, delay);
    }

    private boolean canClickNow() {
        long now = System.currentTimeMillis();
        if (now - secondWindowStart > 1000L) { secondWindowStart = now; clicksThisSecond = 0; }
        double maxAllowed = cpsTarget.getValue() * 1.25 + 2.0;
        if (polarBypass.isEnabled()) maxAllowed *= 1.5;
        return clicksThisSecond < maxAllowed;
    }

    private void registerClick(long now) { clicksThisSecond++; }

    private int getAttackCooldownTicks() {
        if (mc.player.getMainHandItem().getItem() instanceof AxeItem) return 20;
        if (mc.player.getMainHandItem().getItem() instanceof SwordItem) return 12;
        return 12;
    }

    private void sendAttack19(Entity target) {
        mc.player.swing(InteractionHand.MAIN_HAND);
        if (mc.gameMode != null) mc.gameMode.attack(mc.player, target);
        else mc.getConnection().send(ServerboundInteractPacket.createAttackPacket(target, mc.player.isShiftKeyDown()));
        try {
            mc.getConnection().send(new ServerboundUseItemPacket(InteractionHand.MAIN_HAND, 0, mc.player.getYRot(), mc.player.getXRot()));
        } catch (Throwable ignored) {}
        lastAttackTimeMs = System.currentTimeMillis();
    }

    private boolean rayHits(Entity t, float yaw, float pitch, double reach) {
        Vec3 eye = mc.player.getEyePosition();
        Vec3 look = RotationUtils.getVectorFromRotation(yaw, pitch);
        AABB box = t.getBoundingBox();
        return box.clip(eye, eye.add(look.scale(reach))).isPresent();
    }

    private boolean critPossible() {
        if (mc.player.isInWater() || mc.player.isInLava() || mc.player.onClimbable() || mc.player.isPassenger()) return false;
        if (mc.player.getAbilities().flying || mc.player.isFallFlying()) return false;
        return !mc.player.hasEffect(MobEffects.BLINDNESS);
    }

    private boolean critReady() {
        if (!critPossible() || mc.player.onGround()) return false;
        if (mc.player.isSprinting()) return false;
        double vy = mc.player.getDeltaMovement().y;
        double thr = mc.player.hasEffect(MobEffects.SLOW_FALLING) ? 0.0 : critFallDist.getValue() + critFallJitter;
        return vy < -thr;
    }

    private float getWantYaw(Entity t) {
        Vec3 eye = mc.player.getEyePosition();
        Vec3 tg = t.position().add(0, t.getBbHeight() * 0.42, 0);
        return (float) (Math.atan2(tg.z - eye.z, tg.x - eye.x) * 180.0 / Math.PI) - 90.0f;
    }

    private void sendDebug(Entity target) {
        if (mc.player == null) return;
        StringBuilder sb = new StringBuilder("§b[KillAura] ");
        sb.append(rotationMode.is("Record") ? "§eREC §b" : "§aREP §b");
        if (polarBypass.isEnabled()) sb.append("§cPOLAR §b");
        if (target == null) sb.append("target=none");
        else {
            sb.append(String.format("t=%s d=%.2f ", target.getName().getString(), mc.player.distanceTo(target)));
            sb.append(rayHits(target, mc.player.getYRot(), mc.player.getXRot(), hitReach.getValue()) ? "§aHit§b" : "§cMiss§b");
            sb.append(target.onGround() ? " §aGnd" : " §eAir");
        }
        sb.append(String.format(" | buf=%d rec=%d air=%d spd=%.1f",
                bufferedPackets.size(), profile.sampleCount, profile.airSampleCount, profile.meanSpeed));
        if (pvpMode.is("1.8")) sb.append(String.format(" cps=%.1f", clicksThisSecond));
        mc.player.displayClientMessage(net.minecraft.network.chat.Component.literal(sb.toString()), false);
    }

    @Override
    public void onEnable() {
        lockedTarget = null; lastTargetRef = null;
        hitTicks = 0; autoJumpHeld = false; jumpPreDelay = 0; jumpCooldown = 0;
        critStreak = 0; attackMicroDelay = 0; critWait = 0;
        sprintResetTicks = 0;
        currentTarget = null; entityFirstSeen.clear(); botsSkipped = 0;
        lastAttackTimeMs = 0L; hasLastRotation = false;
        lastDeltaYaw = 0f; lastDeltaPitch = 0f; overshotRecently = false;
        lastTargetSwitchTime = 0L; currentAimHeight = 0.75f;
        aimHeightChangeCooldown = 0; idleRotationTicks = 0;
        lastClickTimeMs = 0L; clicksThisSecond = 0; secondWindowStart = 0L; burstTicks = 0;
        bufferedPackets.clear();
        flushingPacket = false;
        if (mc.player != null) {
            lastYaw = mc.player.getYRot();
            lastPitch = mc.player.getXRot();
            hasLastRotation = true;
        }
        super.onEnable();
    }

    @Override
    public void onDisable() {
        if (autoJumpHeld && mc.options != null && mc.options.keyJump != null) {
            mc.options.keyJump.setDown(false);
        }
        autoJumpHeld = false;
        hitTicks = 0;
        sprintResetTicks = 0;
        entityFirstSeen.clear(); botsSkipped = 0;
        lastDeltaYaw = 0f; lastDeltaPitch = 0f;
        overshotRecently = false; lastTargetRef = null; lockedTarget = null;
        currentTarget = null; idleRotationTicks = 0;
        clicksThisSecond = 0; burstTicks = 0;
        hasLastRotation = false;
        flushingPacket = true;
        if (mc.getConnection() != null) {
            for (BufferedPacket bp : bufferedPackets) {
                try { mc.getConnection().send(bp.packet); } catch (Throwable ignored) {}
            }
        }
        bufferedPackets.clear();
        flushingPacket = false;
        super.onDisable();
    }
}