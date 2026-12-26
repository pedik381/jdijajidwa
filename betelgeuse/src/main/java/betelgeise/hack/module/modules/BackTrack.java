package betelgeise.hack.module.modules;

import com.google.common.eventbus.Subscribe;
import betelgeise.hack.event.EventUpdate;
import betelgeise.hack.event.PacketSendEvent;
import betelgeise.hack.module.Category;
import betelgeise.hack.module.Module;
import betelgeise.hack.settings.impl.BooleanSetting;
import betelgeise.hack.utils.TimerUtil;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;

import java.util.ArrayDeque;
import java.util.Queue;

public final class BackTrack extends Module {

    private final BooleanSetting onlyGround = new BooleanSetting("Only Ground", true);

    private final Queue<Packet<?>> packetQueue = new ArrayDeque<>();

    private final TimerUtil delayTimer = new TimerUtil();

    private boolean isSending = false;

    private static final long DELAY_MS = 50L;

    public BackTrack() {
        super("Backtrack", Category.FIGHT);
        addSettings(onlyGround);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        packetQueue.clear();
        delayTimer.reset();
        isSending = false;
    }

    @Override
    public void onDisable() {
        isSending = true;
        while (!packetQueue.isEmpty()) {
            Packet<?> packet = packetQueue.poll();
            if (packet != null && mc.getConnection() != null) {
                mc.getConnection().send(packet);
            }
        }
        isSending = false;
        delayTimer.reset();
        super.onDisable();
    }

    @Subscribe
    public void onPacketSend(PacketSendEvent event) {
        if (mc.player == null || mc.getConnection() == null) return;
        if (isSending) return;

        if (onlyGround.isEnabled() && !mc.player.onGround()) {
            return;
        }

        Packet<?> packet = event.getPacket();

        if (packet instanceof ServerboundMovePlayerPacket) {
            event.setCancelled(true);
            packetQueue.add(packet);

            if (packetQueue.size() == 1) {
                delayTimer.reset();
            }
        }
    }

    @Subscribe
    public void onUpdate(EventUpdate event) {
        if (mc.player == null || mc.getConnection() == null) return;

        if (!packetQueue.isEmpty() && delayTimer.hasTimeElapsed(DELAY_MS, true)) {
            isSending = true;
            Packet<?> packet = packetQueue.poll();
            if (packet != null) {
                mc.getConnection().send(packet);
            }
            isSending = false;

            if (!packetQueue.isEmpty()) {
                delayTimer.reset();
            }
        }
    }
}