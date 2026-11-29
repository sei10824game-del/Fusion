package com.fusion.entity;

import com.fusion.FusionTeam;
import com.fusion.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * All of the Mutant Beast's arrows. Can hover ("hold"), teleport next to / around its target and then
 * launch itself, which is what the clone-arrow attack is built from.
 */
public class BeastArrow extends AbstractArrow {
    public static final int BOMB = 0, SLOW = 1, POISON = 2, WEAKNESS = 3, RING = 4, MINI = 5;

    private static final EntityDataAccessor<Integer> MODE = SynchedEntityData.defineId(BeastArrow.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> HOLD = SynchedEntityData.defineId(BeastArrow.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> CHARGED = SynchedEntityData.defineId(BeastArrow.class, EntityDataSerializers.BOOLEAN);

    private int age = 0;
    private int tpTick = -1, launchTick = -1;
    private int tpMode = 0;          // 0 random point near target, 1 ring slot
    private float tpAngle = 0F;
    @Nullable private UUID targetId;

    public BeastArrow(EntityType<? extends BeastArrow> type, Level level) {
        super(type, level);
        pickup = Pickup.DISALLOWED;
        setNoGravity(true);
    }

    public static BeastArrow create(Level level, LivingEntity owner, int mode, boolean charged) {
        BeastArrow a = new BeastArrow(ModEntities.BEAST_ARROW.get(), level);
        a.setOwner(owner);
        a.entityData.set(MODE, mode);
        a.entityData.set(CHARGED, charged);
        return a;
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(MODE, BOMB);
        entityData.define(HOLD, false);
        entityData.define(CHARGED, false);
    }

    public int getMode() { return entityData.get(MODE); }
    public boolean isHold() { return entityData.get(HOLD); }
    public boolean isCharged() { return entityData.get(CHARGED); }

    /** Make this arrow hover until it teleports at tpTick (age) and launches at launchTick (age). */
    public void script(@Nullable LivingEntity target, int tpTick, int tpMode, float tpAngle, int launchTick) {
        this.targetId = target == null ? null : target.getUUID();
        this.tpTick = tpTick;
        this.tpMode = tpMode;
        this.tpAngle = tpAngle;
        this.launchTick = launchTick;
        entityData.set(HOLD, true);
    }

    @Nullable
    private LivingEntity target() {
        if (targetId == null || !(level() instanceof ServerLevel sl)) return null;
        Entity e = sl.getEntity(targetId);
        return e instanceof LivingEntity l && l.isAlive() ? l : null;
    }

    @Override
    public void tick() {
        if (isHold()) {
            baseTick();
            setDeltaMovement(Vec3.ZERO);
            if (level().isClientSide) {
                if (tickCount % 3 == 0) level().addParticle(ParticleTypes.PORTAL, getX(), getY(), getZ(), 0, 0, 0);
                return;
            }
            age++;
            LivingEntity t = target();
            if (t == null && targetId != null) { discard(); return; }
            if (age == tpTick && t != null) doTeleport(t);
            if (t != null) aimAt(t);
            if (age >= launchTick && t != null) launch(t);
            if (age > 400) discard();
            return;
        }
        super.tick();
        if (!level().isClientSide) {
            age++;
            if (getMode() == MINI && tickCount % 2 == 0 && level() instanceof ServerLevel sl)
                sl.sendParticles(ParticleTypes.SMOKE, getX(), getY(), getZ(), 1, 0, 0, 0, 0);
            if (age > 300) discard();
        } else if (tickCount % 2 == 0) {
            level().addParticle(trail(), getX(), getY(), getZ(), 0, 0, 0);
        }
    }

    private net.minecraft.core.particles.ParticleOptions trail() {
        return switch (getMode()) {
            case POISON -> ParticleTypes.HAPPY_VILLAGER;
            case SLOW -> ParticleTypes.SNOWFLAKE;
            case WEAKNESS -> ParticleTypes.SMOKE;
            case MINI -> ParticleTypes.FLAME;
            default -> ParticleTypes.WITCH;
        };
    }

    private void aimAt(LivingEntity t) {
        Vec3 d = t.position().add(0, t.getBbHeight() * 0.5, 0).subtract(position());
        double h = Math.sqrt(d.x * d.x + d.z * d.z);
        setYRot((float) (Math.atan2(d.x, d.z) * 180.0 / Math.PI));
        setXRot((float) (Math.atan2(d.y, h) * 180.0 / Math.PI));
        yRotO = getYRot();
        xRotO = getXRot();
    }

    private void doTeleport(LivingEntity t) {
        ServerLevel sl = (ServerLevel) level();
        sl.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY(), getZ(), 10, 0.2, 0.2, 0.2, 0.05);
        double ang, rad, y;
        if (tpMode == 1) { ang = tpAngle; rad = 5.0; y = t.getY() + t.getBbHeight() * 0.5; }
        else { ang = random.nextDouble() * Math.PI * 2; rad = 4.0 + random.nextDouble() * 1.5; y = t.getEyeY() + 0.3 + random.nextDouble(); }
        setPos(t.getX() + Math.cos(ang) * rad, y, t.getZ() + Math.sin(ang) * rad);
        sl.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY(), getZ(), 10, 0.2, 0.2, 0.2, 0.05);
        sl.playSound(null, getX(), getY(), getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 0.6F, 1.6F);
    }

    private void launch(LivingEntity t) {
        entityData.set(HOLD, false);
        Vec3 d = t.position().add(0, t.getBbHeight() * 0.5, 0).subtract(position());
        shoot(d.x, d.y, d.z, 2.3F, 0.0F);
        setNoGravity(true);
        playSound(SoundEvents.ARROW_SHOOT, 1.0F, 1.3F);
    }

    private boolean friend(Entity e) { return FusionTeam.isTeam(e); }

    @Override
    protected boolean canHitEntity(Entity e) {
        return !isHold() && !friend(e) && super.canHitEntity(e);
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        if (level().isClientSide) return;
        Entity e = hit.getEntity();
        Entity owner = getOwner();
        boolean c = isCharged();
        switch (getMode()) {
            case BOMB -> detonate(c ? 3.6F : 2.6F);
            case MINI -> detonate(c ? 6.0F : 4.2F);
            default -> {
                e.hurt(damageSources().arrow(this, owner == null ? this : owner), getMode() == RING ? 8 : 6);
                if (e instanceof LivingEntity le) {
                    switch (getMode()) {
                        case SLOW -> le.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 160, c ? 3 : 2), owner);
                        case POISON -> le.addEffect(new MobEffectInstance(MobEffects.POISON, 200, c ? 2 : 1), owner);
                        case WEAKNESS -> le.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 240, c ? 2 : 1), owner);
                        default -> { }
                    }
                }
                puff();
                discard();
            }
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        if (level().isClientSide) return;
        switch (getMode()) {
            case BOMB -> detonate(isCharged() ? 3.6F : 2.6F);
            case MINI -> detonate(isCharged() ? 6.0F : 4.2F);
            default -> { puff(); discard(); }
        }
    }

    private void puff() {
        ((ServerLevel) level()).sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY(), getZ(), 12, 0.2, 0.2, 0.2, 0.1);
    }

    private void detonate(float power) {
        level().explode(this, getX(), getY(), getZ(), power, Level.ExplosionInteraction.MOB);
        discard();
    }

    @Override
    protected ItemStack getPickupItem() { return ItemStack.EMPTY; }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Mode", getMode());
        tag.putBoolean("Charged", isCharged());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(MODE, tag.getInt("Mode"));
        entityData.set(CHARGED, tag.getBoolean("Charged"));
    }
}
