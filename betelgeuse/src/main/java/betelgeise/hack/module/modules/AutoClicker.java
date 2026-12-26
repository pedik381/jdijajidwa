package betelgeise.hack.module.modules;

import com.google.common.eventbus.Subscribe;
import betelgeise.hack.event.EventMotion;
import betelgeise.hack.module.Category;
import betelgeise.hack.module.Module;
import betelgeise.hack.settings.impl.BooleanSetting;
import betelgeise.hack.utils.TimerUtil;
import net.minecraft.world.item.Items;
import java.util.Random;

public final class AutoClicker extends Module {

    private final BooleanSetting requireMouseDown = new BooleanSetting("Require Mouse Down", true);
    private final BooleanSetting weaponOnly = new BooleanSetting("Weapon Only", true);
    private final BooleanSetting breakCheck = new BooleanSetting("Break Check", false);

    private final TimerUtil clickTimer = new TimerUtil();
    private final Random random = new Random();
    
    private long nextClickDelay = 80L;

    public AutoClicker() {
        super("AutoClicker", Category.FIGHT);
        addSettings(requireMouseDown, weaponOnly, breakCheck);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        clickTimer.reset();
        updateNextDelay();
    }

    @Subscribe
    public void onMotion(EventMotion event) {
        if (mc.player == null || mc.level == null || mc.getConnection() == null) return;
        if (requireMouseDown.isEnabled() && !mc.options.keyAttack.isDown()) {
            return;
        }
        if (breakCheck.isEnabled() && mc.gameMode.isDestroying()) {
            return;
        }
        if (weaponOnly.isEnabled() && !isHoldingWeapon()) {
            return;
        }
        if (clickTimer.hasTimeElapsed(nextClickDelay, true)) {
            performLegitClick();
            updateNextDelay();
        }
    }

    private void performLegitClick() {
        	mc.startAttack();
        }
    

    private void updateNextDelay() {
        double targetCps = 30.2 + (random.nextDouble() * 2.5 - 1.25);
        double gaussianJitter = random.nextGaussian() * 12.0; 
        double fatigueWave = Math.sin(System.currentTimeMillis() / 750.0) * 3.5;
        double delayMs = (1000.0 / targetCps) + gaussianJitter + fatigueWave;
        nextClickDelay = (long) Math.clamp(delayMs, 55L, 150L);
    }

    private boolean isHoldingWeapon() {
        if (mc.player == null) return false;
        var item = mc.player.getMainHandItem().getItem();
        return item == Items.NETHERITE_SWORD || item == Items.DIAMOND_SWORD || 
               item == Items.IRON_SWORD || item == Items.STONE_SWORD || item == Items.WOODEN_SWORD ||
               item == Items.NETHERITE_AXE || item == Items.DIAMOND_AXE || item == Items.MACE;
    }

    @Override
    public void onDisable() {
        super.onDisable();
        clickTimer.reset();
    }
}