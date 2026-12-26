package betelgeise.hack.module.modules;

import com.google.common.eventbus.Subscribe;
import betelgeise.hack.event.EventUpdate;
import betelgeise.hack.module.Category;
import betelgeise.hack.module.Module;
import betelgeise.hack.utils.TimerUtil;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.InteractionHand;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

public class BowFly extends Module {

    private int bowTicks;

    public BowFly() {
        super("Bow Fly", Category.MOVE);
    }

    @Override
    public void onEnable() {
        bowTicks = 0;
        super.onEnable();
    }

    @Override
    public void onDisable() {
        TimerUtil.setTimer(1.0f);
        super.onDisable();
    }

    @Subscribe
    public void onUpdate(EventUpdate event) {
        if (mc.player == null) {
            return;
        }

        TimerUtil.setTimer(0.2f);
        ItemStack stack = mc.player.getMainHandItem();

        if (!stack.isEmpty() && stack.is(Items.BOW)) {
            bowTicks++;
            if (bowTicks >= 4) {
                mc.player.connection.send(new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.RELEASE_USE_ITEM, BlockPos.ZERO, Direction.DOWN));
                bowTicks = 0;
            } else {
                mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
            }
        }
    }
}
