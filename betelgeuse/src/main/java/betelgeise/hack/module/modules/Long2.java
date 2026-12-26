package betelgeise.hack.module.modules;

import com.google.common.eventbus.Subscribe;
import betelgeise.hack.event.PacketReceiveEvent;
import betelgeise.hack.module.Category;
import betelgeise.hack.module.Module;
import betelgeise.hack.settings.impl.StringSetting;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.network.protocol.game.ClientboundMoveEntityPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.Deque;

public final class Long2 extends Module {

    public final StringSetting target = new StringSetting("Target", "2999iqNoPlay");

    private BufferedWriter writer;
    private File logFile;
    private int lastTargetId = -1;
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss.SSS");

    private long windowStart = 0L;
    private int windowPackets = 0;
    private double windowDeltaX = 0.0;
    private double windowDeltaZ = 0.0;
    private double windowDeltaY = 0.0;
    private int windowGroundFlags = 0;

    private long sessionStart = 0L;
    private int totalPackets = 0;
    private double totalDeltaX = 0.0;
    private double totalDeltaZ = 0.0;
    private double totalDeltaY = 0.0;
    private int totalGroundFlags = 0;
    private int totalWindows = 0;
    private double totalTimerByPackets = 0.0;
    private double totalTimerByDelta = 0.0;

    private final Deque<Double> recentTimers = new ArrayDeque<>();
    private final Deque<Double> recentGroundRatios = new ArrayDeque<>();
    private long lastSummaryTime = 0L;

    private double lastX = 0, lastY = 0, lastZ = 0;
    private boolean hasLastPos = false;

