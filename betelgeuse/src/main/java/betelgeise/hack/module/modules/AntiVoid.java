package betelgeise.hack.module.modules;

import betelgeise.hack.module.Module;
import betelgeise.hack.module.Category;
import betelgeise.hack.settings.impl.NumberSetting;
import betelgeise.hack.event.EventMotion;

import com.google.common.eventbus.Subscribe;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.world.level.block.AirBlock;

public class AntiVoid extends Module {

    public NumberSetting fallDist = new NumberSetting("Fall Distance", 1.0, 10.0, 3.0, 0.5);

    private boolean hasSafePos = false;
    private double safeX, safeY, safeZ;

    public AntiVoid() {
        super("AntiVoid", Category.MOVE);
        addSettings(fallDist);
    }

    @Subscribe
    public void onMotion(EventMotion event) {
        if (mc.player == null || mc.level == null) return;
        if (!event.isPre()) return;

        // Запоминаем последнюю позицию на твёрдой земле
        if (mc.player.onGround() && !isAboveVoid()) {
            safeX = mc.player.getX();
            safeY = mc.player.getY();
            safeZ = mc.player.getZ();
            hasSafePos = true;
        }

        // Падаем в пустоту — телепорт обратно на землю (Bounce-style)
        if (hasSafePos && isAboveVoid() && mc.player.getFd() >= fallDist.getValue()) {
            double curX = mc.player.getX();
            double curY = mc.player.getY();
            double curZ = mc.player.getZ();

            // Спам пакетов: "поднимаемся" от текущей пустоты до безопасной позиции
            int steps = 50;
            for (int i = 0; i <= steps; i++) {
                double t = (double) i / steps;
                double px = curX + (safeX - curX) * t;
                double py = curY + (safeY - curY) * t;
                double pz = curZ + (safeZ - curZ) * t;
                boolean ground = (i == steps); // последний пакет — на земле
                mc.getConnection().send(
                        new ServerboundMovePlayerPacket.Pos(px, py, pz, ground, false)
                );
            }

            // Клиентский телепорт обратно на землю
            mc.player.setPos(safeX, safeY, safeZ);
            mc.player.setDeltaMovement(0, 0, 0);
        }
    }

    private boolean isAboveVoid() {
        int minY = mc.level.getHeight();
        int playerBlockY = BlockPos.containing(mc.player.getX(), mc.player.getY(), mc.player.getZ()).getY();
        for (int y = playerBlockY - 1; y >= minY; y--) {
            BlockPos pos = BlockPos.containing(mc.player.getX(), y, mc.player.getZ());
            if (!(mc.level.getBlockState(pos).getBlock() instanceof AirBlock)) return false;
        }
        return true;
    }

    @Override
    public void onEnable() {
        hasSafePos = false;
        super.onEnable();
    }
}