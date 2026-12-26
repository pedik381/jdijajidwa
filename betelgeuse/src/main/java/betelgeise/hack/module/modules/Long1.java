package betelgeise.hack.module.modules;

import com.google.common.eventbus.Subscribe;
import betelgeise.hack.event.EventMotion;
import betelgeise.hack.event.EventUpdate;
import betelgeise.hack.module.Category;
import betelgeise.hack.module.Module;
import betelgeise.hack.utils.MovementUtils;
import betelgeise.hack.utils.TimerUtil;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;

public class Long1 extends Module {

    private boolean boost;
    private boolean boosted;
    private boolean isJumping;

    public Long1() {
        super("Long Jump", Category.MOVE);
    }

    @Override
    public void onEnable() {
        boosted = false;
        boost = false;
        isJumping = true;
        super.onEnable();
    }
    
    @Override
    public void onDisable() {
        boosted = false;
        boost = false;
        isJumping = false;
        TimerUtil.setTimer(1.0f);
        super.onDisable();
    }

    @Subscribe
    public void onUpdate(EventUpdate event) {
        if (!isJumping) {
            return;
        }

        if (MovementUtils.isMoving()) {
            if (mc.player.onGround() && !boosted) {
                mc.player.jumpFromGround();
            }

            if (!boosted) {
                boost = true;
            }

            if (boost && !boosted) {
                speed(1.25, mc.player.getYRot());
                TimerUtil.setTimer(0.6f);
                boosted = true;
            }

            if (boosted && !mc.player.onGround()) {
                Vec3 motion = mc.player.getDeltaMovement();
                double speed = Math.sqrt(motion.x * motion.x + motion.z * motion.z);
                speed(speed, mc.player.getYRot());
            }
        } else {
            mc.player.setDeltaMovement(0, mc.player.getDeltaMovement().y, 0);
        }

        if (boosted && mc.player.onGround()) {
            isJumping = false;
            toggle();
        }
    }

    private void speed(double speed, float yaw) {
        double forward = mc.player.input.forwardImpulse;
        double strafe = mc.player.input.leftImpulse;

        if (forward != 0.0) {
            if (strafe > 0.0) {
                yaw += (float)(forward > 0.0 ? -45 : 45);
            } else if (strafe < 0.0) {
                yaw += (float)(forward > 0.0 ? 45 : -45);
            }
            strafe = 0.0;
            if (forward > 0.0) {
                forward = 1.0;
            } else if (forward < 0.0) {
                forward = -1.0;
            }
        }

        double cos = Math.cos(Math.toRadians(yaw + 90.0F));
        double sin = Math.sin(Math.toRadians(yaw + 90.0F));

        double mx = forward * speed * cos + strafe * speed * sin;
        double mz = forward * speed * sin - strafe * speed * cos;

        mc.player.setDeltaMovement(mx, mc.player.getDeltaMovement().y, mz);
    }

    private double getBaseMoveSpeed() {
        double baseSpeed = 0.2873;
        if (mc.player.hasEffect(MobEffects.MOVEMENT_SPEED)) {
            int amplifier = mc.player.getEffect(MobEffects.MOVEMENT_SPEED).getAmplifier();
            baseSpeed *= 1.0 + 0.2 * (amplifier + 1);
        }
        return baseSpeed;
    }
    
}