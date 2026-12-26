package betelgeise.hack.module.modules;

import com.google.common.eventbus.Subscribe;
import betelgeise.hack.event.EventFreeLook;
import betelgeise.hack.event.EventMotion;
import betelgeise.hack.event.PacketSendEvent;
import betelgeise.hack.module.Category;
import betelgeise.hack.module.Module;
import betelgeise.hack.utils.MovementUtils;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ServerboundKeepAlivePacket;
import net.minecraft.network.protocol.common.ServerboundPongPacket;

import java.util.concurrent.CopyOnWriteArrayList;

public final class Speed extends Module {

    private final CopyOnWriteArrayList<Packet<?>> packetBuffer = new CopyOnWriteArrayList<>();

    private static final int STRAFE_TICKS = 12;
    private static final float STRAFE_OFFSET = 45.0f;

    private boolean macroActive = false;
    private boolean buffering = false;
    private boolean addedKey = false;
    private int macroTick = 0;
    private float rotationSign = 1.0f;

    private float originalYaw = 0.0f;
    private float originalPitch = 0.0f;

    private boolean freeLookActive = false;
    private int airTicks = 0;

    private boolean originalW;
    private boolean originalS;
    private boolean originalA;
    private boolean originalD;

    public Speed() {
        super("Speed", Category.MOVE);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        packetBuffer.clear();
        resetMacro();
        freeLookActive = false;
        airTicks = 0;

        if (mc.player != null) {
            originalYaw = mc.player.getYRot();
            originalPitch = mc.player.getXRot();
        }
    }

    @Override
    public void onDisable() {
        mc.options.keyJump.setDown(false);
        restoreMovementKeys();
        mc.options.keyLeft.setDown(false);
        mc.options.keyRight.setDown(false);

        if (mc.player != null) {
            if (freeLookActive) {
                originalYaw = EventFreeLook.getFreeCameraYaw();
                originalPitch = EventFreeLook.getFreeCameraPitch();
            }

            EventFreeLook.disable();

            if (freeLookActive || macroActive) {
                mc.player.setYRot(originalYaw);
                mc.player.setXRot(originalPitch);
            }
        } else {
            EventFreeLook.disable();
        }

        flushPackets();
        resetMacro();
        freeLookActive = false;
        airTicks = 0;
        super.onDisable();
    }

    private void resetMacro() {
        macroActive = false;
        buffering = false;
        macroTick = 0;
        rotationSign = 1.0f;
    }

    private void saveMovementKeys() {
        originalW = mc.options.keyUp.isDown();
        originalS = mc.options.keyDown.isDown();
        originalA = mc.options.keyLeft.isDown();
        originalD = mc.options.keyRight.isDown();
    }

    private void restoreMovementKeys() {
        mc.options.keyUp.setDown(originalW);
        mc.options.keyDown.setDown(originalS);
        mc.options.keyLeft.setDown(originalA);
        mc.options.keyRight.setDown(originalD);
    }

    @Subscribe
    public void onMotion(EventMotion e) {
        if (mc.player == null) return;

        mc.options.keyJump.setDown(mc.player.onGround());

        boolean inFlight = MovementUtils.isMoving() && !mc.player.onGround();

        if (inFlight) {
            if (!freeLookActive) {
                originalYaw = mc.player.getYRot();
                originalPitch = mc.player.getXRot();

                EventFreeLook.enable(originalYaw, originalPitch);
                freeLookActive = true;
                airTicks = 0;
            }

            float freeYaw = EventFreeLook.getFreeCameraYaw();
            float freePitch = EventFreeLook.getFreeCameraPitch();

            if (airTicks < STRAFE_TICKS) {
                saveMovementKeys();

                float offset = getMovementOffset();

                mc.player.setYRot(freeYaw + offset);
                mc.player.setXRot(freePitch);

                setStrafeKeys(offset);
            } else {
                mc.player.setYRot(freeYaw);
                mc.player.setXRot(freePitch);
                restoreMovementKeys();
            }

            airTicks++;
        } else {
            if (freeLookActive) {
                originalYaw = EventFreeLook.getFreeCameraYaw();
                originalPitch = EventFreeLook.getFreeCameraPitch();

                EventFreeLook.disable();
                freeLookActive = false;

                mc.player.setYRot(originalYaw);
                mc.player.setXRot(originalPitch);
            }

            restoreMovementKeys();
            mc.options.keyLeft.setDown(false);
            mc.options.keyRight.setDown(false);
            airTicks = 0;
        }
    }

    private float getMovementOffset() {
        boolean w = mc.options.keyUp.isDown();
        boolean s = mc.options.keyDown.isDown();
        boolean a = mc.options.keyLeft.isDown();
        boolean d = mc.options.keyRight.isDown();

        if (w && a) return -45.0f;
        if (w && d) return 45.0f;
        if (s && a) return -135.0f;
        if (s && d) return 135.0f;

        if (a) return -90.0f;
        if (d) return 90.0f;
        if (s) return 180.0f;

        return STRAFE_OFFSET;
    }

    private void setStrafeKeys(float offset) {
        mc.options.keyUp.setDown(false);
        mc.options.keyDown.setDown(false);
        mc.options.keyLeft.setDown(false);
        mc.options.keyRight.setDown(false);

        if (offset == -45.0f || offset == -135.0f) {
            mc.options.keyLeft.setDown(true);
        } else if (offset == 45.0f || offset == 135.0f) {
            mc.options.keyRight.setDown(true);
        } else if (offset == -90.0f) {
            mc.options.keyLeft.setDown(true);
        } else if (offset == 90.0f) {
            mc.options.keyRight.setDown(true);
        }
    }

    @Subscribe
    public void onPacketSend(PacketSendEvent event) {
        if (mc.player == null || mc.getConnection() == null) return;
        if (!buffering) return;

        Packet<?> packet = event.getPacket();

        if (packet instanceof ServerboundKeepAlivePacket) {
            event.setCancelled(true);
            return;
        }

        if (packet instanceof ServerboundPongPacket) {
            return;
        }

        packetBuffer.add(packet);
        event.setCancelled(true);
    }

    private void flushPackets() {
        if (mc.getConnection() != null) {
            for (Packet<?> packet : packetBuffer) {
                mc.getConnection().send(packet);
            }
        }

        packetBuffer.clear();
    }
}