package betelgeise.hack.module.modules;
import com.google.common.eventbus.Subscribe;
import betelgeise.hack.event.EventFreeLook;
import betelgeise.hack.event.EventTick;
import betelgeise.hack.module.Category;
import betelgeise.hack.module.Module;
import betelgeise.hack.settings.impl.ModeSetting;
import betelgeise.hack.settings.impl.NumberSetting;
import betelgeise.hack.utils.MovementUtils;
import betelgeise.hack.utils.TimerUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.level.ClipContext;
import java.util.Random;
public class Test extends Module {
       private final ModeSetting mode = new ModeSetting("Mode", "God bridge", "Fruitberries", "ninja", "Breezly", "moonwalk", "God bridge", "Telly", "dao Telly", "Even bridge");
       private final ModeSetting tellySide = new ModeSetting("TellySide", "Auto", "Auto", "Left", "Right");
       private final NumberSetting targetCps = new NumberSetting("Target CPS", 30.0, 60.0, 5.0, 1.0);
       private final NumberSetting sideOffset = new NumberSetting("Side Offset", 0.13, 0.45, 0.05, 0.01);
       private final NumberSetting edgeStopDist = new NumberSetting("Edge Stop Dist", 0.04, 0.15, 0.00, 0.01);
       private final ModeSetting gbSneakMode = new ModeSetting("GB Sneak", "At Lip", "At Lip", "Walk In", "Off");
       private final NumberSetting gbCps = new NumberSetting("GB CPS", 5.0, 20.0, 1.0, 1.0);
       private final NumberSetting gbSneakTicks = new NumberSetting("GB Sneak Ticks", 3.0, 8.0, 0.0, 1.0);
       private final NumberSetting gbJumpInterval = new NumberSetting("GB Jump Interval", 8.0, 10.0, 4.0, 1.0);
       private final NumberSetting gbAimSpeed = new NumberSetting("GB Aim Speed", 6.0, 15.0, 2.0, 0.5);
       private final NumberSetting gbAimTolerance = new NumberSetting("GB Aim Tolerance", 1.2, 3.0, 0.5, 0.1);
       private final NumberSetting gbAimPause = new NumberSetting("GB Aim Pause", 2.0, 8.0, 0.0, 1.0);
       private final NumberSetting gbAlignTolerance = new NumberSetting("GB Align Tolerance", 0.025, 0.08, 0.01, 0.005);
       private double startX;
       private double startZ;
       private float startYaw;
       private int groundY;
       private int direction;
       private boolean initialized;
       private int placeDelay;
       private int airTicks;
       private static final double MAX_OFFSET = 0.15;
       private static final double SWITCH_OFFSET = 0.15;
       private float targetYaw;
       private float targetPitch;
       private float savedYaw;
       private float savedPitch;
       private boolean edgeShiftLatch = false;
       private boolean wasOnEdge = false;
       private int edgeLandCount = 0;
       private boolean jumpInProgress = false;
       private final Random random = new Random();
       private long lastClickTime;
       private long nextClickDelay;
       private double leftPhase = 0.0;
       private TimerUtil jTimer = new TimerUtil();
       private TimerUtil StopTimer = new TimerUtil();
       private enum TellyState {
           STEP_BACK,
           APPROACH,
           JUMP_PLACE,
           FORWARD_SNAP
       }
       private TellyState tellyState = TellyState.STEP_BACK;
       private int tellyTicks = 0;
       private int placedBlocksInJump = 0;
       private boolean effectiveLeft = true;
       private boolean mwAligned;
       private enum MwState {
           WAITING,
           SNEAK_AIM,
           BRIDGING
       }
       private MwState mwState = MwState.WAITING;
       private boolean isOnRightSide = false;
       private float gbLastSnapYaw = Float.NaN;
       private double gbStartX;
       private double gbStartZ;
       private enum GodBridgePhase {
           APPROACH,
           ALIGN,
           SETTLE,
           AIM,
           FIRST_PLACE,
           BRIDGING,
           JUMP,
           RECOVERY
       }
       private GodBridgePhase gbPhase = GodBridgePhase.APPROACH;
       private int gbPhaseTicks;
       private int gbStableTicks;
       private int gbAimPauseTicks;
       private int gbPlacedBlocks;
       private int gbPendingTicks;
       private int gbNoTargetTicks;
       private boolean gbJumpLeftGround;
       private BlockPos gbPendingPlace;
       private long gbLastClickTime;
       private long gbNextClickDelay = 200L;
       private float gbTargetYaw;
       private float gbTargetPitch = 75.8f;
       private double gbTargetLateral;
       private BlockPos evenBridgeLastPlaced = null;
       private static final double EVEN_TRIGGER_DIST = 0.40;
       private static final float EVEN_SLOW_SPEED = 0.1f;
       private static final float EVEN_NORMAL_SPEED = 1.0f;
       public Test() {
           super("Scaffold", Category.MOVE);
           addSettings(mode, tellySide, targetCps, sideOffset, edgeStopDist, gbSneakMode, gbCps, gbSneakTicks, gbJumpInterval, gbAimSpeed, gbAimTolerance, gbAimPause, gbAlignTolerance);
       }
       @Override
       public void onEnable() {
           initialized = false;
           direction = -1;
           placeDelay = 0;
           airTicks = 0;
           tellyState = TellyState.STEP_BACK;
           tellyTicks = 0;
           placedBlocksInJump = 0;
           lastClickTime = System.currentTimeMillis();
           nextClickDelay = generateBloodyDelay();
           leftPhase = random.nextDouble() * Math.PI;
           mwAligned = false;
           mwState = MwState.WAITING;
           wasOnEdge = false;
           edgeLandCount = 0;
           jumpInProgress = false;
           isOnRightSide = false;
           gbLastSnapYaw = Float.NaN;
           gbPhase = GodBridgePhase.APPROACH;
           gbPhaseTicks = 0;
           gbStableTicks = 0;
           gbAimPauseTicks = 0;
           gbPlacedBlocks = 0;
           gbPendingTicks = 0;
           gbNoTargetTicks = 0;
           gbJumpLeftGround = false;
           gbPendingPlace = null;
           gbLastClickTime = 0L;
           gbNextClickDelay = generateGodBridgeDelay();
           gbTargetYaw = savedYaw + 180.0f;
           gbTargetPitch = 75.8f;
           evenBridgeLastPlaced = null;
           if (mc.timer != null) {
               mc.timer.setSpeed(EVEN_NORMAL_SPEED);
           }
           autoselectBlock();
           if (mc.player != null) {
               startX = mc.player.getX();
               startZ = mc.player.getZ();
               float rawYaw = mc.player.getYRot();
               startYaw = Math.round(rawYaw / 45.0f) * 45.0f;
               savedYaw = startYaw;
               groundY = (int) Math.floor(mc.player.getY() - 1);
               savedPitch = mc.player.getXRot();
               targetYaw = startYaw - 180.6f;
               targetPitch = 79.8f;
               gbStartX = mc.player.getX();
               gbStartZ = mc.player.getZ();
               gbPhase = GodBridgePhase.APPROACH;
               gbTargetYaw = wrapAngle(startYaw + 180.0f);
               gbTargetPitch = 75.8f;
               initialized = true;
           }
           super.onEnable();
       }
       @Override
       public void onDisable() {
           setMovementKeys(false, false, false, false, false, false);
           mc.options.keyShift.setDown(false);
           if (mc.timer != null) {
               mc.timer.setSpeed(EVEN_NORMAL_SPEED);
           }
           if (mc.player != null) {
               mc.player.setYRot(EventFreeLook.getFreeCameraYaw());
               mc.player.setXRot(EventFreeLook.getFreeCameraPitch());
           }
           EventFreeLook.disable();
           initialized = false;
           airTicks = 0;
           mwAligned = false;
           wasOnEdge = false;
           edgeLandCount = 0;
           jumpInProgress = false;
           mc.rightClickDelay = 4;
           mwState = MwState.WAITING;
           isOnRightSide = false;
           gbLastSnapYaw = Float.NaN;
           gbPhase = GodBridgePhase.APPROACH;
           gbPhaseTicks = 0;
           gbStableTicks = 0;
           gbAimPauseTicks = 0;
           gbPlacedBlocks = 0;
           gbPendingTicks = 0;
           gbNoTargetTicks = 0;
           gbJumpLeftGround = false;
           gbPendingPlace = null;
           mc.options.keyShift.setDown(false);
           mc.options.keyJump.setDown(false);
           evenBridgeLastPlaced = null;
           super.onDisable();
       }
       private float[] smoothRotate(float targetYaw, float targetPitch, float speed) {
           float curYaw = mc.player.getYRot();
           float curPitch = mc.player.getXRot();
           float diffYaw = wrapAngle(targetYaw - curYaw);
           float diffPitch = targetPitch - curPitch;
           float gcd = getGCD();
           float stepYaw = (float) (Math.round((diffYaw * speed) / gcd) * gcd);
           float stepPitch = (float) (Math.round((diffPitch * speed) / gcd) * gcd);
           float newYaw = curYaw + stepYaw;
           float newPitch = Math.max(-90.0f, Math.min(90.0f, curPitch + stepPitch));
           if (Math.abs(wrapAngle(targetYaw - newYaw)) <= 1.0f) {
               newYaw = targetYaw;
           }
           if (Math.abs(targetPitch - newPitch) <= 1.0f) {
               newPitch = targetPitch;
           }
           return new float[] { newYaw, newPitch };
       }
       private boolean tryClick() {
           long now = System.currentTimeMillis();
           if (now - lastClickTime >= nextClickDelay) {
               lastClickTime = now;
               nextClickDelay = generateBloodyDelay();
               return true;
           }
           return false;
       }
       private long generateBloodyDelay() {
           double targetCpsVal = Math.max(1.0, targetCps.getValue());
           leftPhase += 0.15 + random.nextDouble() * 0.25;
           double wave = Math.sin(leftPhase);
           double jitterSpread = (targetCpsVal < 14.0) ? 1.8 : ((targetCpsVal < 20.0) ? 2.8 : 4.0);
           double microFluctuation = (random.nextDouble() - 0.5) * jitterSpread;
           double currentCps = targetCpsVal + (wave * 1.2) + microFluctuation;
           if (random.nextInt(85) == 0) {
               currentCps *= (0.75 + random.nextDouble() * 0.15);
           } else if (random.nextInt(120) == 0) {
               currentCps *= (1.05 + random.nextDouble() * 0.1);
           }
           double minAllowed = Math.max(4.0, targetCpsVal - 6.0);
           double maxAllowed = targetCpsVal + 7.0;
           currentCps = Math.max(minAllowed, Math.min(maxAllowed, currentCps));
           long delay = (long) Math.round(1000.0 / currentCps);
           return Math.max(10L, delay);
       }
       private void handleUse(boolean canPlace) {
           if (canPlace && tryClick()) {
               mc.startUseItem();
           } else {
               if (mc.player != null && mc.player.isUsingItem()) {
                   if (mc.gameMode != null) {
                       mc.gameMode.releaseUsingItem(mc.player);
                   }
                   mc.player.stopUsingItem();
               }
           }
       }
       @Subscribe
       public void onTick(EventTick e) {
           if (mc.player == null || mc.level == null || !initialized)
               return;
           if (!mc.player.onGround()) {
               airTicks++;
           } else {
               airTicks = 0;
           }
           if (placeDelay > 0) {
               placeDelay--;
           }
           if (mode.is("Breezly")) {
               EventFreeLook.enable(savedYaw, savedPitch);
               EventFreeLook.setMovementCorrection(true);
               targetYaw = EventFreeLook.getFreeCameraYaw() - 155.6f;
               targetPitch = 80;
               float[] rot = smoothRotate(targetYaw, targetPitch, 0.85f);
               mc.player.setYRot(rot[0]);
               mc.player.setXRot(rot[1]);
               boolean canPlace = Math.abs(wrapAngle(targetYaw - mc.player.getYRot())) < 3.0;
               handleUse(canPlace);
               if (!MovementUtils.isMoving()) {
                   mc.options.keyLeft.setDown(false);
                   mc.options.keyRight.setDown(false);
                   return;
               }
               double rad = Math.toRadians(startYaw);
               double forwardX = -Math.sin(rad);
               double forwardZ = Math.cos(rad);
               double dx = mc.player.getX() - startX;
               double dz = mc.player.getZ() - startZ;
               double forwardDist = dx * forwardX + dz * forwardZ;
               startX += forwardX * forwardDist;
               startZ += forwardZ * forwardDist;
               dx = mc.player.getX() - startX;
               dz = mc.player.getZ() - startZ;
               double strafeX = -Math.sin(rad + Math.PI / 2);
               double strafeZ = Math.cos(rad + Math.PI / 2);
               double lateral = dx * strafeX + dz * strafeZ;
               if (direction < 0) {
                   if (lateral <= -SWITCH_OFFSET) {
                       direction = 1;
                   }
               } else {
                   if (lateral >= SWITCH_OFFSET) {
                       direction = -1;
                   }
               }
               mc.options.keyLeft.setDown(direction > 0);
               mc.options.keyRight.setDown(direction < 0);
           } else if (mode.is("moonwalk")) {
               EventFreeLook.enable(savedYaw, savedPitch);
               float freeYaw = EventFreeLook.getFreeCameraYaw();
               float snappedYaw = Math.round(freeYaw / 45.0f) * 45.0f;
               float yawDiffFromSnap = Math.abs(wrapAngle(freeYaw - snappedYaw));
               float effectiveYaw = (yawDiffFromSnap < 22.5f) ? snappedYaw : freeYaw;
               targetYaw = effectiveYaw - 163.4f;
               targetPitch = 79.8f;
               float[] rot = smoothRotate(targetYaw, targetPitch, 0.85f);
               mc.player.setYRot(rot[0]);
               mc.player.setXRot(rot[1]);
               float yawError = Math.abs(wrapAngle(targetYaw - mc.player.getYRot()));
               float pitchError = Math.abs(targetPitch - mc.player.getXRot());
               boolean aimedAtTarget = yawError <= 1.0f && pitchError <= 1.0f;
               if (aimedAtTarget) {
                   boolean canPlace = true;
                   Vec3 eyePos = mc.player.getEyePosition(1.0f);
                   Vec3 lookVec = mc.player.getLookAngle();
                   Vec3 endPos = eyePos.add(lookVec.scale(4.5));
                   BlockHitResult ray = mc.level.clip(new ClipContext(
                           eyePos, endPos,
                           ClipContext.Block.OUTLINE,
                           ClipContext.Fluid.NONE,
                           mc.player
                   ));
                   if (ray.getType() == HitResult.Type.BLOCK) {
                       BlockPos placePos = ray.getBlockPos().relative(ray.getDirection());
                       if (ray.getDirection() == Direction.UP && mc.player.onGround()) {
                           canPlace = false;
                       }
                       if (!mc.level.getBlockState(placePos).isAir()) {
                           canPlace = false;
                       }
                   } else {
                       canPlace = false;
                   }
                   handleUse(canPlace);
               }
               if (mc.options.keyDown.isDown()) {
                   mc.options.keyLeft.setDown(true);
                   if (mc.player.tickCount % 4 == 0) {
                       mc.options.keyRight.setDown(true);
                   } else {
                       mc.options.keyRight.setDown(false);
                   }
               }
           } else if (mode.is("Telly")) {
               EventFreeLook.enable(savedYaw, savedPitch);
               float freeYaw = EventFreeLook.getFreeCameraYaw();
               float snappedFreeYaw = Math.round(freeYaw / 45.0f) * 45.0f;
               float direction = snappedFreeYaw + 180.0f;
               float movingYaw = Math.round(direction / 45.0f) * 45.0f;
               boolean isMovingStraight = movingYaw % 90.0f == 0.0f;
               if (isMovingStraight && mc.player.onGround()) {
                   isOnRightSide =
                       Math.floor(mc.player.getX() + Math.cos(Math.toRadians(movingYaw)) * 0.5) != Math.floor(mc.player.getX()) ||
                       Math.floor(mc.player.getZ() + Math.sin(Math.toRadians(movingYaw)) * 0.5) != Math.floor(mc.player.getZ());
                   BlockPos posInDirection = BlockPos.containing(
                       mc.player.position().relative(Direction.fromYRot(movingYaw), 0.6)
                   );
                   boolean isLeaningOffBlock = mc.level.getBlockState(mc.player.blockPosition().below()).isAir();
                   boolean nextBlockIsAir = mc.level.getBlockState(posInDirection.below()).isAir();
                   if (isLeaningOffBlock && nextBlockIsAir) {
                       isOnRightSide = !isOnRightSide;
                   }
               }
               float targetYaw = wrapAngle(snappedFreeYaw + 180.0f);
               float targetPitch = 75.6f;
               if (Float.isNaN(gbLastSnapYaw) || Math.abs(wrapAngle(snappedFreeYaw - gbLastSnapYaw)) > 1.0f) {
                   gbLastSnapYaw = snappedFreeYaw;
                   gbStartX = mc.player.getX();
                   gbStartZ = mc.player.getZ();
               }
               double rad = Math.toRadians(snappedFreeYaw);
               double forwardX = -Math.sin(rad);
               double forwardZ = Math.cos(rad);
               double dx = mc.player.getX() - gbStartX;
               double dz = mc.player.getZ() - gbStartZ;
               double forwardDist = dx * forwardX + dz * forwardZ;
               gbStartX += forwardX * forwardDist;
               gbStartZ += forwardZ * forwardDist;
               dx = mc.player.getX() - gbStartX;
               dz = mc.player.getZ() - gbStartZ;
               float[] rot = smoothRotate(targetYaw, targetPitch, 0.85f);
               mc.player.setYRot(rot[0]);
               mc.player.setXRot(rot[1]);
               float yawError = Math.abs(wrapAngle(targetYaw - mc.player.getYRot()));
               float pitchError = Math.abs(targetPitch - mc.player.getXRot());
               boolean aimedAtTarget = yawError <= 1.0f && pitchError <= 1.0f;
               boolean jumpKeyHeld = mc.options.keyJump.isDown();
               if (!jumpKeyHeld && mc.player.onGround() && !jumpInProgress && mc.options.keyDown.isDown()) {
                   Vec3 dm = mc.player.getDeltaMovement();
                   mc.player.setDeltaMovement(dm.x, 0.4234, dm.z);
                   jumpInProgress = true;
               }
               if (jumpInProgress) {
                   if (mc.player.onGround() && mc.player.getDeltaMovement().y <= 0.0) {
                       jumpInProgress = false;
                   }
               }
               if (jumpKeyHeld) {
                   jumpInProgress = false;
               }
               boolean canPlaceNow = aimedAtTarget;
               if (canPlaceNow) {
                   Vec3 eyePos = mc.player.getEyePosition(1.0f);
                   Vec3 lookVec = mc.player.getLookAngle();
                   Vec3 endPos = eyePos.add(lookVec.scale(4.5));
                   BlockHitResult ray = mc.level.clip(new ClipContext(
                           eyePos, endPos,
                           ClipContext.Block.OUTLINE,
                           ClipContext.Fluid.NONE,
                           mc.player
                   ));
                   if (ray.getType() == HitResult.Type.BLOCK) {
                       if (ray.getDirection() == Direction.UP && !jumpKeyHeld) {
                           canPlaceNow = false;
                       }
                   }
               }
               if (canPlaceNow && (!mc.player.onGround() && mc.player.getDeltaMovement().y <= 0.08)) {
                   mc.options.keyUse.setDown(true);
               } else {
                   mc.options.keyUse.setDown(false);
               }
           } else if (mode.is("God bridge")) {
               handleGodBridge();
           } else if (mode.is("ninja")) {
               EventFreeLook.enable(savedYaw, savedPitch);
               float freeYaw = EventFreeLook.getFreeCameraYaw();
               float snappedYaw = Math.round(freeYaw / 45.0f) * 45.0f;
               float yawDiffFromSnap = Math.abs(wrapAngle(freeYaw - snappedYaw));
               float effectiveYaw = (yawDiffFromSnap < 22.5f) ? snappedYaw : freeYaw;
               targetYaw = effectiveYaw - 135.0f;
               targetPitch = mc.player.onGround() ? 75.8f : 81;
               float[] rot = smoothRotate(targetYaw, targetPitch, 1.0f);
               mc.player.setYRot(rot[0]);
               mc.player.setXRot(rot[1]);
               float yawError = Math.abs(wrapAngle(targetYaw - mc.player.getYRot()));
               float pitchError = Math.abs(targetPitch - mc.player.getXRot());
               boolean aimedAtTarget = yawError <= 3.0f && pitchError <= 3.0f;
               if (isOnBlockEdge()) {
                   edgeShiftLatch = true;
               }
               if (edgeShiftLatch && !isFrontAir()) {
                   edgeShiftLatch = false;
               }
               mc.options.keyShift.setDown(edgeShiftLatch);
               if (edgeShiftLatch) {
                   mc.options.keyUse.setDown(true);
               } else {
                   mc.options.keyUse.setDown(false);
               }
               if (mc.options.keyDown.isDown()) {
                   mc.options.keyRight.setDown(true);
                   mc.options.keyDown.setDown(mc.options.keyDown.isDown());
               } else {
                   StopTimer.reset();
                   jTimer.reset();
                   mc.options.keyJump.setDown(false);
                   mc.options.keyRight.setDown(false);
               }
           } else if (mode.is("Fruitberries")) {
               EventFreeLook.enable(savedYaw, savedPitch);
               float freeYaw = EventFreeLook.getFreeCameraYaw();
               float snappedFreeYaw = Math.round(freeYaw / 45.0f) * 45.0f;
               targetYaw = wrapAngle(snappedFreeYaw - 135.0f);
               targetPitch = 76;
               float[] rot = smoothRotate(targetYaw, targetPitch, 0.85f);
               mc.player.setYRot(rot[0]);
               mc.player.setXRot(rot[1]);
               if (MovementUtils.isMoving()) {
                   mc.options.keyRight.setDown(true);
                   mc.options.keyJump.setDown(true);
               } else {
                   mc.options.keyRight.setDown(false);
                   mc.options.keyJump.setDown(false);
               }
               boolean isLookingAtSide = true;
               if (mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult blockHit) {
                   net.minecraft.core.BlockPos pos = blockHit.getBlockPos();
                   net.minecraft.core.Direction face = blockHit.getDirection();
                   boolean isReplaceable = mc.level.getBlockState(pos).isAir() || mc.level.getBlockState(pos).canBeReplaced();
                   if (!isReplaceable && (face == net.minecraft.core.Direction.UP || face == net.minecraft.core.Direction.DOWN)) {
                       isLookingAtSide = false;
                   }
               }
               boolean canPlace = Math.abs(wrapAngle(targetYaw - mc.player.getYRot())) < 3.0 && isLookingAtSide;
               if (canPlace) {
                   handleUse(true);
               } else {
                   mc.options.keyUse.setDown(false);
               }
           } else if (mode.is("Even bridge")) {
               EventFreeLook.enable(savedYaw, savedPitch);
               float freeYaw = EventFreeLook.getFreeCameraYaw();
               float snappedYaw = Math.round(freeYaw / 45.0f) * 45.0f;
               targetYaw = snappedYaw + 180.0f;
               targetPitch = 76.0f;
               float[] rot = smoothRotate(targetYaw, targetPitch, 0.85f);
               mc.player.setYRot(rot[0]);
               mc.player.setXRot(rot[1]);
               float checkYaw = EventFreeLook.getFreeCameraYaw();
               double rad = Math.toRadians(checkYaw);
               double fx = -Math.sin(rad);
               double fz = Math.cos(rad);
               double px = mc.player.getX();
               double py = mc.player.getY();
               double pz = mc.player.getZ();
               BlockPos belowPlayer = BlockPos.containing(px, py - 0.1, pz);
               boolean standingOnBlock = !mc.level.getBlockState(belowPlayer).isAir();
               BlockPos frontCheck = BlockPos.containing(px + fx * EVEN_TRIGGER_DIST, py - 0.1, pz + fz * EVEN_TRIGGER_DIST);
               boolean nearEdge = mc.level.getBlockState(frontCheck).isAir();
               Vec3 eyePos = mc.player.getEyePosition(1.0f);
               Vec3 lookVec = mc.player.getLookAngle();
               Vec3 endPos = eyePos.add(lookVec.scale(4.5));
               BlockHitResult ray = mc.level.clip(new ClipContext(
                       eyePos, endPos,
                       ClipContext.Block.OUTLINE,
                       ClipContext.Fluid.NONE,
                       mc.player
               ));
               boolean aimingAtCorrectFace = false;
               BlockPos currentTarget = null;
               if (ray.getType() == HitResult.Type.BLOCK) {
                   Direction face = ray.getDirection();
                   if (face != Direction.UP && face != Direction.DOWN) {
                       BlockPos neighborPos = ray.getBlockPos().relative(face);
                       if (mc.level.getBlockState(neighborPos).isAir() || mc.level.getBlockState(neighborPos).canBeReplaced()) {
                           aimingAtCorrectFace = true;
                           currentTarget = neighborPos;
                       }
                   }
               }
               boolean hasBlockInHand = mc.player.getMainHandItem().getItem() instanceof BlockItem;
               boolean lastPlacedSolid = evenBridgeLastPlaced != null
                       && !mc.level.getBlockState(evenBridgeLastPlaced).isAir()
                       && !mc.level.getBlockState(evenBridgeLastPlaced).canBeReplaced();
               if (lastPlacedSolid) {
                   if (mc.timer != null) {
                       mc.timer.setSpeed(EVEN_NORMAL_SPEED);
                   }
                   mc.options.keyUse.setDown(false);
                   evenBridgeLastPlaced = null;
               } else if (nearEdge && standingOnBlock && hasBlockInHand) {
                   if (mc.timer != null) {
                       mc.timer.setSpeed(EVEN_SLOW_SPEED);
                   }
                   mc.rightClickDelay = 0;
                   if (aimingAtCorrectFace && currentTarget != null) {
                       if (evenBridgeLastPlaced == null) {
                           evenBridgeLastPlaced = currentTarget;
                       }
                       mc.options.keyUse.setDown(true);
                   } else {
                       mc.options.keyUse.setDown(false);
                   }
               } else {
                   if (mc.timer != null) {
                       mc.timer.setSpeed(EVEN_NORMAL_SPEED);
                   }
                   mc.options.keyUse.setDown(false);
                   evenBridgeLastPlaced = null;
               }
           }
       }
       private void handleGodBridge() {
           EventFreeLook.enable(savedYaw, savedPitch);

           float freeYaw = EventFreeLook.getFreeCameraYaw();
           float snappedFreeYaw = Math.round(freeYaw / 45.0f) * 45.0f;
           float movingYaw = Math.round((snappedFreeYaw + 180.0f) / 45.0f) * 45.0f;
           boolean movingStraight = Math.abs(movingYaw - Math.round(movingYaw / 90.0f) * 90.0f) < 0.001f;

           if (Float.isNaN(gbLastSnapYaw) || Math.abs(wrapAngle(snappedFreeYaw - gbLastSnapYaw)) > 1.0f) {
               boolean hadDirection = !Float.isNaN(gbLastSnapYaw);
               gbLastSnapYaw = snappedFreeYaw;
               gbStartX = mc.player.getX();
               gbStartZ = mc.player.getZ();

               double blockCenterX = Math.floor(mc.player.getX()) + 0.5;
               double blockCenterZ = Math.floor(mc.player.getZ()) + 0.5;
               double sideRad = Math.toRadians(movingYaw);
               double sideX = Math.cos(sideRad);
               double sideZ = Math.sin(sideRad);
               double localSide = (mc.player.getX() - blockCenterX) * sideX + (mc.player.getZ() - blockCenterZ) * sideZ;
               isOnRightSide = localSide >= 0.0;
               gbTargetLateral = isOnRightSide ? sideOffset.getValue() : -sideOffset.getValue();

               if (hadDirection && gbPhase == GodBridgePhase.BRIDGING && mc.player.onGround()) {
                   gbPhase = GodBridgePhase.ALIGN;
                   gbPhaseTicks = 0;
                   gbStableTicks = 0;
               }
           }

           gbTargetYaw = wrapAngle(movingStraight
                   ? movingYaw + (isOnRightSide ? 45.0f : -45.0f)
                   : movingYaw);
           gbTargetPitch = 75.8f;

           double rad = Math.toRadians(movingYaw);
           double forwardX = -Math.sin(rad);
           double forwardZ = Math.cos(rad);
           double rightX = Math.cos(rad);
           double rightZ = Math.sin(rad);
           double dx = mc.player.getX() - gbStartX;
           double dz = mc.player.getZ() - gbStartZ;
           double forwardDist = dx * forwardX + dz * forwardZ;
           double lineX = gbStartX + forwardX * forwardDist;
           double lineZ = gbStartZ + forwardZ * forwardDist;
           double lateral = (mc.player.getX() - lineX) * rightX + (mc.player.getZ() - lineZ) * rightZ;

           updateGodBridgePending();

           switch (gbPhase) {
               case APPROACH -> {
                   mc.options.keyShift.setDown(gbSneakMode.is("Walk In"));
                   mc.options.keyUse.setDown(false);
                   if (isGodBridgeAtLip(movingYaw)) {
                       mc.options.keyLeft.setDown(false);
                       mc.options.keyRight.setDown(false);
                       if (!gbSneakMode.is("Off")) {
                           mc.options.keyShift.setDown(true);
                       }
                       gbPhase = GodBridgePhase.ALIGN;
                       gbPhaseTicks = 0;
                       gbStableTicks = 0;
                   }
               }
               case ALIGN -> {
                   mc.options.keyShift.setDown(!gbSneakMode.is("Off"));
                   mc.options.keyUse.setDown(false);
                   applyGodBridgeLateralCorrection(lateral, gbTargetLateral, gbAlignTolerance.getValue());
                   gbPhaseTicks++;
                   if (Math.abs(lateral - gbTargetLateral) <= gbAlignTolerance.getValue()) {
                       gbStableTicks++;
                   } else {
                       gbStableTicks = 0;
                   }
                   if (gbStableTicks >= 2 || gbPhaseTicks >= 30) {
                       mc.options.keyLeft.setDown(false);
                       mc.options.keyRight.setDown(false);
                       gbPhase = GodBridgePhase.SETTLE;
                       gbPhaseTicks = 0;
                   }
               }
               case SETTLE -> {
                   mc.options.keyShift.setDown(!gbSneakMode.is("Off"));
                   mc.options.keyLeft.setDown(false);
                   mc.options.keyRight.setDown(false);
                   mc.options.keyUse.setDown(false);
                   gbPhaseTicks++;
                   if (gbPhaseTicks >= (int) Math.round(gbSneakTicks.getValue())) {
                       gbPhase = GodBridgePhase.AIM;
                       gbPhaseTicks = 0;
                       gbStableTicks = 0;
                       gbAimPauseTicks = 0;
                   }
               }
               case AIM -> {
                   mc.options.keyShift.setDown(!gbSneakMode.is("Off"));
                   mc.options.keyUse.setDown(false);
                   float[] rotations = smoothGodBridgeRotate(gbTargetYaw, gbTargetPitch, gbAimSpeed.getValue().floatValue());
                   mc.player.setYRot(rotations[0]);
                   mc.player.setXRot(rotations[1]);
                   boolean aimed = isGodBridgeAimed();
                   if (aimed) {
                       gbAimPauseTicks++;
                   } else {
                       gbAimPauseTicks = 0;
                   }
                   if (aimed && gbAimPauseTicks >= (int) Math.round(gbAimPause.getValue())) {
                       gbPhase = GodBridgePhase.FIRST_PLACE;
                       gbPhaseTicks = 0;
                       gbLastClickTime = 0L;
                       gbNextClickDelay = generateGodBridgeDelay();
                   }
               }
               case FIRST_PLACE -> {
                   mc.options.keyShift.setDown(!gbSneakMode.is("Off"));
                   float[] rotations = smoothGodBridgeRotate(gbTargetYaw, gbTargetPitch, gbAimSpeed.getValue().floatValue());
                   mc.player.setYRot(rotations[0]);
                   mc.player.setXRot(rotations[1]);
                   if (isGodBridgeAimed()) {
                       tryGodBridgePlace(false);
                   }
                   gbPhaseTicks++;
                   if (gbPhaseTicks > 40 && gbPendingPlace == null) {
                       gbPhase = GodBridgePhase.RECOVERY;
                       gbPhaseTicks = 0;
                   }
               }
               case BRIDGING -> {
                   mc.options.keyShift.setDown(false);
                   applyGodBridgeLateralCorrection(lateral, gbTargetLateral, edgeStopDist.getValue());
                   float[] rotations = smoothGodBridgeRotate(gbTargetYaw, gbTargetPitch, gbAimSpeed.getValue().floatValue());
                   mc.player.setYRot(rotations[0]);
                   mc.player.setXRot(rotations[1]);
                   if (isGodBridgeAimed()) {
                       if (getGodBridgePlaceTarget() == null) {
                           gbNoTargetTicks++;
                       } else {
                           gbNoTargetTicks = 0;
                           tryGodBridgePlace(false);
                       }
                   }
                   if (gbNoTargetTicks > 12 && gbPendingPlace == null) {
                       gbPhase = GodBridgePhase.RECOVERY;
                       gbPhaseTicks = 0;
                       break;
                   }
                   int jumpInterval = Math.max(1, (int) Math.round(gbJumpInterval.getValue()));
                   if (gbPendingPlace == null && gbPlacedBlocks > 0 && gbPlacedBlocks % jumpInterval == 0
                           && mc.player.onGround() && !mc.options.keyJump.isDown()) {
                       gbPhase = GodBridgePhase.JUMP;
                       gbPhaseTicks = 0;
                       gbPlacedBlocks = 0;
                       gbJumpLeftGround = false;
                   }
               }
               case JUMP -> {
                   mc.options.keyShift.setDown(false);
                   float[] rotations = smoothGodBridgeRotate(gbTargetYaw, gbTargetPitch, gbAimSpeed.getValue().floatValue());
                   mc.player.setYRot(rotations[0]);
                   mc.player.setXRot(rotations[1]);
                   if (gbPhaseTicks < 2 && mc.player.onGround() && !mc.options.keyJump.isDown()) {
                       mc.options.keyJump.setDown(true);
                       gbPhaseTicks++;
                   } else {
                       mc.options.keyJump.setDown(false);
                       if (!mc.player.onGround()) {
                           gbJumpLeftGround = true;
                       }
                       if (gbJumpLeftGround && mc.player.getDeltaMovement().y < 0.0 && isGodBridgeAimed()) {
                           tryGodBridgePlace(true);
                       }
                       if (gbJumpLeftGround && mc.player.onGround()) {
                           gbPhase = GodBridgePhase.BRIDGING;
                           gbPhaseTicks = 0;
                           gbJumpLeftGround = false;
                       }
                       gbPhaseTicks++;
                       if (gbPhaseTicks > 30 && mc.player.onGround()) {
                           gbPhase = GodBridgePhase.BRIDGING;
                           gbPhaseTicks = 0;
                           gbJumpLeftGround = false;
                       }
                   }
               }
               case RECOVERY -> {
                   mc.options.keyUse.setDown(false);
                   mc.options.keyShift.setDown(mc.player.onGround() && !gbSneakMode.is("Off"));
                   mc.options.keyLeft.setDown(false);
                   mc.options.keyRight.setDown(false);
                   gbPhaseTicks++;
                   if (gbPhaseTicks >= 3) {
                       gbPhase = isGodBridgeAtLip(movingYaw) || !mc.player.onGround()
                               ? GodBridgePhase.AIM
                               : GodBridgePhase.APPROACH;
                       gbPhaseTicks = 0;
                       gbAimPauseTicks = 0;
                   }
               }
           }
       }

