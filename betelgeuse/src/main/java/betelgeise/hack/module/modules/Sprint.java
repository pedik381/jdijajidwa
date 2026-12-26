package betelgeise.hack.module.modules;

import com.google.common.eventbus.Subscribe;

import betelgeise.hack.b;
import betelgeise.hack.event.EventTick;
import betelgeise.hack.module.Category;
import betelgeise.hack.module.Module;
import betelgeise.hack.utils.MovementUtils;

public class Sprint extends Module {

    public Sprint() {
        super("Sprint", Category.MOVE);
    }

    @Subscribe
    public void onTick(EventTick e) {
        if (mc.player == null) return;        
        Scaffold scaffold = b.instance.manager.getModule(Scaffold.class);
        if (scaffold != null && scaffold.enable) {
            return;
        }
        if(MovementUtils.isMoving()) {
        mc.options.keySprint.setDown(true);
        }
    }

    @Override
    public void onDisable() {
        if (mc.player == null) return;

        mc.options.keySprint.setDown(false);
        super.onDisable();
    }
}
