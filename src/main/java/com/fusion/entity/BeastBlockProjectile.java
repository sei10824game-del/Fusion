package com.fusion.entity;

import com.fusion.FusionTeam;
import com.fusion.registry.ModEntities;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;

/** A chunk of terrain thrown from the bow; detonates on impact. */
public class BeastBlockProjectile extends Projectile {
    private static final EntityDataAccessor<BlockState> STATE = SynchedEntityData.defineId(BeastBlockProjectile.class, EntityDataSerializers.BLOCK_STATE);
    private boolean charged;

    public BeastBlockProjectile(EntityType<? extends BeastBlockProjectile> type, Level level) {
        super(type, level);
    }

    public static BeastBlockProjectile create(Level level, LivingEntity owner, BlockState state, boolean charged) {
        BeastBlockProjectile b = new BeastBlockProjectile(ModEntities.BEAST_BLOCK.get(), level);
        b.setOwner(owner);
        b.entityData.set(STATE, state);
        b.charged = charged;
        return b;
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(STATE, Blocks.STONE.defaultBlockState());
    }

    public BlockState getState() { return entityData.get(STATE); }

    @Override
    protected boolean canHitEntity(Entity e) {
        return !FusionTeam.isTeam(e) && super.canHitEntity(e);
    }

    @Override
    public void tick() {
        super.tick();
        HitResult hr = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
        if (hr.getType() != HitResult.Type.MISS && !ForgeEventFactory.onProjectileImpact(this, hr)) onHit(hr);
        if (isRemoved()) return;
        Vec3 v = getDeltaMovement();
        setPos(getX() + v.x, getY() + v.y, getZ() + v.z);
        setDeltaMovement(v.x * 0.995, v.y - 0.025, v.z * 0.995);
        if (level().isClientSide) {
            level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, getState()), getX(), getY() + 0.3, getZ(), 0, 0, 0);
        } else if (tickCount > 200) discard();
    }

    @Override
    protected void onHit(HitResult hit) {
        if (level().isClientSide || isRemoved()) return;
        ServerLevel sl = (ServerLevel) level();
        sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, getState()), getX(), getY(), getZ(), 40, 0.6, 0.6, 0.6, 0.2);
        level().explode(this, getX(), getY(), getZ(), charged ? 4.6F : 3.2F, Level.ExplosionInteraction.MOB);
        discard();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.put("State", NbtUtils.writeBlockState(getState()));
        tag.putBoolean("Charged", charged);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(STATE, NbtUtils.readBlockState(level().holderLookup(Registries.BLOCK), tag.getCompound("State")));
        charged = tag.getBoolean("Charged");
    }
}