       private void applyGodBridgeLateralCorrection(double lateral, double target, double tolerance) {
           double error = lateral - target;
           if (error > tolerance) {
               mc.options.keyLeft.setDown(true);
               mc.options.keyRight.setDown(false);
           } else if (error < -tolerance) {
               mc.options.keyLeft.setDown(false);
               mc.options.keyRight.setDown(true);
           } else {
               mc.options.keyLeft.setDown(false);
               mc.options.keyRight.setDown(false);
           }
       }

       private boolean isGodBridgeAtLip(float movingYaw) {
           if (mc.player == null || mc.level == null || !mc.player.onGround()) {
               return false;
           }
           BlockPos below = BlockPos.containing(mc.player.getX(), mc.player.getY() - 0.1, mc.player.getZ());
           double rad = Math.toRadians(movingYaw);
           double fx = -Math.sin(rad);
           double fz = Math.cos(rad);
           BlockPos ahead = BlockPos.containing(
                   mc.player.getX() + fx * 0.38,
                   mc.player.getY() - 0.1,
                   mc.player.getZ() + fz * 0.38
           );
           return !mc.level.getBlockState(below).isAir() && mc.level.getBlockState(ahead).isAir();
       }

       private float[] smoothGodBridgeRotate(float yaw, float pitch, float maxStep) {
           float currentYaw = mc.player.getYRot();
           float currentPitch = mc.player.getXRot();
           float yawDiff = wrapAngle(yaw - currentYaw);
           float pitchDiff = pitch - currentPitch;
           float gcd = getGCD();
           float yawStep = Math.max(-maxStep, Math.min(maxStep, yawDiff));
           float pitchStep = Math.max(-maxStep, Math.min(maxStep, pitchDiff));
           yawStep = Math.round(yawStep / gcd) * gcd;
           pitchStep = Math.round(pitchStep / gcd) * gcd;
           if (Math.abs(yawDiff) > gbAimTolerance.getValue() && Math.abs(yawStep) < gcd) {
               yawStep = Math.copySign(gcd, yawDiff);
           }
           if (Math.abs(pitchDiff) > gbAimTolerance.getValue() && Math.abs(pitchStep) < gcd) {
               pitchStep = Math.copySign(gcd, pitchDiff);
           }
           if (Math.abs(yawDiff) <= gbAimTolerance.getValue()) {
               yawStep = 0.0f;
           }
           if (Math.abs(pitchDiff) <= gbAimTolerance.getValue()) {
               pitchStep = 0.0f;
           }
           return new float[] {
                   currentYaw + yawStep,
                   Math.max(-90.0f, Math.min(90.0f, currentPitch + pitchStep))
           };
       }

