package betelgeise.hack.utils;

import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

public class MovementUtils {
    protected static Minecraft mc = Minecraft.getInstance();

    public static boolean isMoving() {
        return mc.player.input.forwardImpulse != 0 || mc.player.input.leftImpulse != 0;
    }

    public static double getSpeed() {
        double x = mc.player.getDeltaMovement().x;
        double z = mc.player.getDeltaMovement().z;
        return Math.sqrt(x * x + z * z);
    }

    public static double getSpeed2() {
        Vec3 v = mc.player.getDeltaMovement();
        return Math.sqrt(v.x * v.x + v.z * v.z);
    }

    public static double getSpeed3() {
        Vec3 v = mc.player.getDeltaMovement();
        double y = mc.player.verticalCollision ? 0.0 : v.y;
        return Math.sqrt(v.x * v.x + y * y + v.z * v.z);
    }

    public static void mult2ds(double mult) {
        Vec3 v = mc.player.getDeltaMovement();
        mc.player.setDeltaMovement(v.x * mult, v.y, v.z * mult);
    }

    public static void setSpeed(double speed) {
        double forward = mc.player.input.forwardImpulse;
        double strafe = mc.player.input.leftImpulse;
        float yaw = mc.player.getYRot();

        if (forward == 0.0 && strafe == 0.0) {
            mc.player.setDeltaMovement(0, mc.player.getDeltaMovement().y, 0);
        } else {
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
            } else if (strafe != 0.0) {
                yaw += (float)(strafe > 0.0 ? -90 : 90);
                strafe = 0.0;
                forward = 1.0;
            }
            double radYaw = Math.toRadians(yaw);
            double motionX = -Math.sin(radYaw) * speed * forward;
            double motionZ = Math.cos(radYaw) * speed * forward;

            mc.player.setDeltaMovement(motionX, mc.player.getDeltaMovement().y, motionZ);
        }
    }

    private static void multiplySpeed(double multiplier) {
        if (mc.player == null) return;
        Vec3 m = mc.player.getDeltaMovement();
        mc.player.setDeltaMovement(m.x * multiplier, m.y, m.z * multiplier);
    }

    public static void setSpeed2(double speed) {
        if (!isMoving()) {
            mc.player.setDeltaMovement(0, mc.player.getDeltaMovement().y, 0);
            return;
        }

        double forward = mc.player.input.forwardImpulse;
        double strafe = mc.player.input.leftImpulse;
        float yaw = mc.player.getYRot();

        if (forward != 0.0) {
            if (strafe > 0.0) {
                yaw += (float)(forward > 0.0 ? -45 : 45);
            } else if (strafe < 0.0) {
                yaw += (float)(forward > 0.0 ? 45 : -45);
            }
            if (forward < 0.0) {
                yaw += 180;
            }
        } else if (strafe != 0.0) {
            yaw += (float)(strafe > 0.0 ? -90 : 90);
        }

        double radYaw = Math.toRadians(yaw);

        int guard = 0;
        while (getSpeed() > speed && guard++ < 5000) {
            multiplySpeed(0.999);
        }

        double currentSpeed = getSpeed();

        double motionX = -Math.sin(radYaw) * currentSpeed;
        double motionZ = Math.cos(radYaw) * currentSpeed;

        mc.player.setDeltaMovement(motionX, mc.player.getDeltaMovement().y, motionZ);
    }

    public static double getDirection() {
        float rotationYaw = mc.player.getYRot();

        if (mc.player.zza < 0.0F) {
            rotationYaw += 180.0F;
        }

        float forward = 1.0F;
        if (mc.player.zza < 0.0F) {
            forward = -0.5F;
        } else if (mc.player.zza > 0.0F) {
            forward = 0.5F;
        }

        if (mc.player.xxa > 0.0F) {
            rotationYaw -= 90.0F * forward;
        }
        if (mc.player.xxa < 0.0F) {
            rotationYaw += 90.0F * forward;
        }

        return rotationYaw;
    }

    public static double[] forward(final double d) {
        float f = mc.player.input.forwardImpulse;
        float f2 = mc.player.input.leftImpulse;
        float f3 = mc.player.getYRot();
        if (f != 0.0f) {
            if (f2 > 0.0f) {
                f3 += (f > 0.0f) ? -45 : 45;
            } else if (f2 < 0.0f) {
                f3 += (f > 0.0f) ? 45 : -45;
            }
            f2 = 0.0f;
            if (f > 0.0f) {
                f = 1.0f;
            } else if (f < 0.0f) {
                f = -1.0f;
            }
        }
        final double d2 = Math.sin(Math.toRadians(f3 + 90.0f));
        final double d3 = Math.cos(Math.toRadians(f3 + 90.0f));
        final double d4 = f * d * d3 + f2 * d * d2;
        final double d5 = f * d * d2 - f2 * d * d3;
        return new double[]{d4, d5};
    }
}