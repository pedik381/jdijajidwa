package betelgeise.hack.module.modules;

import com.google.common.eventbus.Subscribe;
import betelgeise.hack.event.EventMotion;
import betelgeise.hack.module.Category;
import betelgeise.hack.module.Module;
import betelgeise.hack.settings.impl.BooleanSetting;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public final class AimAssist extends Module {

    private final BooleanSetting breakCheck = new BooleanSetting("Break Check", true);
    private final BooleanSetting targetPlayers = new BooleanSetting("Target Players", true);
    private final BooleanSetting ignoreNaked = new BooleanSetting("Ignore Naked", false);

    private LivingEntity target;
    private float lastYaw;
    private float lastPitch;
    private boolean initialized;

    public AimAssist() {
        super("AimAssist", Category.FIGHT);
        addSettings(breakCheck, targetPlayers, ignoreNaked);
    }

    @Subscribe
    public void onMotion(EventMotion event) {
        if (mc.player == null || mc.level == null || mc.getConnection() == null) return;

        float currentYaw = mc.player.getYRot();
        float currentPitch = mc.player.getXRot();

        if (!initialized) {
            lastYaw = currentYaw;
            lastPitch = currentPitch;
            initialized = true;
            return;
        }

        if (breakCheck.isEnabled() && mc.gameMode.isDestroying()) {
            target = null;
            reset(currentYaw, currentPitch);
            return;
        }

        if (target != null && (!target.isAlive() || target.isRemoved() || mc.player.distanceTo(target) > 4.5)) {
            target = null;
        }

        if (target == null) {
            target = findTargetUnderCrosshair(currentYaw, currentPitch);
            if (target == null) {
                reset(currentYaw, currentPitch);
                return;
            }
        }

        if (isAimingAt(target, currentYaw, currentPitch)) {
            lastYaw = currentYaw;
            lastPitch = currentPitch;
            return;
        }

        if (!isAimingAt(target, lastYaw, lastPitch)) {
            target = null;
            reset(currentYaw, currentPitch);
            return;
        }

        float sens = 0.02f;
        float tryYaw = lastYaw + (currentYaw - lastYaw) * sens;
        float tryPitch = Mth.clamp(lastPitch + (currentPitch - lastPitch) * sens, -90f, 90f);

        if (isAimingAt(target, tryYaw, tryPitch)) {
            mc.player.setYRot(tryYaw);
            mc.player.setXRot(tryPitch);
            lastYaw = tryYaw;
            lastPitch = tryPitch;
        } else {
            mc.player.setYRot(lastYaw);
            mc.player.setXRot(lastPitch);
        }
    }

    private void reset(float yaw, float pitch) {
        lastYaw = yaw;
        lastPitch = pitch;
    }

    private LivingEntity findTargetUnderCrosshair(float yaw, float pitch) {
        Vec3 eye = mc.player.getEyePosition();
        Vec3 dir = Vec3.directionFromRotation(pitch, yaw);
        Vec3 end = eye.add(dir.scale(4.5));

        LivingEntity best = null;
        double bestDist = Double.MAX_VALUE;

        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity == mc.player) continue;
            if (!(entity instanceof LivingEntity living)) continue;
            if (!living.isAlive()) continue;
            if (mc.player.distanceTo(entity) > 4.5) continue;

            if (entity instanceof Player player) {
                if (!targetPlayers.isEnabled()) continue;
                if (ignoreNaked.isEnabled() && !hasArmor(player)) continue;
            } else if (!(entity instanceof Monster) && !(entity instanceof Animal)) {
                continue;
            }

            if (living.getBoundingBox().clip(eye, end).isPresent()) {
                double dist = mc.player.distanceTo(living);
                if (dist < bestDist) {
                    bestDist = dist;
                    best = living;
                }
            }
        }

        return best;
    }

    private boolean isAimingAt(LivingEntity entity, float yaw, float pitch) {
        Vec3 eye = mc.player.getEyePosition();
        Vec3 dir = Vec3.directionFromRotation(pitch, yaw);
        Vec3 end = eye.add(dir.scale(4.5));
        return entity.getBoundingBox().clip(eye, end).isPresent();
    }

    private boolean hasArmor(Player player) {
        return !player.getItemBySlot(EquipmentSlot.HEAD).isEmpty() ||
                !player.getItemBySlot(EquipmentSlot.CHEST).isEmpty() ||
                !player.getItemBySlot(EquipmentSlot.LEGS).isEmpty() ||
                !player.getItemBySlot(EquipmentSlot.FEET).isEmpty();
    }

    @Override
    public void onDisable() {
        target = null;
        initialized = false;
        super.onDisable();
    }
}