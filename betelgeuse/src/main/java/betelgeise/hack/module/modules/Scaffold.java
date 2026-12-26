package betelgeise.hack.module.modules;

import com.google.common.eventbus.Subscribe;

import betelgeise.hack.event.EventFreeLook;
import betelgeise.hack.event.EventMotion;
import betelgeise.hack.module.Category;
import betelgeise.hack.module.Module;
import betelgeise.hack.utils.a;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.List;

public final class Scaffold extends Module {

    private BlockData blockData;
    private final List<net.minecraft.world.level.block.Block> invalid = Arrays.asList(
            Blocks.AIR,
            Blocks.WATER,
            Blocks.FIRE,
            Blocks.LAVA
    );
    private float savedYaw;
    private float savedPitch;
    private float lockedYaw = Float.NaN; // Зафиксированное/округленное направление

    public Scaffold() {
        super("Scaffold", Category.MOVE);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        if (mc.player != null) {
            savedYaw = mc.player.getYRot();
            savedPitch = mc.player.getXRot();
            lockedYaw = Float.NaN;
        }
        blockData = null;
    }

    @Override
    public void onDisable() {
        super.onDisable();
        if (mc.player != null) {
            mc.player.setYRot(EventFreeLook.getFreeCameraYaw());
            mc.player.setXRot(EventFreeLook.getFreeCameraPitch());
        }
        EventFreeLook.disable();
        blockData = null;
        lockedYaw = Float.NaN;
    }

    @Subscribe
    public void onMotion(EventMotion event) {
        if (mc.player == null || mc.level == null) return;
        EventFreeLook.enable(savedYaw, savedPitch);
        
        if (mc.player.onGround()) {
            mc.player.setSprinting(true);
            a.motionY(0.4234f);
        }

        if (event.isPre()) {
            blockData = null;

            if (!mc.player.isShiftKeyDown()) {
                BlockPos blockBelow = new BlockPos(
                        (int) Math.floor(mc.player.getX()),
                        (int) Math.floor(mc.player.getY() - 1.0),
                        (int) Math.floor(mc.player.getZ())
                );

                if (mc.level.getBlockState(blockBelow).is(Blocks.AIR)) {
                    blockData = getBlockData(blockBelow);
                    if (blockData != null) {
                        float[] rotations = aimAtLocation(
                                blockData.position.getX() + 0.5,
                                blockData.position.getY() + 0.5,
                                blockData.position.getZ() + 0.5,
                                blockData.face
                        );
                        
                        // Округляем полученный yaw до 45 градусов с защитой от дерганья (гистерезис)
                        float rawYaw = EventFreeLook.getFreeCameraYaw() - 180;
                        float snappedYaw = Math.round(rawYaw / 45.0f) * 45.0f;

                        if (Float.isNaN(lockedYaw) || Math.abs(Mth.wrapDegrees(rawYaw - lockedYaw)) > 22.5f) {
                            lockedYaw = snappedYaw;
                        }

                        mc.player.setYRot(lockedYaw);
                        mc.player.setXRot(rotations[1]);
                    }
                }
            }
        } else if (event.isPost() && blockData != null) {
            int originalSlot = mc.player.getInventory().selected;
            int blockSlot = -1;

            for (int i = 0; i < 9; i++) {
                ItemStack stack = mc.player.getInventory().getItem(i);
                if (!stack.isEmpty() && stack.getItem() instanceof BlockItem) {
                    blockSlot = i;
                    break;
                }
            }

            if (blockSlot == -1) return;

            mc.player.getInventory().selected = blockSlot;

            Vec3 hitVec = new Vec3(
                    blockData.position.getX() + 0.5 + blockData.face.getStepX() * 0.5,
                    blockData.position.getY() + 0.5 + blockData.face.getStepY() * 0.5,
                    blockData.position.getZ() + 0.5 + blockData.face.getStepZ() * 0.5
            );

            BlockHitResult hitResult = new BlockHitResult(hitVec, blockData.face, blockData.position, false);

            if (!mc.player.onGround()) {
                mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hitResult);
                mc.player.swing(InteractionHand.MAIN_HAND);
            }

            mc.player.getInventory().selected = originalSlot;
        }
    }

    private BlockData getBlockData(BlockPos pos) {
        if (mc.options.keyJump.isDown() && !invalid.contains(mc.level.getBlockState(pos.below()).getBlock())) {
            return new BlockData(pos.below(), Direction.UP);
        }
        if (invalid.contains(mc.level.getBlockState(pos.west()).getBlock())) {
            if (invalid.contains(mc.level.getBlockState(pos.east()).getBlock())) {
                if (invalid.contains(mc.level.getBlockState(pos.north()).getBlock())) {
                    if (invalid.contains(mc.level.getBlockState(pos.south()).getBlock())) {
                        return null;
                    } else {
                        return new BlockData(pos.south(), Direction.NORTH);
                    }
                } else {
                    return new BlockData(pos.north(), Direction.SOUTH);
                }
            } else {
                return new BlockData(pos.east(), Direction.WEST);
            }
        } else {
            return new BlockData(pos.west(), Direction.EAST);
        }
    }

    private float[] aimAtLocation(double x, double y, double z, Direction facing) {
        double diffX = x + (double) facing.getStepX() * 0.25 - mc.player.getX();
        double diffY = y + (double) facing.getStepY() * 0.25 - (mc.player.getY() + mc.player.getEyeHeight());
        double diffZ = z + (double) facing.getStepZ() * 0.25 - mc.player.getZ();

        double dist = Math.sqrt(diffX * diffX + diffZ * diffZ);

        float yaw = (float) (Math.atan2(diffZ, diffX) * 180.0 / Math.PI) - 90.0F;
        float pitch = (float) (-(Math.atan2(diffY, dist) * 180.0 / Math.PI));

        return new float[]{
                mc.player.getYRot() + Mth.wrapDegrees(yaw - mc.player.getYRot()),
                mc.player.getXRot() + Mth.wrapDegrees(pitch - mc.player.getXRot())
        };
    }

    private static class BlockData {
        private final BlockPos position;
        private final Direction face;

        public BlockData(BlockPos position, Direction face) {
            this.position = position;
            this.face = face;
        }
    }
}