       private boolean isGodBridgeAimed() {
           return Math.abs(wrapAngle(gbTargetYaw - mc.player.getYRot())) <= gbAimTolerance.getValue()
                   && Math.abs(gbTargetPitch - mc.player.getXRot()) <= gbAimTolerance.getValue();
       }

       private BlockPos getGodBridgePlaceTarget() {
           Vec3 eyePos = mc.player.getEyePosition(1.0f);
           Vec3 lookVec = mc.player.getLookAngle();
           Vec3 endPos = eyePos.add(lookVec.scale(4.5));
           BlockHitResult hit = mc.level.clip(new ClipContext(
                   eyePos,
                   endPos,
                   ClipContext.Block.OUTLINE,
                   ClipContext.Fluid.NONE,
                   mc.player
           ));
           if (hit.getType() != HitResult.Type.BLOCK
                   || (hit.getDirection() == Direction.UP && mc.player.onGround())) {
               return null;
           }
           BlockPos placePos = hit.getBlockPos().relative(hit.getDirection());
           if (!mc.level.getBlockState(placePos).isAir() && !mc.level.getBlockState(placePos).canBeReplaced()) {
               return null;
           }
           return placePos;
       }

       private void tryGodBridgePlace(boolean fallingOnly) {
           if (mc.player == null || mc.level == null || mc.gameMode == null || gbPendingPlace != null) {
               return;
           }
           if (!(mc.player.getMainHandItem().getItem() instanceof BlockItem)) {
               autoselectBlock();
               if (!(mc.player.getMainHandItem().getItem() instanceof BlockItem)) {
                   return;
               }
           }
           if (fallingOnly && mc.player.getDeltaMovement().y >= 0.0) {
               return;
           }
           BlockPos target = getGodBridgePlaceTarget();
           if (target == null) {
               gbNoTargetTicks++;
               return;
           }
           gbNoTargetTicks = 0;
           if (!tryGodBridgeClick()) {
               return;
           }
           mc.startUseItem();
           gbPendingPlace = target;
           gbPendingTicks = 0;
       }

