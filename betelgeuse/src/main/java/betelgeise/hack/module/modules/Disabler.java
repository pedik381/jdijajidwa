package betelgeise.hack.module.modules;

import com.google.common.eventbus.Subscribe;
import betelgeise.hack.event.EventMotion;
import betelgeise.hack.event.PacketReceiveEvent;
import betelgeise.hack.event.PacketSendEvent;
import betelgeise.hack.module.Category;
import betelgeise.hack.module.Module;
import betelgeise.hack.utils.MovementUtils;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ServerboundPongPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;

import java.util.ArrayDeque;
import java.util.Deque;

public final class Disabler extends Module {

    private static final int MATRIX_TAPACKET = 9;

    private final Deque<ServerboundPongPacket> c0fQueue = new ArrayDeque<>();

    private long lastC03Timer = 0L;
    private long lastSAPTimer = 0L;
    private long lastFlagTimer = 0L;
    private long lastPacketTimer = 0L;
    private long lastSetbackTime = 0L;

    private int savedAbusePacket = 0;
    private int flagSkip = 0;
    private int lastTpNum = 0;
    private int c0fCount = 0;
    private long randomLong = 0L;

    private double lastSpeed2d = 0.0;
    private boolean internalSend = false;

    public Disabler() {
        super("Disabler", Category.PLAYER);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        c0fQueue.clear();
        lastC03Timer = 0L;
        lastSAPTimer = 0L;
        lastFlagTimer = 0L;
        lastPacketTimer = 0L;
        lastSetbackTime = 0L;
        savedAbusePacket = 0;
        flagSkip = 0;
        lastTpNum = 0;
        c0fCount = 0;
        randomLong = 0L;
        lastSpeed2d = 0.0;
    }

    @Override
    public void onDisable() {
        super.onDisable();
        if (mc.getConnection() != null) {
            while (!c0fQueue.isEmpty()) {
                mc.getConnection().send(c0fQueue.pollFirst());
            }
        }
        c0fQueue.clear();
    }

    @Subscribe
    public void onMotion(EventMotion e) {
        if (mc.player == null) return;

        long now = System.currentTimeMillis();

        if (lastSAPTimer == 0L || now - lastSAPTimer >= 50L) {
            if (savedAbusePacket <= 0) {
                savedAbusePacket++;
                lastSAPTimer = now;
            }
        }

        if (lastC03Timer != 0L && now - lastC03Timer >= 4000L && MovementUtils.getSpeed3() < 0.001) {
            lastC03Timer = now;
            sendInternal(new ServerboundMovePlayerPacket.StatusOnly(false, mc.player.horizontalCollision));
            boolean shouldDelay = (double) randomLong * 1.3 < (double) c0fCount;
            randomLong = 0L;
            c0fCount = 0;
            if (shouldDelay) {
                while (!c0fQueue.isEmpty()) {
                    sendInternal(c0fQueue.pollFirst());
                }
            }
        }

        if (!mc.player.onGround() && (Math.abs(MovementUtils.getSpeed2() - lastSpeed2d) < 1.0E-4 || now - lastSetbackTime < 1500L)) {
            MovementUtils.mult2ds(0.99999999999 - Math.random() * 1.0E-7);
        }

        if (isMatrixTaActive()) {
            if (now - lastFlagTimer >= 49L) {
                for (int i = 0; i < MATRIX_TAPACKET; i++) {
                    if (lastPacketTimer != 0L && now - lastPacketTimer >= 1000L) {
                        savedAbusePacket--;
                        lastPacketTimer = now;
                    }
                    sendInternal(new ServerboundMovePlayerPacket.PosRot(
                            mc.player.getX(),
                            mc.player.getY() - 1.0,
                            mc.player.getZ(),
                            mc.player.getYRot(),
                            mc.player.getXRot(),
                            true,
                            mc.player.horizontalCollision
                    ));
                    lastC03Timer = now;
                    lastTpNum++;
                    sendInternal(new ServerboundAcceptTeleportationPacket(lastTpNum));
                    flagSkip++;
                    savedAbusePacket++;
                }
                lastFlagTimer = now;
            }
        } else {
            lastPacketTimer = now;
        }

        if (lastFlagTimer != 0L && now - lastFlagTimer >= 400L) {
            flagSkip = 0;
        }

        if (savedAbusePacket < -2) {
            savedAbusePacket = -2;
        }

        if (savedAbusePacket < 0) {
            savedAbusePacket++;
        }

        lastSpeed2d = MovementUtils.getSpeed2();

        if (mc.player.verticalCollision && mc.options.keyJump.isDown()) {
            MovementUtils.setSpeed2(0.2);
        }
    }

    @Subscribe
    public void onPacketSend(PacketSendEvent event) {
        if (internalSend) return;
        if (mc.player == null || mc.getConnection() == null) return;

        Packet<?> packet = event.getPacket();

        if (packet instanceof ServerboundPongPacket pong) {
            c0fQueue.addLast(pong);
            event.setCancelled(true);
            c0fCount++;
            return;
        }

        if (packet instanceof ServerboundMovePlayerPacket move) {
            if (!(move instanceof ServerboundMovePlayerPacket.PosRot)) {
                savedAbusePacket--;
            }
            if (!c0fQueue.isEmpty() && savedAbusePacket < 5) {
                sendInternal(c0fQueue.pollFirst());
            }
        }
    }

    @Subscribe
    public void onPacketReceive(PacketReceiveEvent event) {
        if (mc.player == null) return;

        if (event.getPacket() instanceof ClientboundPlayerPositionPacket) {
            lastSetbackTime = System.currentTimeMillis();
            lastFlagTimer = System.currentTimeMillis();

            if (flagSkip > 0) {
                flagSkip--;
                event.setCancelled(true);
            }
        }
    }

    private boolean isMatrixTaActive() {
        return mc.player.verticalCollision
                && flagSkip == 0
                && MovementUtils.getSpeed3() < 0.001
                && !(mc.gameMode.destroyProgress > 0.0F)
                && savedAbusePacket < 5;
    }

    private void sendInternal(Packet<?> packet) {
        if (mc.getConnection() == null) return;
        internalSend = true;
        try {
            mc.getConnection().send(packet);
        } finally {
            internalSend = false;
        }
    }
}