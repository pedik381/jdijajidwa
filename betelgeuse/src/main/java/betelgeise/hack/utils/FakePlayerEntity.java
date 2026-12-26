package betelgeise.hack.utils;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public class FakePlayerEntity extends RemotePlayer {

    private final String  moveMode;
    private final float   moveSpeed;
    private final int     jumpDelay;
    private final boolean immortal;

    private PlayerInfo fakePlayerInfo;
    private int    tickCounter = 0;
    private int    strafeDir   = 1;
    private double strafeTimer = 0.0;
    private int    jumpTimer   = 0;

    public FakePlayerEntity(ClientLevel level,
                            String name,
                            float health,
                            boolean copyInv,
                            boolean immortal,
                            String moveMode,
                            float moveSpeed,
                            int jumpDelay) {
        super(level, new GameProfile(UUID.randomUUID(), name));
        this.moveMode  = moveMode;
        this.moveSpeed = moveSpeed;
        this.jumpDelay = jumpDelay;
        this.immortal  = immortal;
        this.fakePlayerInfo = new PlayerInfo(getGameProfile(), false);

        if (health <= 20.0f) setHealth(health);
        else { setHealth(20.0f); setAbsorptionAmount(health - 20.0f); }

        if (copyInv) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
                Inventory src = mc.player.getInventory();
                Inventory dst = this.getInventory();
                for (int i = 0; i < src.getContainerSize(); i++) dst.setItem(i, src.getItem(i).copy());
            }
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!immortal && (getHealth() <= 0.0f || isDeadOrDying())) return;
        if (immortal && getHealth() < 20.0f) setHealth(20.0f);

        tickCounter++;
        jumpTimer++;

        switch (moveMode.toLowerCase()) {
            case "static" -> setDeltaMovement(0, getDeltaMovement().y, 0);

            case "strafe" -> {
                strafeTimer++;
                if (strafeTimer > 30 + (tickCounter % 20)) { strafeDir = -strafeDir; strafeTimer = 0; }
                double yawRad = Math.toRadians(getYRot());
                double dx = -Math.sin(yawRad) * strafeDir * moveSpeed;
                double dz =  Math.cos(yawRad) * strafeDir * moveSpeed;
                setDeltaMovement(dx, getDeltaMovement().y, dz);
                if (onGround() && jumpTimer >= jumpDelay) {
                    setDeltaMovement(getDeltaMovement().x, 0.42, getDeltaMovement().z);
                    jumpTimer = 0;
                }
            }

            case "jump" -> {
                setDeltaMovement(0, getDeltaMovement().y, 0);
                if (onGround() && jumpTimer >= jumpDelay) {
                    setDeltaMovement(0, 0.42, 0);
                    jumpTimer = 0;
                }
            }

            case "high_jump" -> {
                setDeltaMovement(0, getDeltaMovement().y, 0);
                if (onGround() && jumpTimer >= jumpDelay) {
                    setDeltaMovement(0, 0.65, 0);
                    jumpTimer = 0;
                }
            }

            case "low" -> setDeltaMovement(0, Math.min(getDeltaMovement().y, -0.1), 0);

            case "random" -> {
                int phase = (tickCounter / 40) % 4;
                switch (phase) {
                    case 0 -> setDeltaMovement(0, getDeltaMovement().y, 0);
                    case 1, 2 -> {
                        strafeDir = (tickCounter / 20) % 2 == 0 ? 1 : -1;
                        double yawRad = Math.toRadians(getYRot());
                        setDeltaMovement(
                                -Math.sin(yawRad) * strafeDir * moveSpeed,
                                getDeltaMovement().y,
                                 Math.cos(yawRad) * strafeDir * moveSpeed
                        );
                    }
                    case 3 -> { if (onGround()) setDeltaMovement(0, 0.42, 0); }
                }
            }
        }
    }

    @Override
    public boolean hurtClient(DamageSource source) {
        if (immortal) { this.hurtTime = 10; this.hurtDuration = 10; return false; }
        return super.hurtClient(source);
    }

    @Nullable
    @Override
    protected PlayerInfo getPlayerInfo() {
        if (fakePlayerInfo != null) return fakePlayerInfo;
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() == null || mc.player == null) return null;
        return mc.getConnection().getPlayerInfo(mc.player.getUUID());
    }

    public void spawn() {
        unsetRemoved();
        ClientLevel lvl = (ClientLevel) level();
        if (lvl != null) lvl.addEntity(this);
    }

    public void despawn() {
        ClientLevel lvl = (ClientLevel) level();
        if (lvl != null) lvl.removeEntity(getId(), Entity.RemovalReason.DISCARDED);
        setRemoved(Entity.RemovalReason.DISCARDED);
    }
}