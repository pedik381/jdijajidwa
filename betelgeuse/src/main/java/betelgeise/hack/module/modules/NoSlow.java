package betelgeise.hack.module.modules;

import com.google.common.eventbus.Subscribe;

import betelgeise.hack.event.EventTick;
import betelgeise.hack.module.Category;
import betelgeise.hack.module.Module;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;

public class NoSlow extends Module {

	public NoSlow() {
		super("No Slow", Category.MOVE);
	}

	@Subscribe
	public void onT(EventTick e) {
		if (!mc.player.isUsingItem() && mc.player.tickCount % 4 == 0) {
            mc.player.connection.send(new ServerboundUseItemOnPacket(InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.ZERO, Direction.DOWN, BlockPos.ZERO, false), 0));
            mc.player.connection.send(new ServerboundPlayerCommandPacket(mc.player, ServerboundPlayerCommandPacket.Action.START_SPRINTING));
            if (mc.player.tickCount == 3) {
                    Vec3 motion = mc.player.getDeltaMovement();
                    mc.player.setDeltaMovement(motion.x, -0.0784000015258789, motion.z);
                }
            }
		}
	}