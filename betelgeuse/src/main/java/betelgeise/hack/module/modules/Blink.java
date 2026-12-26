package betelgeise.hack.module.modules;

import com.google.common.eventbus.Subscribe;
import betelgeise.hack.event.PacketSendEvent;
import betelgeise.hack.module.Category;
import betelgeise.hack.module.Module;
import betelgeise.hack.utils.TimerUtil;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ServerboundKeepAlivePacket;
import net.minecraft.network.protocol.common.ServerboundPongPacket;

import java.util.concurrent.CopyOnWriteArrayList;

public final class Blink extends Module {

    private final CopyOnWriteArrayList<Packet<?>> packets = new CopyOnWriteArrayList<>();

    public Blink() {
        super("Blink", Category.PLAYER);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        packets.clear();
    }

    @Override
    public void onDisable() {
        if (mc.player != null && mc.getConnection() != null) {
            for (Packet<?> packet : packets) {
                mc.getConnection().send(packet);
            }
        }
        packets.clear();
        super.onDisable();
    }

    @Subscribe
    public void onPacketSend(PacketSendEvent event) {
        if (mc.player == null || mc.getConnection() == null) return;

        Packet<?> packet = event.getPacket();

        if (packet instanceof ServerboundKeepAlivePacket) {
            event.setCancelled(true);
            return;
        }

        if (packet instanceof ServerboundPongPacket) {
            return;
        }

        packets.add(packet);
        event.setCancelled(true);
    }
}