package betelgeise.hack.module.modules;

import com.google.common.eventbus.Subscribe;
import betelgeise.hack.event.EventMotion;
import betelgeise.hack.event.PacketReceiveEvent;
import betelgeise.hack.event.PacketSendEvent;
import betelgeise.hack.module.Category;
import betelgeise.hack.module.Module;
import betelgeise.hack.settings.impl.NumberSetting;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;

public final class Flight extends Module {

    public final NumberSetting factor = new NumberSetting("Factor", 1.3, 5.0, 0.1, 0.1);

    private int tpID = -1;
    private final Set<ServerboundMovePlayerPacket> allowedCPacketPlayers = new HashSet<>();
    private final HashMap<Integer, Vec3> allowedPositionsAndIDs = new HashMap<>();

    private boolean flag;
    private double X, Y, Z;

    public Flight() {
        super("Packet Fly", Category.MOVE);
        addSettings(factor);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        allowedCPacketPlayers.clear();
        allowedPositionsAndIDs.clear();
        tpID = -1;
        flag = false;
    }

    @Override
    public void onDisable() {
        allowedCPacketPlayers.clear();
        allowedPositionsAndIDs.clear();
        super.onDisable();
    }

    @Subscribe
    public void onMotion(EventMotion event) {
        if (mc.player == null || mc.level == null) return;

        double motionX;
        double motionY = 0;
        double motionZ;
        boolean antiKicking = false;

        boolean walls = mc.level.noCollision(mc.player, mc.player.getBoundingBox());

        if (mc.player.tickCount % 10 == 0 && walls) {
            motionY = -0.04;
            antiKicking = true;
        } else {
            if (mc.options.keyJump.isDown()) {
                motionY = 0.0624;
            } else if (mc.options.keyShift.isDown()) {
                motionY = -0.0624;
            }
        }

        double motionH;
        if (!walls) {
            motionH = 0.0624;
            if (motionY != 0) {
                double multiply = 1.0 / Math.sqrt(2);
                motionY *= multiply;
                motionH *= multiply;
            }
        } else {
            motionH = 0.2873;
            boolean movingHorizontally = mc.player.input.forwardImpulse != 0 || mc.player.input.leftImpulse != 0;
            if (movingHorizontally) {
                motionY = Math.min(0, motionY);
            }
        }

        double[] dir = new double[]{0, 0};
        if (mc.player.input.forwardImpulse != 0 || mc.player.input.leftImpulse != 0) {
            int strafing = 0;
            int forward = 0;

            if (mc.player.input.leftImpulse < 0) strafing = -1;
            else if (mc.player.input.leftImpulse > 0) strafing = 1;

            if (mc.player.input.forwardImpulse < 0) forward = -1;
            else if (mc.player.input.forwardImpulse > 0) forward = 1;

            float strafe = 90 * strafing;
            strafe *= (forward != 0F) ? forward * 0.5F : 1;

            float yaw = mc.player.getYRot() - strafe;
            yaw -= (mc.player.input.forwardImpulse < 0F) ? 180 : 0;
            yaw *= (float) (1 / (180 / Math.PI));

            double x = (-Math.sin(yaw) * motionH);
            double z = (Math.cos(yaw) * motionH);

            dir = new double[]{x, z};
        }

        motionX = dir[0];
        motionZ = dir[1];

        int factorInt = (int) Math.floor(factor.getValue());
        if (mc.player.tickCount % 10 < 10 * (factor.getValue() - factorInt)) {
            factorInt++;
        }

        Vec3 motion = send(motionX, motionY, motionZ, antiKicking, factorInt);

        mc.player.setDeltaMovement(motion.x, motion.y, motion.z);
        mc.player.noPhysics = true;
    }

    private Vec3 send(double motionX, double motionY, double motionZ, boolean antiKick, int factorVal) {
        for (int i = 1; i < factorVal + 1; i++) {
            if (antiKick && factorVal != 1) {
                motionY = 0;
            }

            Vec3 pos = mc.player.position().add(motionX * i, motionY * i, motionZ * i);

            ServerboundMovePlayerPacket.Pos packet = new ServerboundMovePlayerPacket.Pos(pos.x, pos.y, pos.z, true, false);
            ServerboundMovePlayerPacket.Pos bounds = new ServerboundMovePlayerPacket.Pos(pos.x, pos.y + 512, pos.z, true, false);

            allowedCPacketPlayers.add(packet);
            allowedCPacketPlayers.add(bounds);

            if (mc.getConnection() != null) {
                mc.getConnection().send(packet);
                mc.getConnection().send(bounds);

                if (tpID < 0) break;

                tpID++;
                mc.getConnection().send(new ServerboundAcceptTeleportationPacket(tpID));
                allowedPositionsAndIDs.put(tpID, pos);
            }
        }

        return new Vec3(motionX * factorVal, motionY * (antiKick ? 1 : factorVal), motionZ * factorVal);
    }

    @Subscribe
    public void onPacketSend(PacketSendEvent event) {
        if (mc.player == null || mc.getConnection() == null) return;

        Packet<?> packet = event.getPacket();

        if (packet instanceof ServerboundMovePlayerPacket.PosRot && flag) {
            mc.player.setDeltaMovement(X, Y, Z);
            flag = false;
        }

        if (packet instanceof ServerboundMovePlayerPacket movePacket) {
            if (!allowedCPacketPlayers.contains(movePacket)) {
                event.setCancelled(true);
            }
        }
    }

    @Subscribe
    public void onPacketReceive(PacketReceiveEvent event) {
        if (mc.player == null || mc.getConnection() == null) return;

        if (event.getPacket() instanceof ClientboundPlayerPositionPacket posPacket) {
            flag = true;
            Vec3 motion = mc.player.getDeltaMovement();
            X = motion.x;
            Y = motion.y + 0.01;
            Z = motion.z;

            int id = posPacket.id();
            Vec3 packetPos = posPacket.change().position();

            if (allowedPositionsAndIDs.containsKey(id)) {
                Vec3 savedPos = allowedPositionsAndIDs.get(id);
                if (savedPos.equals(packetPos)) {
                    allowedPositionsAndIDs.remove(id);
                    mc.getConnection().send(new ServerboundAcceptTeleportationPacket(id));
                    event.setCancelled(true);
                    return;
                }
            }

            tpID = id;

            mc.getConnection().send(new ServerboundAcceptTeleportationPacket(id));
        }
    }
}