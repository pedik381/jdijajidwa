package betelgeise.hack.module.modules;

import com.google.common.eventbus.Subscribe;
import betelgeise.hack.event.EventMotion;
import betelgeise.hack.event.EventUpdate;
import betelgeise.hack.event.PacketReceiveEvent;
import betelgeise.hack.event.PacketSendEvent;
import betelgeise.hack.module.Category;
import betelgeise.hack.module.Module;
import betelgeise.hack.utils.MovementUtils;
import betelgeise.hack.utils.TimerUtil;
import betelgeise.hack.utils.a;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.world.phys.Vec3;

public final class AirJump extends Module {

    private boolean canJump;
    private boolean d;
    private boolean flag;
    private int flags;
    private int times;
    private int ticks;
    private double x, y, z;
    private double motionX, motionY, motionZ;
    private boolean freeze;
    private boolean sent;
    private boolean stuck;
    private int stuckTicks;

    public AirJump() {
        super("Air Jump", Category.MOVE);
    }

    @Subscribe
    public void onMotion(EventUpdate event) {
        if (mc.player == null || mc.getConnection() == null) return;
        mc.player.setOnGround(true);
        mc.player.jumpFromGround();
        MovementUtils.setSpeed(1.25f);
        TimerUtil.setTimer(0.6f);
        toggle();

    }

    @Subscribe
    public void onPacketReceive(PacketReceiveEvent event) {
        if (mc.player == null) return;

        Packet<?> packet = event.getPacket();
        String name = packet.getClass().getSimpleName();

        if (name.equals("ClientboundBundlePacket")) {
            try {
                java.lang.reflect.Method getPackets = packet.getClass().getMethod("getPackets");
                Iterable<?> packets = (Iterable<?>) getPackets.invoke(packet);
                for (Object subPacket : packets) {
                    if (processReceivePacket(subPacket, event)) {
                        break;
                    }
                }
            } catch (Exception ignored) {}
        } else {
            processReceivePacket(packet, event);
        }
    }

    private boolean processReceivePacket(Object packet, PacketReceiveEvent event) {
        if (packet instanceof ClientboundPlayerPositionPacket) {
            if (times == 1) {
                flags++;
                if (flags >= 1) {
                    flag = true;
                    d = true;
                    flags = 0;
                }
            } else {
                times = 1;
            }
            return true;
        }

        String subName = packet.getClass().getSimpleName();
        if (subName.equals("ClientboundEntityVelocityPacket") || subName.contains("Velocity")) {
            try {
                java.lang.reflect.Method getIdMethod = packet.getClass().getMethod("getId");
                int entityId = (int) getIdMethod.invoke(packet);
                if (entityId == mc.player.getId()) {
                    event.setCancelled(true);
                }
            } catch (Exception e) {
                try {
                    java.lang.reflect.Method getIdMethod = packet.getClass().getMethod("id");
                    int entityId = (int) getIdMethod.invoke(packet);
                    if (entityId == mc.player.getId()) {
                        event.setCancelled(true);
                    }
                } catch (Exception ignored) {}
            }
            return true;
        }
        return false;
    }

    @Subscribe
    public void onPacketSend(PacketSendEvent event) {
        if (mc.player == null || mc.getConnection() == null) return;

        Packet<?> packet = event.getPacket();

        if (freeze && times != 1 && packet instanceof ServerboundMovePlayerPacket) {
            event.setCancelled(true);
            return;
        }

        if (packet instanceof ServerboundAcceptTeleportationPacket) {
            event.setCancelled(true);
            return;
        }

        if (times == 1 && packet instanceof ServerboundMovePlayerPacket) {
            if (!(packet instanceof ServerboundMovePlayerPacket.StatusOnly) && !(packet instanceof ServerboundMovePlayerPacket.PosRot)) {
                event.setCancelled(true);

                double pX = mc.player.getX();
                double pY = mc.player.getY();
                double pZ = mc.player.getZ();
                float yaw = mc.player.getYRot();
                float pitch = mc.player.getXRot();

                ServerboundMovePlayerPacket fakePacket = new ServerboundMovePlayerPacket.PosRot(
                        pX, pY, pZ, yaw, pitch, false, false
                );

                mc.getConnection().send(fakePacket);
            }
        }
    }

    @Override
    public void onEnable() {
        canJump = false;
        flag = false;
        times = 1;
        ticks = 0;
        freeze = false;
        sent = false;
        stuck = false;
        stuckTicks = 0;
        d = false;
        super.onEnable();
    }

    @Override
    public void onDisable() {
        super.onDisable();
    }
}