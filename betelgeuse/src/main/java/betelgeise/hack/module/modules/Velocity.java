package betelgeise.hack.module.modules;

import com.google.common.eventbus.Subscribe;
import betelgeise.hack.event.EventMotion;
import betelgeise.hack.event.PacketReceiveEvent;
import betelgeise.hack.module.Category;
import betelgeise.hack.module.Module;
import betelgeise.hack.settings.impl.BooleanSetting;
import betelgeise.hack.settings.impl.ModeSetting;
import betelgeise.hack.settings.impl.NumberSetting;
import betelgeise.hack.utils.TimerUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.concurrent.ThreadLocalRandom;

public class Velocity extends Module {

    private final ModeSetting mode = new ModeSetting("Mode", "PingSpoof", "PingSpoof", "JumpReset", "Packet", "Matrix", "Polar");
    private final NumberSetting horizontal = new NumberSetting("Horizontal", 0, 100, 0, 1);
    private final NumberSetting vertical = new NumberSetting("Vertical", 0, 100, 0, 1);
    private final NumberSetting chance = new NumberSetting("Chance", 100, 100, 0, 1);
    private final BooleanSetting onlyWhileMoving = new BooleanSetting("Only while moving", false);

    private boolean wasHurt;
    private int jumpResetCooldown;
    private int jumpTicks = 0;

    private int polarTicks = 0;
    private long lastPolarJumpTime = 0;

    // Переменные для режима PingSpoof
    private int pingSpoofTicks = 0;
    private boolean pingSpoofActive = false;

    public Velocity() {
        super("Velocity", Category.FIGHT);
        addSettings(mode, horizontal, vertical, chance, onlyWhileMoving);
    }

    @Subscribe
    public void onMotion(EventMotion e) {
        if (mc.player == null) return;

        // Обработка таймера для PingSpoof
        if (pingSpoofActive) {
            pingSpoofTicks--;
            if (pingSpoofTicks <= 0) {
                TimerUtil.setTimer(1.0f);
                pingSpoofActive = false;
            }
        }

        if (jumpResetCooldown > 0) {
            jumpResetCooldown--;
        }

        String currentMode = mode.getMode();

        if (currentMode.equals("JumpReset")) {
            boolean moving = mc.player.xxa != 0 || mc.player.zza != 0;

            if (onlyWhileMoving.isEnabled() && !moving) {
                wasHurt = mc.player.hurtTime > 0;
                return;
            }

            boolean newHit = mc.player.hurtTime > 0 && !wasHurt;

            if (newHit
                    && mc.player.onGround()
                    && jumpResetCooldown <= 0
                    && ThreadLocalRandom.current().nextDouble(0, 100) <= chance.getValue()) {

                jumpTicks = ThreadLocalRandom.current().nextInt(2, 4);
                jumpResetCooldown = 10;
            }

            if (jumpTicks > 0) {
                mc.options.keyJump.setDown(true);

                if (!mc.options.keyDown.isDown()) {
                    mc.options.keyUp.setDown(true);
                    mc.options.keyUp.setDown(false);
                } 

                jumpTicks--;
            } else {
                mc.options.keyJump.setDown(false);
            }

            wasHurt = mc.player.hurtTime > 0;
        } else if (currentMode.equals("Polar")) {
            polarTicks++;

            if (mc.player.verticalCollision
                    && mc.player.onGround()
                    && mc.player.isSprinting()
                    && System.currentTimeMillis() - lastPolarJumpTime > 10
                    && Math.random() > 0.5) {
                mc.options.keyJump.setDown(true);
                mc.options.keyJump.setDown(false);
                lastPolarJumpTime = System.currentTimeMillis();
            }
        }
    }

