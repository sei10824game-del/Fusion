package com.fusion.entity;

import com.fusion.FusionTeam;
import com.fusion.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;

/** Bone scattered by the Mutant Beast's final explosion. */
public class BoneShard extends Projectile implements ItemSupplier {
    public BoneShard(EntityType<? extends BoneShard> type, Level level) {
        super(type, level);
    }

    public static BoneShard create(Level level, LivingEntity owner) {
        BoneShard b = new BoneShard(ModEntities.BONE_SHARD.get(), level);
        b.setOwner(owner);
        return b;
    }

    @Override protected void defineSynchedData() { }

    @Override public ItemStack getItem() { return new ItemStack(Items.BONE); }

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
        setDeltaMovement(v.x * 0.99, v.y - 0.045, v.z * 0.99);
        if (!level().isClientSide && tickCount > 160) discard();
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        if (level().isClientSide) return;
        Entity owner = getOwner();
        hit.getEntity().hurt(damageSources().mobProjectile(this, owner instanceof LivingEntity l ? l : null), 9.0F);
        ((net.minecraft.server.level.ServerLevel) level()).sendParticles(ParticleTypes.CRIT, getX(), getY(), getZ(), 8, 0.2, 0.2, 0.2, 0.2);
        discard();
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (!level().isClientSide && hit.getType() == HitResult.Type.BLOCK) {
            ((net.minecraft.server.level.ServerLevel) level()).sendParticles(ParticleTypes.CLOUD, getX(), getY(), getZ(), 4, 0.1, 0.1, 0.1, 0.02);
            discard();
        }
    }
}
