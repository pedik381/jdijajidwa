package betelgeise.hack.module.modules;

import com.google.common.eventbus.Subscribe;
import betelgeise.hack.event.EventTick;
import betelgeise.hack.module.Category;
import betelgeise.hack.module.Module;
import betelgeise.hack.settings.impl.NumberSetting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class BedDestroyer extends Module {

    private final NumberSetting range = new NumberSetting("Range", 10.0, 30.0, 0.0, 1.0);
    private final NumberSetting attackRange = new NumberSetting("Attack Range", 2.0, 6.0, 2.0, 0.5);
    private final NumberSetting minSpeed = new NumberSetting("Min Speed", 50.0, 50.0, 1.0, 1.0);
    private final NumberSetting maxSpeed = new NumberSetting("Max Speed", 100.0, 100.0, 1.0, 1.0);

    private BlockPos targetBedPos = null;

    public BedDestroyer() {
        super("Bed Destroyer", Category.PLAYER);
        addSettings(range, attackRange, minSpeed, maxSpeed);
    }

    @Subscribe
    public void onTick(EventTick event) {
        if (mc.player == null || mc.level == null)
            return;

        stopAttack();

        Player targetEnemy = findTargetEnemy();

        if (targetEnemy != null) {
            pushEnemyWithWTap(targetEnemy);
            return;
        }

        targetBedPos = findTargetBed();

        if (targetBedPos == null) {
            stopMovement();
            toggle();
            return;
        }

        BlockState bedState = mc.level.getBlockState(targetBedPos);

        if (bedState.isAir() || !(bedState.getBlock() instanceof BedBlock)) {
            stopMovement();
            toggle();
            return;
        }

        BlockPos pathBlock = findPathBlock(targetBedPos);

        if (pathBlock == null) {
            stopMovement();
            return;
        }

        if (pathBlock.equals(targetBedPos)) {
            destroyTargetBlock(targetBedPos);
            return;
        }

        if (tryBuildProtectionBox(targetBedPos)) {
            return;
        }

        destroyTargetBlock(pathBlock);
    }

    private Player findTargetEnemy() {
        Player nearest = null;
        double maxDistSqr = attackRange.getValue() * attackRange.getValue();

        for (Player player : mc.level.players()) {
            if (player == mc.player || !player.isAlive() || player.isSpectator())
                continue;

            double distSqr = mc.player.distanceToSqr(player);

            if (distSqr <= maxDistSqr) {
                maxDistSqr = distSqr;
                nearest = player;
            }
        }

        return nearest;
    }

    private Player getEnemyInBox(AABB blockBox) {
        for (Player player : mc.level.players()) {
            if (player == mc.player || !player.isAlive() || player.isSpectator())
                continue;

            if (player.getBoundingBox().intersects(blockBox))
                return player;
        }

        return null;
    }

    private void pushEnemyWithWTap(Player enemy) {
        equipBestWeapon();

        boolean aligned = rotateTo(enemy.getEyePosition());

        if (aligned) {
            if (mc.player.isSprinting()) {
                mc.player.setSprinting(false);

                if (mc.options != null && mc.options.keyUp != null)
                    mc.options.keyUp.setDown(false);
            } else if (mc.options != null && mc.options.keyUp != null) {
                mc.options.keyUp.setDown(true);
            }

            if (mc.player.getAttackStrengthScale(0.5F) >= 0.9F && mc.gameMode != null) {
                mc.gameMode.attack(mc.player, enemy);
                mc.player.swing(InteractionHand.MAIN_HAND);
                mc.player.setSprinting(true);
            }
        }
    }

    private void equipBestWeapon() {
        int bestSlot = -1;
        double maxDamage = -1.0;

        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getItem(i);

            if (stack.isEmpty())
                continue;

            if (stack.getItem() instanceof SwordItem || stack.getItem() instanceof AxeItem) {
                double damage = getWeaponScore(stack);

                if (damage > maxDamage) {
                    maxDamage = damage;
                    bestSlot = i;
                }
            }
        }

        if (bestSlot != -1)
            mc.player.getInventory().selected = bestSlot;
    }

    private double getWeaponScore(ItemStack stack) {
        String name = stack.getItem().toString().toLowerCase();
        double base = 0.0;

        if (stack.getItem() instanceof SwordItem)
            base = 10.0;
        else if (stack.getItem() instanceof AxeItem)
            base = 5.0;

        if (name.contains("netherite"))
            return base + 5.0;
        if (name.contains("diamond"))
            return base + 4.0;
        if (name.contains("iron"))
            return base + 3.0;
        if (name.contains("stone"))
            return base + 2.0;
        if (name.contains("golden"))
            return base + 1.5;
        if (name.contains("wooden"))
            return base + 1.0;

        return base;
    }

    private void destroyTargetBlock(BlockPos pos) {
        BlockState state = mc.level.getBlockState(pos);

        equipBestTool(state);

        Vec3 targetVec = getBestTargetVec(pos);

        boolean aligned = rotateTo(targetVec);

        updateMovement(aligned);

        if (!aligned || mc.gameMode == null) {
            stopAttack();
            return;
        }

        Vec3 eyePos = mc.player.getEyePosition();
        Vec3 lookVec = mc.player.getViewVector(1.0F);

        Vec3 reachVec = eyePos.add(
                lookVec.x * range.getValue(),
                lookVec.y * range.getValue(),
                lookVec.z * range.getValue()
        );

        BlockHitResult crosshairTrace = mc.level.clip(
                new net.minecraft.world.level.ClipContext(
                        eyePos,
                        reachVec,
                        net.minecraft.world.level.ClipContext.Block.COLLIDER,
                        net.minecraft.world.level.ClipContext.Fluid.NONE,
                        mc.player
                )
        );

        if (crosshairTrace.getType() == HitResult.Type.BLOCK) {
            BlockPos hitPos = crosshairTrace.getBlockPos();

            if (hitPos.equals(pos) || hitPos.equals(targetBedPos)) {
                mc.options.keyAttack.setDown(true);
            }
        }
    }

    private Vec3 getBestTargetVec(BlockPos pos) {
        Vec3 eyePos = mc.player.getEyePosition();
        Vec3 bestPoint = null;
        double minDistance = Double.MAX_VALUE;

        double[] xSteps = new double[]{
                0.08, 0.2, 0.35, 0.5, 0.65, 0.8, 0.92
        };

        double[] ySteps = new double[]{
                0.08, 0.2, 0.35, 0.5, 0.65, 0.8, 0.92
        };

        double[] zSteps = new double[]{
                0.08, 0.2, 0.35, 0.5, 0.65, 0.8, 0.92
        };

        for (double yOff : ySteps) {
            for (double xOff : xSteps) {
                for (double zOff : zSteps) {
                    Vec3 candidate = new Vec3(
                            pos.getX() + xOff,
                            pos.getY() + yOff,
                            pos.getZ() + zOff
                    );

                    BlockHitResult trace = mc.level.clip(
                            new net.minecraft.world.level.ClipContext(
                                    eyePos,
                                    candidate,
                                    net.minecraft.world.level.ClipContext.Block.COLLIDER,
                                    net.minecraft.world.level.ClipContext.Fluid.NONE,
                                    mc.player
                            )
                    );

                    if (trace.getType() == HitResult.Type.BLOCK &&
                            trace.getBlockPos().equals(pos)) {

                        double dist = eyePos.distanceToSqr(candidate);

                        if (dist < minDistance) {
                            minDistance = dist;
                            bestPoint = candidate;
                        }
                    }
                }
            }
        }

        if (bestPoint != null)
            return bestPoint;

        double clampX = Math.max(
                pos.getX() + 0.05,
                Math.min(pos.getX() + 0.95, eyePos.x)
        );

        double clampY = Math.max(
                pos.getY() + 0.05,
                Math.min(pos.getY() + 0.95, eyePos.y)
        );

        double clampZ = Math.max(
                pos.getZ() + 0.05,
                Math.min(pos.getZ() + 0.95, eyePos.z)
        );

        return new Vec3(clampX, clampY, clampZ);
    }

    private void updateMovement(boolean aligned) {
        if (mc.options == null)
            return;

        if (aligned) {
            mc.options.keyUp.setDown(true);

            if (mc.player.horizontalCollision && mc.player.onGround()) {
                Direction dir = Direction.fromYRot(mc.player.getYRot());

                BlockPos playerPos = mc.player.blockPosition();
                BlockPos frontFeet = playerPos.relative(dir);
                BlockPos frontHead = frontFeet.above();
                BlockPos playerHeadAbove = playerPos.above(2);

                BlockState frontFeetState = mc.level.getBlockState(frontFeet);
                BlockState frontHeadState = mc.level.getBlockState(frontHead);

                boolean canStepUp =
                        isObstacle(frontFeet, frontFeetState)
                                && !isObstacle(frontHead, frontHeadState)
                                && !isObstacle(
                                playerHeadAbove,
                                mc.level.getBlockState(playerHeadAbove)
                        );

                if (canStepUp)
                    mc.player.jumpFromGround();
            }
        } else {
            mc.options.keyUp.setDown(false);
        }
    }

    private void stopMovement() {
        if (mc.options != null) {
            if (mc.options.keyUp != null)
                mc.options.keyUp.setDown(false);

            if (mc.options.keyDown != null)
                mc.options.keyDown.setDown(false);

            if (mc.options.keyLeft != null)
                mc.options.keyLeft.setDown(false);

            if (mc.options.keyRight != null)
                mc.options.keyRight.setDown(false);

            if (mc.options.keyJump != null)
                mc.options.keyJump.setDown(false);
        }
    }

    private void stopAttack() {
        if (mc.options != null && mc.options.keyAttack != null)
            mc.options.keyAttack.setDown(false);
    }

    private void moveAwayFrom(BlockPos pos) {
        Vec3 playerPos = mc.player.position();
        Vec3 blockCenter = Vec3.atCenterOf(pos);

        double dx = playerPos.x - blockCenter.x;
        double dz = playerPos.z - blockCenter.z;

        float moveYaw = (float) (Math.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0F;

        float playerYaw = mc.player.getYRot();
        float diffYaw = wrapDegrees(moveYaw - playerYaw);

        stopMovement();

        if (diffYaw >= -45.0F && diffYaw <= 45.0F) {
            mc.options.keyUp.setDown(true);
        } else if (diffYaw > 45.0F && diffYaw < 135.0F) {
            mc.options.keyLeft.setDown(true);
        } else if (diffYaw < -45.0F && diffYaw > -135.0F) {
            mc.options.keyRight.setDown(true);
        } else {
            mc.options.keyDown.setDown(true);
        }
    }

    private void equipBestTool(BlockState state) {
        if (state.isAir())
            return;

        int bestSlot = -1;
        double maxDestroySpeed = 1.0;

        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getItem(i);

            if (stack.isEmpty())
                continue;

            double speed = stack.getDestroySpeed(state);

            if (speed > maxDestroySpeed) {
                maxDestroySpeed = speed;
                bestSlot = i;
            }
        }

        if (bestSlot != -1)
            mc.player.getInventory().selected = bestSlot;
    }

    private boolean tryBuildProtectionBox(BlockPos bedPos) {
        stopAttack();

        BlockPos playerPos = mc.player.blockPosition();

        double dx = bedPos.getX() + 0.5 - mc.player.getX();
        double dz = bedPos.getZ() + 0.5 - mc.player.getZ();

        Direction frontDir;

        if (Math.abs(dx) >= Math.abs(dz)) {
            frontDir = dx >= 0 ? Direction.EAST : Direction.WEST;
        } else {
            frontDir = dz >= 0 ? Direction.SOUTH : Direction.NORTH;
        }

        Direction backDir = frontDir.getOpposite();
        Direction leftDir = frontDir.getCounterClockWise();
        Direction rightDir = frontDir.getClockWise();

        BlockPos front = playerPos.relative(frontDir);
        BlockPos frontLeft = front.relative(leftDir);
        BlockPos frontRight = front.relative(rightDir);

        BlockPos back = playerPos.relative(backDir);
        BlockPos left = playerPos.relative(leftDir);
        BlockPos right = playerPos.relative(rightDir);

        BlockPos[] sequence = new BlockPos[]{
                back,
                back.above(),

                left,
                left.above(),

                right,
                right.above(),

                frontLeft,
                frontLeft.above(),

                frontRight,
                frontRight.above(),

                playerPos.above(2),
                playerPos.above(2).relative(backDir),

                playerPos.above(2).relative(frontDir)
        };

        for (BlockPos pos : sequence) {
            BlockState state = mc.level.getBlockState(pos);

            if (state.canBeReplaced()) {
                if (placeBlockLegit(pos))
                    return true;
            }
        }

        return false;
    }

    private boolean placeBlockLegit(BlockPos targetPos) {
        stopAttack();

        BlockState currentState = mc.level.getBlockState(targetPos);

        if (!currentState.canBeReplaced())
            return false;

        AABB blockBox = new AABB(targetPos);

        if (mc.player.getBoundingBox().intersects(blockBox)) {
            moveAwayFrom(targetPos);
            return true;
        }

        Player blockingEnemy = getEnemyInBox(blockBox);

        if (blockingEnemy != null) {
            pushEnemyWithWTap(blockingEnemy);
            return true;
        }

        BlockHitResult hitResult = getLegitPlacement(targetPos);

        if (hitResult == null)
            return false;

        int slot = getBlockSlot();

        if (slot == -1)
            return false;

        stopMovement();

        boolean aligned = rotateTo(hitResult.getLocation());

        if (aligned) {
            int oldSlot = mc.player.getInventory().selected;

            mc.player.getInventory().selected = slot;

            mc.gameMode.useItemOn(
                    mc.player,
                    InteractionHand.MAIN_HAND,
                    hitResult
            );

            mc.player.swing(InteractionHand.MAIN_HAND);

            mc.player.getInventory().selected = oldSlot;
        }

        stopAttack();

        return true;
    }

    private BlockHitResult getLegitPlacement(BlockPos pos) {
        Direction[] directions = new Direction[]{
                Direction.DOWN,
                Direction.UP,
                Direction.NORTH,
                Direction.SOUTH,
                Direction.WEST,
                Direction.EAST
        };

        for (Direction dir : directions) {
            BlockPos neighbor = pos.relative(dir);
            BlockState state = mc.level.getBlockState(neighbor);

            if (!state.isAir() && !state.canBeReplaced()) {
                Direction side = dir.getOpposite();

                Vec3 hitVec = new Vec3(
                        neighbor.getX() + 0.5 + side.getStepX() * 0.5,
                        neighbor.getY() + 0.5 + side.getStepY() * 0.5,
                        neighbor.getZ() + 0.5 + side.getStepZ() * 0.5
                );

                return new BlockHitResult(
                        hitVec,
                        side,
                        neighbor,
                        false
                );
            }
        }

        return null;
    }

    private BlockPos findPathBlock(BlockPos bedPos) {
        Vec3 eyePos = mc.player.getEyePosition();
        Vec3 targetPoint = getBestTargetVec(bedPos);

        BlockHitResult trace = mc.level.clip(
                new net.minecraft.world.level.ClipContext(
                        eyePos,
                        targetPoint,
                        net.minecraft.world.level.ClipContext.Block.COLLIDER,
                        net.minecraft.world.level.ClipContext.Fluid.NONE,
                        mc.player
                )
        );

        if (trace.getType() == HitResult.Type.BLOCK &&
                trace.getBlockPos().equals(bedPos)) {
            return bedPos;
        }

        Vec3 playerPosVec = mc.player.position();

        Vec3 horizontalTarget = new Vec3(
                targetPoint.x,
                playerPosVec.y,
                targetPoint.z
        );

        Vec3 dir = horizontalTarget.subtract(playerPosVec);

        if (dir.lengthSqr() < 0.0001)
            return bedPos;

        dir = dir.normalize();

        double dist = playerPosVec.distanceTo(horizontalTarget);

        for (double d = 0.25; d <= dist + 0.25; d += 0.25) {
            Vec3 point = playerPosVec.add(dir.scale(d));

            BlockPos feetCheck = BlockPos.containing(
                    point.x,
                    point.y,
                    point.z
            );

            BlockPos headCheck = feetCheck.above();

            if (feetCheck.equals(bedPos) || headCheck.equals(bedPos))
                return bedPos;

            if (!headCheck.equals(bedPos.above())) {
                BlockState headState = mc.level.getBlockState(headCheck);

                if (isObstacle(headCheck, headState))
                    return headCheck;
            }

            if (!feetCheck.equals(bedPos.above())) {
                BlockState feetState = mc.level.getBlockState(feetCheck);

                if (isObstacle(feetCheck, feetState))
                    return feetCheck;
            }
        }

        return bedPos;
    }

    private boolean isObstacle(BlockPos pos, BlockState state) {
        if (state.isAir())
            return false;

        if (state.getBlock() instanceof BedBlock)
            return false;

        return !state.getCollisionShape(mc.level, pos).isEmpty();
    }

    private BlockPos findTargetBed() {
        BlockPos playerPos = mc.player.blockPosition();

        int r = range.getValue().intValue();

        BlockPos nearestBed = null;
        double minDistance = Double.MAX_VALUE;

        for (int x = -r; x <= r; x++) {
            for (int y = -r; y <= r; y++) {
                for (int z = -r; z <= r; z++) {
                    BlockPos pos = playerPos.offset(x, y, z);

                    BlockState state = mc.level.getBlockState(pos);

                    if (state.getBlock() instanceof BedBlock) {
                        double dist = mc.player.distanceToSqr(
                                pos.getX() + 0.5,
                                pos.getY() + 0.5,
                                pos.getZ() + 0.5
                        );

                        if (dist < minDistance) {
                            minDistance = dist;
                            nearestBed = pos;
                        }
                    }
                }
            }
        }

        return nearestBed;
    }

    private int getBlockSlot() {
        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getItem(i);

            if (!stack.isEmpty() && stack.getItem() instanceof BlockItem)
                return i;
        }

        return -1;
    }

    private boolean rotateTo(Vec3 targetPos) {
        Vec3 eyes = mc.player.getEyePosition();

        double diffX = targetPos.x - eyes.x;
        double diffY = targetPos.y - eyes.y;
        double diffZ = targetPos.z - eyes.z;

        double distXZ = Math.sqrt(
                diffX * diffX +
                        diffZ * diffZ
        );

        float targetYaw = (float) (
                Math.atan2(diffZ, diffX) *
                        (180.0 / Math.PI)
        ) - 90.0F;

        float targetPitch = (float) -(
                Math.atan2(diffY, distXZ) *
                        (180.0 / Math.PI)
        );

        float currentYaw = mc.player.getYRot();
        float currentPitch = mc.player.getXRot();

        float yawDiff = wrapDegrees(targetYaw - currentYaw);
        float pitchDiff = wrapDegrees(targetPitch - currentPitch);

        double angleDistance = Math.hypot(
                yawDiff,
                pitchDiff
        );

        double progress = Math.min(1.0, angleDistance / 45.0);

        float dynamicSpeed = (float) (
                maxSpeed.getValue().floatValue()
                        - (
                        maxSpeed.getValue().floatValue()
                                - minSpeed.getValue().floatValue()
                ) * progress
        );

        float stepYaw = Math.signum(yawDiff) *
                Math.min(dynamicSpeed, Math.abs(yawDiff));

        float stepPitch = Math.signum(pitchDiff) *
                Math.min(dynamicSpeed, Math.abs(pitchDiff));

        float calculatedYaw = currentYaw + stepYaw;

        float calculatedPitch = Math.max(
                -90.0f,
                Math.min(
                        90.0f,
                        currentPitch + stepPitch
                )
        );

        float[] gcdFixRots = applyGCD(
                calculatedYaw,
                calculatedPitch,
                currentYaw,
                currentPitch
        );

        mc.player.setYRot(gcdFixRots[0]);
        mc.player.setXRot(gcdFixRots[1]);

        return Math.abs(yawDiff) < 8.0F &&
                Math.abs(pitchDiff) < 8.0F;
    }

    private float wrapDegrees(float value) {
        value %= 360.0F;

        if (value >= 180.0F)
            value -= 360.0F;

        if (value < -180.0F)
            value += 360.0F;

        return value;
    }

    private float[] applyGCD(
            float yaw,
            float pitch,
            float prevYaw,
            float prevPitch
    ) {
        double sens = 0.5;

        if (mc.options != null &&
                mc.options.sensitivity() != null) {
            sens = mc.options.sensitivity().get();
        }

        double f = sens * 0.6 + 0.2;
        double gcd = f * f * f * 8.0 * 0.15;

        float deltaYaw = yaw - prevYaw;
        float deltaPitch = pitch - prevPitch;

        deltaYaw -= (float) (deltaYaw % gcd);
        deltaPitch -= (float) (deltaPitch % gcd);

        return new float[]{
                prevYaw + deltaYaw,
                prevPitch + deltaPitch
        };
    }

    @Override
    public void onDisable() {
        stopMovement();
        stopAttack();
        targetBedPos = null;
        super.onDisable();
    }
}