    @Subscribe
    public void onPacketReceive(PacketReceiveEvent e) {
        if (mc.player == null) return;

        if (onlyWhileMoving.isEnabled() && (mc.player.xxa == 0 && mc.player.zza == 0)) return;
        if (chance.getValue() != 100 && ThreadLocalRandom.current().nextDouble(0, 100) > chance.getValue()) return;

        Packet<?> packet = e.getPacket();

        switch (mode.getMode()) {
            case "Packet":
                if (packet instanceof ClientboundSetEntityMotionPacket s12) {
                    if (s12.getId() == mc.player.getId()) {
                        if (cancel(e)) return;

                        double x = (s12.getXa() / 8000.0) * (horizontal.getValue() / 100.0);
                        double y = (s12.getYa() / 8000.0) * (vertical.getValue() / 100.0);
                        double z = (s12.getZa() / 8000.0) * (horizontal.getValue() / 100.0);

                        e.setCancelled(true);
                        mc.player.setDeltaMovement(x, y, z);
                    }
                } else if (packet instanceof ClientboundExplodePacket s27) {
                    if (cancel(e)) return;

                    if (s27.playerKnockback().isPresent()) {
                        Vec3 knockback = s27.playerKnockback().get();

                        double x = knockback.x * (horizontal.getValue() / 100.0);
                        double y = knockback.y * (vertical.getValue() / 100.0);
                        double z = knockback.z * (horizontal.getValue() / 100.0);

                        e.setCancelled(true);
                        mc.player.setDeltaMovement(mc.player.getDeltaMovement().add(x, y, z));
                    }
                }
                break;

            case "Matrix":
                if (packet instanceof ClientboundSetEntityMotionPacket s12) {
                    if (s12.getId() == mc.player.getId()) {
                        double x = (s12.getXa() / 8000.0) * 0.05;
                        double y = s12.getYa() / 8000.0;
                        double z = (s12.getZa() / 8000.0) * 0.05;

                        e.setCancelled(true);
                        mc.player.setDeltaMovement(x, y, z);
                    }
                }
                break;

            case "Polar":
                if (packet instanceof ClientboundSetEntityMotionPacket s12) {
                    if (s12.getId() == mc.player.getId()) {
                        Vec3 oldMotion = mc.player.getDeltaMovement();

                        double x = s12.getXa() / 8000.0;
                        double y = s12.getYa() / 8000.0;
                        double z = s12.getZa() / 8000.0;

                        mc.player.setDeltaMovement(x, y, z);

                        double speed = Math.hypot(mc.player.getDeltaMovement().x, mc.player.getDeltaMovement().z);

                        if (polarTicks > 1 && speed > 0.01 && !mc.player.onGround()) {
                            polarTicks = 0;
                            TimerUtil.setTimer(0.1f);
                            e.setCancelled(true);
                        } else {
                            TimerUtil.setTimer(1.0f);
                        }

                        mc.player.setDeltaMovement(oldMotion);
                    }
                }
                break;

            case "PingSpoof":
                if (packet instanceof ClientboundSetEntityMotionPacket s12) {
                    if (s12.getId() == mc.player.getId()) {
                        e.setCancelled(true);
                        TimerUtil.setTimer(0.7f);
                        pingSpoofActive = true;
                        pingSpoofTicks = 2; // держим таймер всего 1 тик
                        mc.player.setDeltaMovement(0, 0, 0);
                    }
                } else if (packet instanceof ClientboundExplodePacket s27) {
                    e.setCancelled(true);
                    TimerUtil.setTimer(0.3f);
                    pingSpoofActive = true;
                    pingSpoofTicks = 1;
                    mc.player.setDeltaMovement(0, 0, 0);
                }
                break;
        }
    }

    private double distanceFromArrows(double x, double z) {
        double best = 0;

        for (Entity entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof AbstractArrow)) continue;

            double dx = entity.getX() - x;
            double dz = entity.getZ() - z;
            double dist = Math.sqrt(dx * dx + dz * dz);

            if (dist > best) best = dist;
        }

        return best;
    }

    private boolean isSafe(double x, double z) {
        BlockPos pos = BlockPos.containing(
                mc.player.getX() + x,
                mc.player.getY(),
                mc.player.getZ() + z
        );

        BlockPos below = pos.below();

        BlockState state = mc.level.getBlockState(pos);
        BlockState stateBelow = mc.level.getBlockState(below);

        return state.isAir() && !stateBelow.isAir();
    }

    private boolean cancel(PacketReceiveEvent e) {
        if (horizontal.getValue() == 0 && vertical.getValue() == 0) {
            e.setCancelled(true);
            return true;
        }

        return false;
    }
}