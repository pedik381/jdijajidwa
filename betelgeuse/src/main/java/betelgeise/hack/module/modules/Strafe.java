package betelgeise.hack.module.modules;

import com.google.common.eventbus.Subscribe;
import betelgeise.hack.event.EventMotion;
import betelgeise.hack.module.Category;
import betelgeise.hack.module.Module;
import betelgeise.hack.utils.MovementUtils;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class Strafe extends Module {

    private double moveSpeed;
    private boolean wasOnGround;

    public Strafe() {
        super("Strafe", Category.MOVE);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        this.moveSpeed = 0.0D;
        this.wasOnGround = false;
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.moveSpeed = 0.0D;
        this.wasOnGround = false;
    }

    @Subscribe
    public void onMotion(EventMotion event) {
        if (mc.player == null || mc.level == null) return;

        // 1. Игнорируем состояния, где стрейфы приведут к моментальному флагу
        if (shouldBypassStrafe()) {
            this.moveSpeed = 0.0D;
            this.wasOnGround = false;
            return;
        }

        boolean isMoving = MovementUtils.isMoving();

        if (!isMoving) {
            this.moveSpeed = 0.0D;
            MovementUtils.setSpeed(0.0F);
            return;
        }

        // 2. Логика движения на земле
        if (mc.player.onGround()) {
            // Базовая скорость на земле с учетом всех эффектов и замедления от предметов
            this.moveSpeed = getBaseMoveSpeed();
            this.wasOnGround = true;

            // Если зажат прыжок, рассчитываем корректный NCP Jump Boost
            if (mc.options.keyJump.isDown()) {
                // При прыжке NCP разрешает первоначальный импульс движения
                double jumpBoostModifier = 0.0D;
                if (mc.player.hasEffect(MobEffects.JUMP)) {
                    jumpBoostModifier = 0.1D * (mc.player.getEffect(MobEffects.JUMP).getAmplifier() + 1);
                }
                
                // Легитный буст скорости при отталкивании от земли
                this.moveSpeed += jumpBoostModifier;
                
                // В зависимости от использования предметов применяем небольшой коэффициентовый сдвиг
                if (mc.player.isUsingItem()) {
                    this.moveSpeed *= 0.2D; // Гасим скорость если игрок ест/стреляет при прыжке
                }
            }
        } else {
            // 3. Логика движения в воздухе (NCP Friction & Friction Decay)
            if (this.wasOnGround) {
                // При первом тике оторванности от земли пересчитываем скорость под NCP Air Friction
                double base = getBaseMoveSpeed();
                
                // Ванильный вычет инерции земли при переходе в воздух
                this.moveSpeed = this.moveSpeed - 0.66D * (this.moveSpeed - base);
                this.wasOnGround = false;
            } else {
                // Стандартное затухание скорости воздуха в Minecraft (Air Drag = 0.91)
                // Для NCP безопасная формула угасания: speed = speed * 0.91F + airAcceleration
                this.moveSpeed = this.moveSpeed * 0.91D + 0.026D;
            }

            // ВАЖНО: Не используем Math.max с базовой скоростью земли!
            // Скорость в воздухе со временем ДОЛЖНА падать ниже ground speed.
            // Ставим минимальный физический порог во избежание микро-стопов (0.005)
            this.moveSpeed = Math.max(this.moveSpeed, 0.005D);
        }

        // 4. Применяем рассчитанную скорость
        MovementUtils.setSpeed((float) this.moveSpeed);
    }

    /**
     * Проверка спец-состояний игрока, при которых стрейфы должны отключаться,
     * чтобы не вызывать флаги NoCheatPlus.
     */
    private boolean shouldBypassStrafe() {
        if (mc.player == null) return true;

        // Жидкости, паутина, лестницы
        if (mc.player.isInWater() || mc.player.isInLava() || mc.player.onClimbable()) {
            return true;
        }

        // Полёт на элитрах или спец-атаки
        if (mc.player.isFallFlying() || mc.player.isAutoSpinAttack()) {
            return true;
        }

        // Творческий режим / полёт
        if (mc.player.getAbilities().flying) {
            return true;
        }

        // Эффекты слепоты и левитации
        if (mc.player.hasEffect(MobEffects.BLINDNESS) || mc.player.hasEffect(MobEffects.LEVITATION)) {
            return true;
        }

        return false;
    }

    /**
     * Расчет базовой скорости движения (NCP Safe Base Speed).
     * Учитывает эффекты Speed, Slowness и зажатие предметов/крауч.
     */
    private double getBaseMoveSpeed() {
        double baseSpeed = 0.2873D;

        if (mc.player != null) {
            // Учитываем замедление от шифта (сникинга)
            if (mc.player.isShiftKeyDown()) {
                baseSpeed *= 0.3D;
            }

            // Учитываем замедление при использовании предметов (еда, зелья, лук, щит)
            if (mc.player.isUsingItem()) {
                baseSpeed *= 0.2D;
            }

            // Зелье скорости (Speed)
            if (mc.player.hasEffect(MobEffects.MOVEMENT_SPEED)) {
                int amplifier = mc.player.getEffect(MobEffects.MOVEMENT_SPEED).getAmplifier();
                baseSpeed *= 1.0D + 0.2D * (amplifier + 1);
            }

            // Зелье замедления (Slowness)
            if (mc.player.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)) {
                int amplifier = mc.player.getEffect(MobEffects.MOVEMENT_SLOWDOWN).getAmplifier();
                double slowFactor = 1.0D - 0.15D * (amplifier + 1);
                baseSpeed *= Math.max(slowFactor, 0.0D);
            }
        }

        return baseSpeed;
    }
}