       private boolean tryGodBridgeClick() {
           long now = System.currentTimeMillis();
           if (gbLastClickTime == 0L || now - gbLastClickTime >= gbNextClickDelay) {
               gbLastClickTime = now;
               gbNextClickDelay = generateGodBridgeDelay();
               return true;
           }
           return false;
       }

       private long generateGodBridgeDelay() {
           double cps = Math.max(1.0, Math.min(20.0, gbCps.getValue()));
           long baseDelay = Math.round(1000.0 / cps);
           long variation = random.nextInt(31) - 15;
           return Math.max(50L, baseDelay + variation);
       }

       private void updateGodBridgePending() {
           if (gbPendingPlace == null || mc.level == null) {
               return;
           }
           if (!mc.level.getBlockState(gbPendingPlace).isAir()
                   && !mc.level.getBlockState(gbPendingPlace).canBeReplaced()) {
               gbPendingPlace = null;
               gbPendingTicks = 0;
               gbNoTargetTicks = 0;
               gbPlacedBlocks++;
               if (gbPhase == GodBridgePhase.FIRST_PLACE) {
                   gbPhase = GodBridgePhase.BRIDGING;
                   gbPhaseTicks = 0;
                   gbLastClickTime = 0L;
               }
               return;
           }
           gbPendingTicks++;
           if (gbPendingTicks > 10) {
               gbPendingPlace = null;
               gbPendingTicks = 0;
               gbNoTargetTicks = 0;
               gbPhase = GodBridgePhase.RECOVERY;
               gbPhaseTicks = 0;
               mc.options.keyUse.setDown(false);
           }
       }

