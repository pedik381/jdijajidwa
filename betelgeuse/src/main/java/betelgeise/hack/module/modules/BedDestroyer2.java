package betelgeise.hack.module.modules;

import com.google.common.eventbus.Subscribe;

import betelgeise.hack.event.EventMotion;
import betelgeise.hack.event.EventUpdate;
import betelgeise.hack.module.Category;
import betelgeise.hack.module.Module;
import betelgeise.hack.settings.impl.NumberSetting;
import betelgeise.hack.utils.TimerUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.AirBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class BedDestroyer2 extends Module {

    public final NumberSetting range = new NumberSetting("Range", 10.5f, 15.0f, 0.1f, 0.1f);
    
    private BlockPos currentBedPos = null;
    private boolean isBreaking = false;
    private boolean secondPart = false;

    public BedDestroyer2() {
        super("BedDestroyer2", Category.PLAYER);
        addSettings(range);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        currentBedPos = null;
        isBreaking = false;
        secondPart = false;
    }

    @Override
    public void onDisable() {
        if (mc.gameMode != null && currentBedPos != null) {
            mc.gameMode.stopDestroyBlock();
        }
        TimerUtil.setTimer(1.0f);
        currentBedPos = null;
        isBreaking = false;
        secondPart = false;
        super.onDisable();
    }

    @Subscribe
    public void onM(EventMotion event) {
        if (mc.player == null || mc.level == null || mc.gameMode == null) return;

        if (isBlockUnder(2, false) && mc.player.getDeltaMovement().y < - 0.1) {
            mc.player.setDeltaMovement(mc.player.getDeltaMovement().x, 0.42, mc.player.getDeltaMovement().z);
            event.setOnGround(true);
        }

        if (event.isOnGround()) {
            mc.player.jumpFromGround();
        }

        if (currentBedPos != null) {
            BlockState state = mc.level.getBlockState(currentBedPos);
            if (state.getBlock() instanceof AirBlock) {
                mc.gameMode.stopDestroyBlock();
                currentBedPos = null;
                isBreaking = false;
                secondPart = false;
                toggle();
                return;
            }
        } else {
            currentBedPos = findBed();
            secondPart = false;
        }

        if (currentBedPos != null) {
            lookAtBlock(currentBedPos);

            if (!isBreaking) {
                mc.gameMode.startDestroyBlock(currentBedPos, Direction.DOWN);
                isBreaking = true;
            } else {
                mc.gameMode.continueDestroyBlock(currentBedPos, Direction.DOWN);
            }

            mc.player.swing(InteractionHand.MAIN_HAND);

            if (!secondPart) {
                BlockPos second = currentBedPos.offset(1, 0, 0);
                if (mc.level.getBlockState(second).getBlock() instanceof BedBlock) {
                    for (int i = 0; i < 3; i++) {
                        mc.gameMode.continueDestroyBlock(second, Direction.DOWN);
                    }
                }
                secondPart = true;
            }
        }
    }

    private boolean isBlockUnder(final double height, final boolean boundingBox) {
        if (boundingBox) {
            for (int offset = 0; offset < height; offset += 2) {
                AABB bb = mc.player.getBoundingBox().move(0, -offset, 0);
                if (!mc.level.getBlockCollisions(mc.player, bb).iterator().hasNext()) {
                    return true;
                }
            }
        } else {
            for (int offset = 0; offset < height; offset++) {
                BlockPos pos = mc.player.blockPosition().offset(0, -offset, 0);
                BlockState state = mc.level.getBlockState(pos);
                if (!state.isAir()) {
                    return true;
                }
            }
        }
        return false;
    }

    private BlockPos findBed() {
        float r = range.getValue().floatValue();
        BlockPos playerPos = mc.player.blockPosition();

        for (int x = (int) -r; x <= r; x++) {
            for (int y = (int) -r; y <= r; y++) {
                for (int z = (int) -r; z <= r; z++) {
                    BlockPos pos = playerPos.offset(x, y, z);
                    if (mc.player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= r * r) {
                        BlockState state = mc.level.getBlockState(pos);
                        if (state.getBlock() instanceof BedBlock) {
                            return pos;
                        }
                    }
                }
            }
        }
        return null;
    }

    private void lookAtBlock(BlockPos pos) {
        Vec3 eyesPos = mc.player.getEyePosition();
        double diffX = pos.getX() + 0.5 - eyesPos.x;
        double diffY = pos.getY() + 0.5 - eyesPos.y;
        double diffZ = pos.getZ() + 0.5 - eyesPos.z;

        double diffXZ = Math.sqrt(diffX * diffX + diffZ * diffZ);

        float yaw = (float) Math.toDegrees(Math.atan2(diffZ, diffX)) - 90.0F;
        float pitch = (float) -Math.toDegrees(Math.atan2(diffY, diffXZ));

        mc.player.setYRot(yaw);
        mc.player.setXRot(pitch);
        mc.player.yRotO = yaw;
        mc.player.xRotO = pitch;
    }
}