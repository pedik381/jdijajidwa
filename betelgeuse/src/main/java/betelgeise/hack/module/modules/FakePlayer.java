package betelgeise.hack.module.modules;

import com.google.common.eventbus.Subscribe;
import betelgeise.hack.event.EventUpdate;
import betelgeise.hack.module.Category;
import betelgeise.hack.module.Module;
import betelgeise.hack.settings.impl.BooleanSetting;
import betelgeise.hack.settings.impl.ModeSetting;
import betelgeise.hack.settings.impl.NumberSetting;
import betelgeise.hack.utils.FakePlayerEntity;

public class FakePlayer extends Module {

    private final ModeSetting  name        = new ModeSetting("Name", "Dummy", "Dummy", "Target", "Bot");
    private final NumberSetting health     = new NumberSetting("Health", 20.0, 20.0, 1.0, 1.0);
    private final BooleanSetting copyInv   = new BooleanSetting("Copy Inv", true);
    private final BooleanSetting immortal  = new BooleanSetting("Immortal", true);

    private final ModeSetting  moveMode   = new ModeSetting("Move Mode",
            "Strafe", "Static", "Strafe", "Jump", "Random");
    private final NumberSetting moveSpeed  = new NumberSetting("Move Speed", 0.22, 0.5, 0.05, 0.01);
    private final NumberSetting jumpDelay  = new NumberSetting("Jump Delay", 40.0, 120.0, 10.0, 5.0);

    private FakePlayerEntity fakePlayer;

    public FakePlayer() {
        super("FakePlayer", Category.FIGHT);
        addSettings(name, health, copyInv, immortal, moveMode, moveSpeed, jumpDelay);
    }

    @Subscribe
    public void onUpdate(EventUpdate e) {
        if (mc.player == null || mc.level == null) return;

        if (fakePlayer != null && (fakePlayer.isRemoved() || fakePlayer.level() != mc.level)) {
            fakePlayer = null;
        }
        if (fakePlayer == null) {
            spawnFakePlayer();
        }
    }

    private void spawnFakePlayer() {
        if (mc.player == null || mc.level == null) return;

        fakePlayer = new FakePlayerEntity(
                mc.level,
                name.getMode(),
                health.getValue().floatValue(),
                copyInv.isEnabled(),
                immortal.isEnabled(),
                moveMode.getMode(),
                moveSpeed.getValue().floatValue(),
                jumpDelay.getValue().intValue()
        );

        fakePlayer.setPos(mc.player.getX(), mc.player.getY(), mc.player.getZ());
        fakePlayer.setYRot(mc.player.getYRot());
        fakePlayer.setXRot(mc.player.getXRot());
        fakePlayer.setYHeadRot(mc.player.getYHeadRot());

        fakePlayer.spawn();
    }

    private void despawnFakePlayer() {
        if (fakePlayer == null) return;
        fakePlayer.despawn();
        fakePlayer = null;
    }

    @Override
    public void onEnable() {
        if (mc.player != null && mc.level != null) {
            spawnFakePlayer();
        }
        super.onEnable();
    }

    @Override
    public void onDisable() {
        despawnFakePlayer();
        super.onDisable();
    }

    public FakePlayerEntity getFakePlayer() {
        return fakePlayer;
    }
}