       private boolean isFrontAir() {
           if (mc.player == null || mc.level == null) return false;
           float yaw = EventFreeLook.getFreeCameraYaw();
           double rad = Math.toRadians(yaw);
           double fx = -Math.sin(rad);
           double fz = Math.cos(rad);
           double px = mc.player.getX();
           double py = mc.player.getY();
           double pz = mc.player.getZ();
           double checkDist = 0.5;
           BlockPos frontPos = BlockPos.containing(px + fx * checkDist, py - 0.1, pz + fz * checkDist);
           return mc.level.getBlockState(frontPos).isAir();
       }
       private boolean isOnBlockEdge() {
           if (mc.player == null || mc.level == null) return false;
           float yaw = EventFreeLook.getFreeCameraYaw();
           double rad = Math.toRadians(yaw);
           double fx = -Math.sin(rad);
           double fz = Math.cos(rad);
           double px = mc.player.getX();
           double py = mc.player.getY();
           double pz = mc.player.getZ();
           double checkDist = 0.2;
           BlockPos frontPos = BlockPos.containing(px + fx * checkDist, py - 0.1, pz + fz * checkDist);
           boolean frontAir = mc.level.getBlockState(frontPos).isAir();
           BlockPos belowPlayer = BlockPos.containing(px, py - 1.0, pz);
           boolean standingOnBlock = !mc.level.getBlockState(belowPlayer).isAir();
           return frontAir && standingOnBlock;
       }
       private void setMovementKeys(boolean up, boolean down, boolean left, boolean right, boolean jump, boolean use) {
           mc.options.keyUp.setDown(up);
           mc.options.keyDown.setDown(down);
           mc.options.keyLeft.setDown(left);
           mc.options.keyRight.setDown(right);
           mc.options.keyJump.setDown(jump);
           mc.options.keyUse.setDown(use);
       }
       private float getGCD() {
           float f = 1.3F * 0.6F + 0.2F;
           float gcd = f * f * f * 8.0F;
           return gcd * 0.15F;
       }
       private float wrapAngle(float angle) {
           angle %= 360.0f;
           if (angle >= 180.0f) {
               angle -= 360.0f;
           }
           if (angle < -180.0f) {
               angle += 360.0f;
           }
           return angle;
       }
       private void autoselectBlock() {
           if (mc.player == null)
               return;
           if (mc.player.getMainHandItem().getItem() instanceof BlockItem)
               return;
           for (int i = 0; i < 9; i++) {
               ItemStack stack = mc.player.getInventory().getItem(i);
               if (!stack.isEmpty() && stack.getItem() instanceof BlockItem) {
                   mc.player.getInventory().selected = i;
                   break;
               }
           }
       }
       public int getAirTicks() {
           return airTicks;
       }
}
