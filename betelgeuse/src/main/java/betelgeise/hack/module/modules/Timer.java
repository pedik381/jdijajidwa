package betelgeise.hack.module.modules;

import com.google.common.eventbus.Subscribe;
import betelgeise.hack.event.EventMotion;
import betelgeise.hack.event.PacketReceiveEvent;
import betelgeise.hack.event.PacketSendEvent;
import betelgeise.hack.module.Category;
import betelgeise.hack.module.Module;
import betelgeise.hack.settings.impl.NumberSetting;
import betelgeise.hack.utils.MovementUtils;
import betelgeise.hack.utils.TimerUtil;
import betelgeise.hack.utils.a;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ServerboundPongPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

public class Timer extends Module {

    private final NumberSetting speed = new NumberSetting("Speed", 1.0, 10.0, 1.08, 0.01);
    // Убираем AbuseNCP и MicroRate — они не нужны и вредны для этой стратегии.

    private double motionX, motionY, motionZ;
    private boolean hasMorePacketsSetback;
    private long lastSetbackTime;

    public Timer() {
        super("Timer", Category.PLAYER);
        addSettings(speed);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        hasMorePacketsSetback = false;
        lastSetbackTime = 0;
    }

    @Override
    public void onDisable() {
        super.onDisable();
        TimerUtil.resetTimer();
        mc.timer.setSpeed(1.0f);
    }

    @Subscribe
    public void onMotion(EventMotion e) {
        if (mc.player == null) return;

        // Основное ускорение.
        mc.timer.setSpeed(speed.getValue().floatValue());
    }
}