    public Long2() {
        super("Player Logger", Category.PLAYER);
        addSettings(target);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        try {
            File dir = new File(mc.gameDirectory, "playerlogs");
            if (!dir.exists()) dir.mkdirs();
            logFile = new File(dir, target.getString() + "_" + System.currentTimeMillis() + ".txt");
            writer = new BufferedWriter(new FileWriter(logFile, true));
            sessionStart = System.currentTimeMillis();
            lastSummaryTime = sessionStart;
            windowStart = sessionStart;
            logLine("=== PLAYER LOGGER STARTED ===");
            logLine("Target: " + target.getString());
            logLine("File: " + logFile.getAbsolutePath());
            logLine("Started at: " + LocalDateTime.now());
            logLine("=============================");
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    @Override
    public void onDisable() {
        if (writer != null) {
            long elapsed = System.currentTimeMillis() - sessionStart;
            logLine("");
            logLine("=== SESSION ENDED ===");
            logLine("Duration: " + elapsed + " ms");
            logLine("Total packets: " + totalPackets);
            logLine("Total windows: " + totalWindows);
            if (totalWindows > 0) {
                logLine(String.format("Average timer(packets)=%.3f", totalTimerByPackets / totalWindows));
                logLine(String.format("Average timer(delta)=%.3f", totalTimerByDelta / totalWindows));
                logLine(String.format("Average onGroundRatio=%.3f", totalGroundFlags * 1.0 / Math.max(1, totalPackets)));
                logLine("Verdict: " + buildVerdict(
                        totalTimerByPackets / totalWindows,
                        totalTimerByDelta / totalWindows,
                        totalGroundFlags * 1.0 / Math.max(1, totalPackets)));
            }
            logLine("=====================");
            try {
                writer.close();
            } catch (IOException e) {
                e.printStackTrace();
            }
            writer = null;
        }
        super.onDisable();
    }

    private void logLine(String s) {
        if (writer == null) return;
        try {
            writer.write("[" + LocalDateTime.now().format(TIME_FMT) + "] " + s);
            writer.newLine();
            writer.flush();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private String buildVerdict(double timerPackets, double timerDelta, double groundRatio) {
        StringBuilder sb = new StringBuilder();
        if (timerPackets >= 1.05) {
            sb.append("TIMER(").append(String.format("%.2f", timerPackets)).append("x) ");
        } else {
            sb.append("NO_TIMER ");
        }
        if (Math.abs(timerDelta - timerPackets) > 0.3 && timerDelta > 1.05) {
            sb.append("| SPEED_BOOST(").append(String.format("%.2f", timerDelta)).append("x) ");
        }
        if (groundRatio > 0.05 && groundRatio < 0.9) {
            sb.append("| FAKE_ONGROUND(").append(String.format("%.0f%%", groundRatio * 100)).append(") ");
        } else if (groundRatio >= 0.9) {
            sb.append("| GROUNDED ");
        }
        return sb.toString().trim();
    }

    private int resolveTargetId() {
        if (mc.level == null) return -1;
        String name = target.getString();
        for (AbstractClientPlayer p : mc.level.players()) {
            if (p.getName().getString().equalsIgnoreCase(name)) {
                return p.getId();
            }
        }
        return -1;
    }

    private double estimateTimerByPackets(long elapsedMs) {
        if (elapsedMs <= 0) return 0;
        double packetsPerSec = windowPackets * 1000.0 / elapsedMs;
        return packetsPerSec / 20.0;
    }

    private double estimateTimerByDelta() {
        if (windowPackets == 0) return 0;
        double avgX = windowDeltaX / windowPackets;
        double avgZ = windowDeltaZ / windowPackets;
        double horizontal = Math.sqrt(avgX * avgX + avgZ * avgZ);
        return horizontal / 0.28;
    }

    private void flushWindow() {
        long now = System.currentTimeMillis();
        long elapsed = now - windowStart;
        if (elapsed < 1000 || windowPackets < 5) return;

        double timerByPackets = estimateTimerByPackets(elapsed);
        double timerByDelta = estimateTimerByDelta();
        double groundRatio = windowGroundFlags * 1.0 / windowPackets;

        logLine(String.format(
                "WINDOW elapsed=%dms packets=%d | timer(packets)=%.2f | timer(delta)=%.2f | onGroundRatio=%.2f | verdict=%s",
                elapsed, windowPackets, timerByPackets, timerByDelta, groundRatio,
                buildVerdict(timerByPackets, timerByDelta, groundRatio)
        ));

        recentTimers.addLast(timerByPackets);
        if (recentTimers.size() > 5) recentTimers.removeFirst();
        recentGroundRatios.addLast(groundRatio);
        if (recentGroundRatios.size() > 5) recentGroundRatios.removeFirst();

        totalWindows++;
        totalTimerByPackets += timerByPackets;
        totalTimerByDelta += timerByDelta;

        if (now - lastSummaryTime >= 5000L && recentTimers.size() >= 3) {
            lastSummaryTime = now;
            double avgT = average(recentTimers);
            double avgG = average(recentGroundRatios);
            logLine(String.format(
                    "SUMMARY(last5s) avgTimer=%.2f avgGround=%.2f verdict=%s",
                    avgT, avgG, buildVerdict(avgT, avgT, avgG)
            ));
        }

        windowStart = now;
        windowPackets = 0;
        windowDeltaX = windowDeltaY = windowDeltaZ = 0;
        windowGroundFlags = 0;
    }

    private double average(Deque<Double> d) {
        if (d.isEmpty()) return 0;
        double s = 0;
        for (double v : d) s += v;
        return s / d.size();
    }

    @Subscribe
    public void onPacketReceive(PacketReceiveEvent event) {
        if (mc.player == null || mc.level == null || writer == null) return;

        int id = resolveTargetId();
        if (id == -1) {
            if (lastTargetId != -1) {
                logLine("Target left view (was entityId=" + lastTargetId + ")");
                lastTargetId = -1;
                hasLastPos = false;
            }
            return;
        }

        if (id != lastTargetId) {
            logLine("Target found: " + target.getString() + " entityId=" + id);
            lastTargetId = id;
            hasLastPos = false;
        }

        Object packet = event.getPacket();

        if (packet instanceof ClientboundMoveEntityPacket.Pos pos) {
            if (pos.getEntity(mc.level) == null || pos.getEntity(mc.level).getId() != id) return;
            double dx = pos.getXa(), dy = pos.getYa(), dz = pos.getZa();
            logLine("MovePos dx=" + dx + " dy=" + dy + " dz=" + dz + " onGround=" + pos.isOnGround());
            accumulate(dx, dy, dz, pos.isOnGround());
        } else if (packet instanceof ClientboundMoveEntityPacket.PosRot posRot) {
            if (posRot.getEntity(mc.level) == null || posRot.getEntity(mc.level).getId() != id) return;
            double dx = posRot.getXa(), dy = posRot.getYa(), dz = posRot.getZa();
            logLine("MovePosRot dx=" + dx + " dy=" + dy + " dz=" + dz
                    + " yaw=" + posRot.getyRot() + " pitch=" + posRot.getxRot()
                    + " onGround=" + posRot.isOnGround());
            accumulate(dx, dy, dz, posRot.isOnGround());
        } else if (packet instanceof ClientboundMoveEntityPacket.Rot rot) {
            if (rot.getEntity(mc.level) == null || rot.getEntity(mc.level).getId() != id) return;
            logLine("MoveRot yaw=" + rot.getyRot() + " pitch=" + rot.getxRot()
                    + " onGround=" + rot.isOnGround());
            accumulate(0, 0, 0, rot.isOnGround());
        } else if (packet instanceof ClientboundTeleportEntityPacket tp) {
            if (tp.id() != id) return;
            double x = tp.change().position().x;
            double y = tp.change().position().y;
            double z = tp.change().position().z;
            logLine("Teleport x=" + x + " y=" + y + " z=" + z
                    + " yaw=" + tp.change().yRot() + " pitch=" + tp.change().xRot()
                    + " onGround=" + tp.onGround());
            if (hasLastPos) {
                accumulate(x - lastX, y - lastY, z - lastZ, tp.onGround());
            }
            lastX = x; lastY = y; lastZ = z; hasLastPos = true;
        } else if (packet instanceof ClientboundSetEntityMotionPacket motion) {
            if (motion.getId() != id) return;
            logLine("Velocity vx=" + motion.getXa() + " vy=" + motion.getYa() + " vz=" + motion.getZa());
        }

        flushWindow();
    }

    private void accumulate(double dx, double dy, double dz, boolean onGround) {
        windowPackets++;
        windowDeltaX += dx;
        windowDeltaY += dy;
        windowDeltaZ += dz;
        if (onGround) windowGroundFlags++;

        totalPackets++;
        totalDeltaX += dx;
        totalDeltaY += dy;
        totalDeltaZ += dz;
        if (onGround) totalGroundFlags++;
    }
}