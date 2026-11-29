package com.fusion.entity;

import com.fusion.FusionTeam;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * Creeper head on a zombie body, Enderman eyes. Fights like a zombie and keeps hitting while the
 * fuse burns; 1.5 s before detonation it blinks behind its victim. Charged variant hits harder and blows bigger.
 */
public class CreeperEnderZombie extends Zombie implements net.minecraft.world.entity.PowerableMob {
    @Override public boolean isPowered() { return isCharged(); }
    private static final EntityDataAccessor<Integer> FUSE = SynchedEntityData.defineId(CreeperEnderZombie.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> CHARGED = SynchedEntityData.defineId(CreeperEnderZombie.class, EntityDataSerializers.BOOLEAN);
    public static final int FUSE_TIME = 60;
    public static final int TELEPORT_AT = 30; // 1.5 s before the blast
    private static final UUID CHARGE_DMG = UUID.fromString("5b1f3f6e-9a53-4c43-9d36-3f2b6a1d0c01");

    public CreeperEnderZombie(EntityType<? extends Zombie> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Zombie.createAttributes()
                .add(Attributes.MAX_HEALTH, 32.0)
                .add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.ATTACK_DAMAGE, 4.0)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.SPAWN_REINFORCEMENTS_CHANCE, 0.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(FUSE, -1);
        entityData.define(CHARGED, false);
    }

    public int getFuse() { return entityData.get(FUSE); }
    public boolean isCharged() { return entityData.get(CHARGED); }

    public void setCharged(boolean c) {
        entityData.set(CHARGED, c);
        var dmg = getAttribute(Attributes.ATTACK_DAMAGE);
        if (dmg != null) {
            dmg.removeModifier(CHARGE_DMG);
            if (c) {
                dmg.addTransientModifier(new AttributeModifier(CHARGE_DMG, "charged", 3.0, AttributeModifier.Operation.ADDITION));
            }
        }
    }

    @Override protected boolean isSunSensitive() { return false; }
    @Override public boolean convertsInWater() { return false; }
    @Override public boolean isBaby() { return false; }

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (FusionTeam.ignoresDamage(src)) return false;
        return super.hurt(src, amount);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            if (getFuse() >= 0 && tickCount % 2 == 0) {
                level().addParticle(ParticleTypes.PORTAL, getRandomX(0.5), getRandomY(), getRandomZ(0.5), 0, 0.1, 0);
            }
            return;
        }
        if (!isAlive()) return;
        LivingEntity t = getTarget();
        int f = getFuse();
        if (f < 0) {
            if (t != null && t.isAlive() && distanceToSqr(t) <= 16.0 && random.nextInt(8) == 0) {
                entityData.set(FUSE, FUSE_TIME);
                playSound(SoundEvents.CREEPER_PRIMED, 1.0F, 0.7F);
                gameEvent(net.minecraft.world.level.gameevent.GameEvent.PRIME_FUSE);
            }
            return;
        }
        f--;
        if (f == TELEPORT_AT && t != null && t.isAlive()) teleportBehind(t);
        if (f <= 0) {
            explode();
        } else {
            entityData.set(FUSE, f);
        }
    }

    private void teleportBehind(LivingEntity t) {
        Vec3 back = t.getLookAngle().multiply(1, 0, 1);
        back = back.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : back.normalize().scale(-1.8);
        Vec3 from = position();
        for (int i = 0; i < 6; i++) {
            double ox = back.x + (i == 0 ? 0 : (random.nextDouble() - 0.5) * 2.0);
            double oz = back.z + (i == 0 ? 0 : (random.nextDouble() - 0.5) * 2.0);
            double x = t.getX() + ox, y = t.getY(), z = t.getZ() + oz;
            if (level().noCollision(this, getBoundingBox().move(x - getX(), y - getY(), z - getZ()))) {
                burst(from);
                teleportTo(x, y, z);
                getNavigation().stop();
                burst(position());
                lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, t.getEyePosition());
                level().playSound(null, x, y, z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.0F, 1.2F);
                return;
            }
        }
    }

    private void burst(Vec3 p) {
        if (level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.REVERSE_PORTAL, p.x, p.y + 1.0, p.z, 24, 0.3, 0.8, 0.3, 0.15);
        }
    }

    private void explode() {
        float power = isCharged() ? 5.0F : 2.8F;
        level().explode(this, getX(), getY(0.5), getZ(), power, Level.ExplosionInteraction.MOB);
        discard();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Charged", isCharged());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setCharged(tag.getBoolean("Charged"));
    }

    @Override
    protected net.minecraft.sounds.SoundEvent getAmbientSound() { return SoundEvents.ZOMBIE_AMBIENT; }
}
