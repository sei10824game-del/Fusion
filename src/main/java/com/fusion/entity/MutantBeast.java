package com.fusion.entity;

import com.fusion.FusionTeam;
import com.fusion.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;

import javax.annotation.Nullable;
import java.util.*;

/**
 * Mutant Beast = Mutant Zombie body + Mutant Skeleton bow and ribs + Mutant Enderman back arms + Mutant Creeper legs.
 * Phase 1 : two ender arms, attacks 1-7.  Phase 2 (half health): lightning charges it, four arms, attacks 8-9,
 * every arm fires its own bow shots. Death: each arm splits off as a minion and revives it with 1/4 health;
 * after the last arm it implodes, then explodes and scatters bones.
 */
public class MutantBeast extends Monster implements net.minecraft.world.entity.PowerableMob {
    @Override public boolean isPowered() { return isCharged(); }
    // ---- attack ids ----
    public static final int NONE = 0, LEAP = 1, DEVOUR = 2, QUAKE = 3, ROAR = 4, BURST = 5, CLONES = 6, MINI = 7,
            BOMBARD = 8, GRAB = 9, MELEE = 10, TRANSFORM = 11, REVIVE = 12, DEATH = 13;
    // ---- entity events (client animation markers) ----
    public static final byte EVT_JUMP = 80, EVT_SLAM = 81, EVT_FIRE = 82, EVT_ARMFIRE = 83 /*..86*/, EVT_ROAR = 87,
            EVT_GRAB = 88, EVT_EAT = 89, EVT_SMASH = 90, EVT_PUNCH = 91, EVT_BLAST = 92;
    private static final int[] COOLDOWN = {0, 200, 260, 150, 700, 110, 320, 170, 420, 380, 36, 0, 0, 0};

    private static final EntityDataAccessor<Integer> ATTACK = SynchedEntityData.defineId(MutantBeast.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> CHARGED = SynchedEntityData.defineId(MutantBeast.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DETACHED = SynchedEntityData.defineId(MutantBeast.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DRAW = SynchedEntityData.defineId(MutantBeast.class, EntityDataSerializers.INT);
    @SuppressWarnings("unchecked")
    private static final EntityDataAccessor<Integer>[] ARM_T = new EntityDataAccessor[4];
    static {
        for (int i = 0; i < 4; i++) ARM_T[i] = SynchedEntityData.defineId(MutantBeast.class, EntityDataSerializers.INT);
    }
    private static final UUID CHARGE_DMG = UUID.fromString("0d6f9d3e-2a41-4c7e-b3e0-8f1c7a5b9e11");
    private static final UUID CHARGE_SPD = UUID.fromString("0d6f9d3e-2a41-4c7e-b3e0-8f1c7a5b9e12");

    // ---- client-side animation state ----
    public int attackTicks;
    public final int[] evt = new int[16];

    // ---- server-side state ----
    private final ServerBossEvent bossBar = new ServerBossEvent(Component.translatable("entity.fusion.mutant_beast"),
            BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS);
    private int attackT, globalCd = 40, invul, pendingEvent;
    private boolean finalDeath, forceKill;
    private final int[] cd = new int[14];
    private final int[] aux = new int[6];
    private final List<LivingEntity> victims = new ArrayList<>();
    private final List<Vec3> victimStart = new ArrayList<>();
    private final UUID[] armVictim = new UUID[4];
    private final int[] armHold = new int[4], armCd = new int[4], armAge = new int[4];
    private final Vec3[] armStart = new Vec3[4];
    private final List<Wave> waves = new ArrayList<>();
    private final List<Fissure> fissures = new ArrayList<>();

    private static final class Wave {
        Vec3 pos, dir; double travelled, max; boolean charged;
        Wave(Vec3 p, Vec3 d, double m, boolean c) { pos = p; dir = d; max = m; charged = c; }
    }
    private static final class Fissure {
        Vec3 origin, dir; double dist, max, delay;
        Fissure(Vec3 o, Vec3 d, double m, double delay) { origin = o; dir = d; max = m; this.delay = delay; }
    }

    public MutantBeast(EntityType<? extends MutantBeast> type, Level level) {
        super(type, level);
        setMaxUpStep(1.6F);
        setPersistenceRequired();
        xpReward = 2500;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 800.0)
                .add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.ATTACK_DAMAGE, 24.0)
                .add(Attributes.FOLLOW_RANGE, 64.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.ARMOR, 12.0)
                .add(Attributes.ARMOR_TOUGHNESS, 4.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(ATTACK, NONE);
        entityData.define(CHARGED, false);
        entityData.define(DETACHED, 0);
        entityData.define(DRAW, 0);
        for (int i = 0; i < 4; i++) entityData.define(ARM_T[i], -1);
    }

    // ===================================================== accessors (also used by client model) =====================
    public int getAttack() { return entityData.get(ATTACK); }
    public boolean isCharged() { return entityData.get(CHARGED); }
    public int getDraw() { return entityData.get(DRAW); }
    public int getArmTarget(int i) { return entityData.get(ARM_T[i]); }
    public boolean armVisible(int i) { return (i < 2 || isCharged()) && (entityData.get(DETACHED) & (1 << i)) == 0; }
    public boolean armDetached(int i) { return (entityData.get(DETACHED) & (1 << i)) != 0; }

    private void setAttack(int a) { entityData.set(ATTACK, a); }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (ATTACK.equals(key)) attackTicks = 0;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id >= 80 && id < 96) evt[id - 80] = tickCount;
        else super.handleEntityEvent(id);
    }

    // ===================================================== goals =====================================================
    @Override
    protected void registerGoals() {
        goalSelector.addGoal(2, new ChaseGoal());
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 32.0F));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    private class ChaseGoal extends Goal {
        ChaseGoal() { setFlags(EnumSet.of(Flag.MOVE)); }
        @Override public boolean canUse() { LivingEntity t = getTarget(); return t != null && t.isAlive() && getAttack() == NONE; }
        @Override public boolean canContinueToUse() { return canUse(); }
        @Override public void stop() { getNavigation().stop(); }
        @Override public void tick() {
            LivingEntity t = getTarget();
            if (t == null) return;
            getLookControl().setLookAt(t, 30, 30);
            double d = distanceTo(t);
            if (d > 10) getNavigation().moveTo(t, 1.0);
            else getNavigation().stop();
        }
    }

    // ===================================================== boss bar / damage ========================================
    @Override public void startSeenByPlayer(ServerPlayer p) { super.startSeenByPlayer(p); bossBar.addPlayer(p); }
    @Override public void stopSeenByPlayer(ServerPlayer p) { super.stopSeenByPlayer(p); bossBar.removePlayer(p); }
    @Override public boolean canBeLeashed(Player p) { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean removeWhenFarAway(double d) { return false; }
    @Override public boolean causeFallDamage(float f, float m, DamageSource s) { return false; }
    @Override public boolean canChangeDimensions() { return false; }
    @Override protected float getSoundVolume() { return 2.0F; }
    @Override public float getVoicePitch() { return 0.55F; }
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.RAVAGER_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource s) { return SoundEvents.RAVAGER_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.RAVAGER_DEATH; }

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (FusionTeam.ignoresDamage(src)) return false;
        if (src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) forceKill = true;
        else if (invul > 0) return false;
        return super.hurt(src, amount);
    }

    /** Lethal damage is intercepted here: transform / revive with an arm / final death sequence. */
    @Override
    public void setHealth(float h) {
        if (h <= 0 && !level().isClientSide && !forceKill) {
            if (pendingEvent == 0 && getAttack() < TRANSFORM) {
                if (!isCharged()) pendingEvent = TRANSFORM;
                else if (armsLeft() > 0) pendingEvent = REVIVE;
                else { pendingEvent = DEATH; finalDeath = true; }
            }
            h = 1.0F;
        }
        super.setHealth(h);
    }

    private int armsLeft() {
        int n = 0;
        for (int i = 0; i < 4; i++) if (!armDetached(i)) n++;
        return n;
    }

    private void applyCharged() {
        var dmg = getAttribute(Attributes.ATTACK_DAMAGE);
        var spd = getAttribute(Attributes.MOVEMENT_SPEED);
        if (dmg != null) { dmg.removeModifier(CHARGE_DMG); dmg.addTransientModifier(new AttributeModifier(CHARGE_DMG, "charged", 0.3, AttributeModifier.Operation.MULTIPLY_BASE)); }
        if (spd != null) { spd.removeModifier(CHARGE_SPD); spd.addTransientModifier(new AttributeModifier(CHARGE_SPD, "charged", 0.12, AttributeModifier.Operation.MULTIPLY_BASE)); }
    }

    // ===================================================== tick =====================================================
    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide) { clientTick(); return; }
    }

    private void clientTick() {
        if (getAttack() != NONE) attackTicks++;
        if (isCharged() && random.nextInt(2) == 0) {
            level().addParticle(ParticleTypes.ELECTRIC_SPARK, getRandomX(1.0), getRandomY(), getRandomZ(1.0), 0, 0, 0);
        }
        for (int i = 0; i < 4; i++) {
            if (armVisible(i) && random.nextInt(6) == 0) {
                Vec3 p = armBase(i);
                level().addParticle(ParticleTypes.PORTAL, p.x, p.y + random.nextDouble() * 2.0, p.z, 0, 0.1, 0);
            }
        }
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        bossBar.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0.0F, 1.0F));
        if (invul > 0) invul--;
        for (int i = 0; i < cd.length; i++) if (cd[i] > 0) cd[i]--;
        tickWaves();
        tickFissures();
        tickArms();

        if (pendingEvent != 0) {
            int ev = pendingEvent;
            pendingEvent = 0;
            startAttack(ev);
        } else if (!isCharged() && getAttack() < TRANSFORM && getHealth() <= getMaxHealth() * 0.5F) {
            startAttack(TRANSFORM);
        }
        int a = getAttack();
        if (a != NONE) {
            attackT++;
            tickAttack(a);
        } else {
            if (globalCd > 0) globalCd--;
            if (getDraw() != 0) entityData.set(DRAW, 0);
            chooseAttack();
        }
    }

    // ===================================================== attack selection =========================================
    private void chooseAttack() {
        LivingEntity t = getTarget();
        if (t == null || !t.isAlive() || globalCd > 0) return;
        double d = distanceTo(t);
        boolean los = hasLineOfSight(t), c = isCharged();
        List<Integer> pool = new ArrayList<>();
        if (cd[MELEE] <= 0 && d <= 6.0) for (int i = 0; i < 6; i++) pool.add(MELEE);
        if (cd[LEAP] <= 0 && d >= 7 && d <= 40 && los) for (int i = 0; i < 3; i++) pool.add(LEAP);
        if (cd[DEVOUR] <= 0 && d <= 16 && armsReady() > 0) for (int i = 0; i < 3; i++) pool.add(DEVOUR);
        if (cd[QUAKE] <= 0 && d >= 4 && d <= 26) for (int i = 0; i < 3; i++) pool.add(QUAKE);
        if (cd[ROAR] <= 0 && aliveMinions() <= 1) for (int i = 0; i < 2; i++) pool.add(ROAR);
        if (cd[BURST] <= 0 && d >= 7 && d <= 42 && los) for (int i = 0; i < 3; i++) pool.add(BURST);
        if (cd[CLONES] <= 0 && d >= 8 && d <= 42) for (int i = 0; i < 2; i++) pool.add(CLONES);
        if (cd[MINI] <= 0 && d >= 6 && d <= 42 && los) for (int i = 0; i < 3; i++) pool.add(MINI);
        if (c) {
            if (cd[BOMBARD] <= 0 && d <= 40) for (int i = 0; i < 3; i++) pool.add(BOMBARD);
            if (cd[GRAB] <= 0 && d <= 18 && armsReady() > 0) for (int i = 0; i < 3; i++) pool.add(GRAB);
        }
        if (pool.isEmpty()) return;
        startAttack(pool.get(random.nextInt(pool.size())));
    }

    private int armsReady() {
        int n = 0;
        for (int i = 0; i < 4; i++) if (armVisible(i) && armVictim[i] == null && armCd[i] <= 0) n++;
        return n;
    }

    private int aliveMinions() {
        return level().getEntitiesOfClass(CreeperEnderZombie.class, getBoundingBox().inflate(48)).size();
    }

    /** debug/command hook */
    public void forceAttack(int id) { startAttack(id); }

    private void startAttack(int id) {
        abortAttack();
        attackT = -1; // incremented before the first tick so t==0 is processed
        Arrays.fill(aux, 0);
        setAttack(id);
    }

    private void abortAttack() {
        victims.clear();
        victimStart.clear();
        for (int i = 0; i < 4; i++) if (armVictim[i] == null) entityData.set(ARM_T[i], -1);
        entityData.set(DRAW, 0);
    }

    private void endAttack(int extraCd) {
        int a = getAttack();
        if (a < COOLDOWN.length) cd[a] = COOLDOWN[a];
        abortAttack();
        setAttack(NONE);
        globalCd = (isCharged() ? 12 : 26) + random.nextInt(10) + extraCd;
    }

    // ===================================================== helpers ==================================================
    private Vec3 local(double right, double up, double fwd) {
        float yaw = yBodyRot * Mth.DEG_TO_RAD;
        double fx = -Mth.sin(yaw), fz = Mth.cos(yaw), rx = -Mth.cos(yaw), rz = -Mth.sin(yaw);
        return position().add(rx * right + fx * fwd, up, rz * right + fz * fwd);
    }

    private Vec3 bowPos() { return local(1.9, 3.5, 2.2); }

    /** Shoulder base of ender arm i (world). */
    private Vec3 armBase(int i) { return local((i % 2 == 0 ? 1 : -1) * (0.75 + (i / 2) * 0.75), 4.5 - (i / 2) * 0.7, -0.75); }

    private Vec3 handPos(int i) {
        double s = i % 2 == 0 ? 1 : -1;
        return local(s * (1.8 + 0.9 * (i / 2)), 5.6 - 0.6 * (i / 2), 0.3);
    }

    private void faceTo(Vec3 p, float step) {
        float yaw = (float) (Mth.atan2(p.z - getZ(), p.x - getX()) * Mth.RAD_TO_DEG) - 90.0F;
        setYRot(Mth.approachDegrees(getYRot(), yaw, step));
        yBodyRot = getYRot();
        yHeadRot = getYRot();
    }

    private void face(LivingEntity t, float step) { faceTo(t.position(), step); }

    private void stopMove() { getNavigation().stop(); }

    @Nullable private LivingEntity target() {
        LivingEntity t = getTarget();
        return t != null && t.isAlive() ? t : null;
    }

    private void snd(SoundEvent s, float vol, float pitch) {
        level().playSound(null, getX(), getY(), getZ(), s, SoundSource.HOSTILE, vol, pitch);
    }

    private ServerLevel sl() { return (ServerLevel) level(); }

    private boolean grief() { return ForgeEventFactory.getMobGriefingEvent(level(), this); }

    private void explode(Vec3 p, float power) {
        level().explode(this, p.x, p.y, p.z, power, Level.ExplosionInteraction.MOB);
    }

    private List<LivingEntity> enemiesNear(Vec3 c, double r) {
        List<LivingEntity> l = level().getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(r),
                e -> e != this && !FusionTeam.isTeam(e) && e.isAlive() && !(e instanceof Player p && (p.isCreative() || p.isSpectator())));
        l.removeIf(e -> e.position().distanceTo(c) > r);
        return l;
    }

    private void knock(LivingEntity e, Vec3 from, double h, double v) {
        Vec3 d = e.position().subtract(from).multiply(1, 0, 1);
        d = d.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : d.normalize();
        e.setDeltaMovement(e.getDeltaMovement().add(d.x * h, v, d.z * h));
        e.hurtMarked = true;
    }

    private void hurtArea(Vec3 c, double r, float dmg, double kh, double kv) {
        for (LivingEntity e : enemiesNear(c, r)) {
            float f = (float) (1.0 - 0.5 * e.position().distanceTo(c) / r);
            e.hurt(damageSources().mobAttack(this), dmg * f);
            knock(e, c, kh, kv);
        }
    }

    private void pin(LivingEntity e, Vec3 p) {
        if (e instanceof ServerPlayer sp) sp.connection.teleport(p.x, p.y, p.z, sp.getYRot(), sp.getXRot());
        else e.teleportTo(p.x, p.y, p.z);
        e.setDeltaMovement(Vec3.ZERO);
        e.fallDistance = 0;
        e.hurtMarked = true;
    }

    private void tpFx(Vec3 p) {
        sl().sendParticles(ParticleTypes.REVERSE_PORTAL, p.x, p.y + 1, p.z, 30, 0.4, 0.8, 0.4, 0.2);
        sl().sendParticles(ParticleTypes.PORTAL, p.x, p.y + 1, p.z, 30, 0.4, 0.8, 0.4, 0.5);
        level().playSound(null, p.x, p.y, p.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.2F, 0.8F);
    }

    /** horizontal velocity needed to cover (dx,dz) with a vanilla jump of initial vy, accounting for drag. */
    private Vec3 leapVelocity(double dx, double dz, double dy, double vy0) {
        double y = 0, vy = vy0;
        int T = 0;
        boolean up = true;
        for (int i = 0; i < 120; i++) {
            y += vy; vy = (vy - 0.08) * 0.98; T++;
            if (vy < 0) up = false;
            if (!up && y <= dy) break;
        }
        double k = (1 - Math.pow(0.91, T)) / 0.09;
        return new Vec3(dx / k, vy0, dz / k);
    }

    private void leap(Vec3 dest, double vy) {
        Vec3 v = leapVelocity(dest.x - getX(), dest.z - getZ(), dest.y - getY(), vy);
        double h = Math.sqrt(v.x * v.x + v.z * v.z);
        if (h > 2.0) v = new Vec3(v.x / h * 2.0, v.y, v.z / h * 2.0);
        setDeltaMovement(v);
        hasImpulse = true;
        setOnGround(false);
        level().broadcastEntityEvent(this, EVT_JUMP);
        snd(SoundEvents.RAVAGER_ROAR, 1.6F, 0.6F);
    }

    private BlockState pickBlock() {
        BlockState s = level().getBlockState(blockPosition().below());
        if (s.isAir() || !s.isSolidRender(level(), blockPosition().below()) || s.is(Blocks.BEDROCK)) return Blocks.STONE.defaultBlockState();
        return s;
    }

    private void shootArrow(Vec3 from, Vec3 to, int mode, float speed) {
        BeastArrow a = BeastArrow.create(level(), this, mode, isCharged());
        a.setPos(from.x, from.y, from.z);
        Vec3 d = to.subtract(from);
        a.shoot(d.x, d.y, d.z, speed, 0.0F);
        a.setNoGravity(true);
        level().addFreshEntity(a);
        snd(SoundEvents.ARROW_SHOOT, 1.4F, 0.6F);
    }

    private void shootBlock(Vec3 from, LivingEntity t, float speed) {
        BeastBlockProjectile b = BeastBlockProjectile.create(level(), this, pickBlock(), isCharged());
        b.setPos(from.x, from.y, from.z);
        Vec3 to = t.position().add(0, t.getBbHeight() * 0.5, 0);
        Vec3 d = to.subtract(from);
        double h = Math.sqrt(d.x * d.x + d.z * d.z);
        double T = Math.max(1.0, h / speed);
        double aimY = d.y + 0.5 * 0.025 * T * (T + 1);
        b.shoot(d.x, aimY, d.z, speed, 0.4F);
        level().addFreshEntity(b);
        snd(SoundEvents.CROSSBOW_SHOOT, 1.6F, 0.5F);
    }

    private void shootMini(Vec3 from, LivingEntity t, float speed) {
        Vec3 to = t.position().add(0, t.getBbHeight() * 0.5, 0);
        shootArrow(from, to, BeastArrow.MINI, speed);
    }

    /** Phase 2: every free arm performs attack 5 (block) or 7 (mini creeper) from its own bow. */
    private void armVolley(int t, int t0, LivingEntity tg) {
        if (!isCharged()) return;
        int n = 0;
        for (int i = 0; i < 4; i++) {
            if (!armVisible(i) || armVictim[i] != null) continue;
            if (t == t0 + 3 * n + 2) {
                Vec3 from = handPos(i);
                if (random.nextBoolean()) shootBlock(from, tg, 1.6F); else shootMini(from, tg, 1.9F);
                level().broadcastEntityEvent(this, (byte) (EVT_ARMFIRE + i));
            }
            n++;
        }
    }

    // ===================================================== slam / fissures / waves ===================================
    private void slam(double radius, float dmg, int lines, double len, float expPower) {
        level().broadcastEntityEvent(this, EVT_SLAM);
        snd(SoundEvents.GENERIC_EXPLODE, 2.0F, 0.5F);
        snd(SoundEvents.ANVIL_LAND, 2.0F, 0.4F);
        BlockState bs = pickBlock();
        sl().sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, bs), getX(), getY() + 0.2, getZ(), 120, radius * 0.4, 0.2, radius * 0.4, 0.4);
        sl().sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.5, getZ(), 6, radius * 0.3, 0.2, radius * 0.3, 0.0);
        hurtArea(position(), radius, dmg, 1.4, 0.8);
        if (expPower > 0) explode(position().add(0, 0.3, 0), expPower);
        double off = random.nextDouble() * Math.PI * 2;
        for (int i = 0; i < lines; i++) {
            double a = off + i * Math.PI * 2 / lines;
            fissures.add(new Fissure(position(), new Vec3(Math.cos(a), 0, Math.sin(a)), len * (0.75 + random.nextDouble() * 0.4), 1.5));
        }
    }

    private void tickFissures() {
        if (fissures.isEmpty()) return;
        boolean griefOk = grief();
        Iterator<Fissure> it = fissures.iterator();
        while (it.hasNext()) {
            Fissure f = it.next();
            for (int s = 0; s < 2; s++) {
                f.dist += 1.0;
                if (f.dist > f.max) { it.remove(); break; }
                if (f.dist < f.delay) continue;
                Vec3 p = f.origin.add(f.dir.scale(f.dist));
                BlockPos bp = BlockPos.containing(p.x, f.origin.y, p.z);
                for (int dy = 2; dy >= -3; dy--) {
                    BlockPos q = bp.offset(0, dy, 0);
                    BlockState st = level().getBlockState(q);
                    if (!st.isAir() && st.getFluidState().isEmpty() && st.getDestroySpeed(level(), q) >= 0) {
                        BlockPos above = q.above();
                        if (!level().getBlockState(above).isAir() && dy > -3) continue;
                        sl().sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, st), p.x, q.getY() + 1.0, p.z, 10, 0.5, 0.3, 0.5, 0.1);
                        if (griefOk && st.getDestroySpeed(level(), q) < 30) {
                            level().destroyBlock(q, false);
                            if (random.nextInt(2) == 0) level().destroyBlock(q.below(), false);
                        }
                        break;
                    }
                }
                if (f.dist % 3 < 1) {
                    for (LivingEntity e : enemiesNear(new Vec3(p.x, f.origin.y + 0.5, p.z), 1.8)) {
                        e.hurt(damageSources().mobAttack(this), isCharged() ? 12 : 8);
                        e.setDeltaMovement(e.getDeltaMovement().add(0, 0.55, 0));
                        e.hurtMarked = true;
                    }
                    snd(SoundEvents.STONE_BREAK, 1.0F, 0.5F);
                }
            }
        }
    }

    private void tickWaves() {
        if (waves.isEmpty()) return;
        Iterator<Wave> it = waves.iterator();
        while (it.hasNext()) {
            Wave w = it.next();
            for (int s = 0; s < 2; s++) {
                w.travelled += 1.8;
                w.pos = w.pos.add(w.dir.scale(1.8));
                float pw = w.charged ? 2.6F : 1.8F;
                boolean last = w.travelled >= w.max;
                explode(w.pos, last ? pw + 2.0F : pw);
                sl().sendParticles(ParticleTypes.LARGE_SMOKE, w.pos.x, w.pos.y + 0.3, w.pos.z, 4, 0.5, 0.1, 0.5, 0.02);
                for (LivingEntity e : enemiesNear(w.pos, 2.4)) {
                    e.hurt(damageSources().mobAttack(this), w.charged ? 14 : 10);
                    e.setDeltaMovement(e.getDeltaMovement().add(0, 0.9, 0));
                    e.hurtMarked = true;
                }
                if (last) { it.remove(); break; }
            }
        }
    }

    // ===================================================== ender arm holding ========================================
    private Vec3 liftPoint(int i) {
        double s = i % 2 == 0 ? 1 : -1;
        return local(s * (2.8 + 0.8 * (i / 2)), 6.6, 1.4);
    }

    @Nullable
    private LivingEntity victimOf(int i) {
        if (armVictim[i] == null) return null;
        Entity e = sl().getEntity(armVictim[i]);
        return e instanceof LivingEntity l && l.isAlive() ? l : null;
    }

    private void releaseArm(int i, boolean cooldown) {
        LivingEntity v = victimOf(i);
        armVictim[i] = null;
        armHold[i] = 0;
        armAge[i] = 0;
        entityData.set(ARM_T[i], -1);
        if (cooldown) armCd[i] = 150 + i * 15;
        if (v != null) {
            boolean still = false;
            for (int j = 0; j < 4; j++) if (armVictim[j] != null && armVictim[j].equals(v.getUUID())) still = true;
            if (!still) { v.setDeltaMovement(0, -0.4, 0); v.hurtMarked = true; }
        }
    }

    private void releaseAllArms() {
        for (int i = 0; i < 4; i++) if (armVictim[i] != null) releaseArm(i, false);
    }

    private void tickArms() {
        for (int i = 0; i < 4; i++) {
            if (armCd[i] > 0) armCd[i]--;
            if (armVictim[i] == null) continue;
            LivingEntity v = victimOf(i);
            if (v == null || !armVisible(i) || v.distanceTo(this) > 40) { releaseArm(i, true); continue; }
            armAge[i]++;
            // primary holder (lowest index) decides where the victim hangs
            int primary = i;
            int holders = 0;
            for (int j = 0; j < 4; j++) {
                if (armVictim[j] != null && armVictim[j].equals(v.getUUID())) { holders++; if (j < primary) primary = j; }
            }
            if (primary == i) {
                Vec3 lift = liftPoint(i);
                double k = Math.min(1.0, armAge[i] / 8.0);
                Vec3 from = armStart[i] == null ? v.position() : armStart[i];
                pin(v, from.lerp(lift, k));
            }
            entityData.set(ARM_T[i], v.getId());
            if (armHold[i] % 10 == 0 && primary == i) {
                float dmg = (isCharged() ? 2.0F : 1.5F) * holders * (1 + holders * 0.25F);
                v.hurt(damageSources().mobAttack(this), dmg);
                sl().sendParticles(ParticleTypes.DRAGON_BREATH, v.getX(), v.getY() + 1, v.getZ(), 6, 0.3, 0.5, 0.3, 0.02);
            }
            if (--armHold[i] <= 0) releaseArm(i, true);
        }
    }

    private void detachArm() {
        int idx = -1;
        for (int i = 3; i >= 0; i--) if (!armDetached(i)) { idx = i; break; }
        if (idx < 0) return;
        for (int i = 0; i < 4; i++) if (armVictim[i] != null) releaseArm(i, false);
        Vec3 p = handPos(idx);
        EnderArmMinion m = ModEntities.ENDER_ARM.get().create(level());
        if (m != null) {
            m.moveTo(p.x, p.y, p.z, getYRot(), 0);
            m.setOwner(this);
            LivingEntity t = getTarget();
            if (t != null) m.setTarget(t);
            level().addFreshEntity(m);
        }
        entityData.set(DETACHED, entityData.get(DETACHED) | (1 << idx));
        tpFx(p);
        snd(SoundEvents.ENDERMAN_SCREAM, 2.0F, 0.6F);
    }

    // ===================================================== the attacks ==============================================
    private void tickAttack(int a) {
        int t = attackT;
        LivingEntity tg = target();
        switch (a) {
            case LEAP -> attackLeap(t, tg);
            case DEVOUR -> attackDevour(t, tg);
            case QUAKE -> attackQuake(t, tg);
            case ROAR -> attackRoar(t, tg);
            case BURST -> attackBurst(t, tg);
            case CLONES -> attackClones(t, tg);
            case MINI -> attackMini(t, tg);
            case BOMBARD -> attackBombard(t, tg);
            case GRAB -> attackGrab(t, tg);
            case MELEE -> attackMelee(t, tg);
            case TRANSFORM -> attackTransform(t);
            case REVIVE -> attackRevive(t);
            case DEATH -> attackDeath(t);
            default -> endAttack(0);
        }
    }

    /** 1: giant leap, four bomb arrows around the enemy, slam with fissures. */
    private void attackLeap(int t, @Nullable LivingEntity tg) {
        if (tg == null) { endAttack(20); return; }
        if (t < 12) { stopMove(); face(tg, 25); return; }
        if (t == 12) {
            Vec3 to = tg.position().subtract(position());
            double dist = Math.min(to.length() - 2.5, 20);
            Vec3 dir = to.normalize();
            leap(position().add(dir.x * dist, 0, dir.z * dist), 1.3);
            return;
        }
        face(tg, 14);
        if (aux[0] == 0 && !onGround()) aux[0] = 1;
        if (t >= 24 && t <= 33 && (t - 24) % 3 == 0 && aux[0] == 1) {
            int k = (t - 24) / 3;
            double ang = k * Math.PI / 2 + Math.PI / 4;
            Vec3 gp = tg.position().add(Math.cos(ang) * 2.8, 0, Math.sin(ang) * 2.8);
            shootArrow(bowPos(), gp, BeastArrow.BOMB, 2.1F);
            level().broadcastEntityEvent(this, EVT_FIRE);
        }
        if (aux[0] == 1 && onGround()) {
            aux[0] = 2; aux[1] = t;
            boolean c = isCharged();
            slam(c ? 11 : 8, c ? 34 : 26, c ? 16 : 8, c ? 20 : 13, c ? 3.5F : 2.6F);
        }
        if (aux[0] == 2 && t - aux[1] >= 22) endAttack(0);
        if (t > 110) endAttack(0);
    }

    /** 2: ender arms grab, drag into the rib-cage belly, blink the victim up and ahead, jump and hammer it down. */
    private void attackDevour(int t, @Nullable LivingEntity tg) {
        if (tg == null) { releaseDevour(); endAttack(20); return; }
        if (t < 52 || (t >= 52 && t < 54)) stopMove();
        Vec3 belly = local(0, 2.7, 1.7);
        if (t == 0) {
            List<LivingEntity> en = enemiesNear(position(), 18);
            en.sort(Comparator.comparingDouble(e -> e.distanceToSqr(this)));
            en.remove(tg);
            en.add(0, tg);
            int arms = 0;
            for (int i = 0; i < 4; i++) if (armVisible(i) && armVictim[i] == null) arms++;
            for (int k = 0; k < Math.min(arms, en.size()); k++) victims.add(en.get(k));
            int k = 0;
            for (int i = 0; i < 4; i++) {
                if (!armVisible(i) || armVictim[i] != null) continue;
                entityData.set(ARM_T[i], victims.get(k % victims.size()).getId());
                k++;
            }
            snd(SoundEvents.ENDERMAN_STARE, 2.0F, 0.5F);
        }
        if (t < 14) { face(tg, 30); return; }
        if (t == 14) {
            victims.removeIf(v -> !v.isAlive() || v.distanceTo(this) > 26);
            if (victims.isEmpty()) { endAttack(30); return; }
            for (LivingEntity v : victims) { victimStart.add(v.position()); v.hurt(damageSources().mobAttack(this), 6); }
            level().broadcastEntityEvent(this, EVT_GRAB);
            snd(SoundEvents.ENDERMAN_SCREAM, 2.0F, 0.7F);
        }
        if (t < 28) {
            double k = (t - 14) / 14.0;
            for (int i = 0; i < victims.size(); i++) pin(victims.get(i), victimStart.get(i).lerp(belly, k * k * (3 - 2 * k)));
        } else if (t < 52) {
            if (t == 28) { level().broadcastEntityEvent(this, EVT_EAT); snd(SoundEvents.GENERIC_EAT, 2.0F, 0.4F); }
            for (LivingEntity v : victims) {
                pin(v, belly);
                if (t % 8 == 0) {
                    v.hurt(damageSources().mobAttack(this), isCharged() ? 5 : 3.5F);
                    sl().sendParticles(ParticleTypes.SOUL, v.getX(), v.getY() + 1, v.getZ(), 4, 0.3, 0.5, 0.3, 0.02);
                    sl().sendParticles(ParticleTypes.DRAGON_BREATH, belly.x, belly.y, belly.z, 6, 0.4, 0.4, 0.4, 0.02);
                }
            }
        } else if (t == 52) {
            for (int i = 0; i < 4; i++) if (armVictim[i] == null) entityData.set(ARM_T[i], -1);
            for (int i = 0; i < victims.size(); i++) {
                Vec3 up = local((i - (victims.size() - 1) / 2.0) * 2.2, 9.5, 7.5);
                tpFx(victims.get(i).position());
                pin(victims.get(i), up);
                tpFx(up);
                victimStart.set(i, up);
            }
        } else if (t < 74) {
            for (int i = 0; i < victims.size(); i++) pin(victims.get(i), victimStart.get(i));
            if (t == 54) {
                Vec3 mid = victimStart.get(0);
                leap(new Vec3(mid.x, getY(), mid.z).add(0, 0, 0), 1.45);
            }
            if (t > 54 && t < 74) face(tg, 20);
        }
        if (t == 74) {
            level().broadcastEntityEvent(this, EVT_SMASH);
            snd(SoundEvents.ANVIL_LAND, 2.0F, 0.3F);
            for (LivingEntity v : victims) {
                v.hurt(damageSources().mobAttack(this), isCharged() ? 30 : 22);
                v.setDeltaMovement(0, -3.0, 0);
                v.hurtMarked = true;
            }
            setDeltaMovement(getDeltaMovement().add(0, -1.2, 0));
        }
        if (t > 74) {
            if (aux[0] == 0 && !onGround()) aux[0] = 1;
            if (aux[0] == 1 && onGround()) {
                aux[0] = 2; aux[1] = t;
                slam(isCharged() ? 10 : 7, isCharged() ? 24 : 16, isCharged() ? 12 : 7, 10, 2.4F);
            }
            if (aux[0] == 2 && t - aux[1] >= 18) { releaseDevour(); endAttack(0); }
            if (t > 150) { releaseDevour(); endAttack(0); }
        }
    }

    private void releaseDevour() { victims.clear(); victimStart.clear(); }

    /** 3: punch the ground, an exploding tremor races toward the enemy. */
    private void attackQuake(int t, @Nullable LivingEntity tg) {
        if (tg == null) { endAttack(20); return; }
        stopMove();
        if (t < 16) face(tg, 30);
        if (t == 16) {
            Vec3 d = tg.position().subtract(position()).multiply(1, 0, 1);
            double len = d.length();
            d = d.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : d.normalize();
            level().broadcastEntityEvent(this, EVT_PUNCH);
            snd(SoundEvents.GENERIC_EXPLODE, 2.0F, 0.4F);
            double max = Math.min(len + 5, 30);
            Vec3 start = local(0, 0.1, 3.2);
            waves.add(new Wave(start, d, max, isCharged()));
            if (isCharged()) {
                Vec3 l = new Vec3(-d.z, 0, d.x).scale(0.35), r = l.scale(-1);
                waves.add(new Wave(start, d.add(l).normalize(), max, true));
                waves.add(new Wave(start, d.add(r).normalize(), max, true));
            }
        }
        if (t >= 34) endAttack(0);
    }

    /** 4: glare, knock everyone back and summon five Creeper Ender Zombies. */
    private void attackRoar(int t, @Nullable LivingEntity tg) {
        stopMove();
        if (tg != null) face(tg, 30);
        if (t == 6) snd(SoundEvents.ENDERMAN_STARE, 2.5F, 0.4F);
        if (t == 20) {
            level().broadcastEntityEvent(this, EVT_ROAR);
            snd(SoundEvents.ENDER_DRAGON_GROWL, 3.0F, 0.6F);
            for (int i = 0; i < 3; i++) sl().sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY() + 1.5 + i, getZ(), 1, 0, 0, 0, 0);
            for (LivingEntity e : enemiesNear(position(), 22)) {
                e.hurt(damageSources().mobAttack(this), 6);
                knock(e, position(), 4.0, 1.0);
            }
            if (aliveMinions() < 10) {
                for (int i = 0; i < 5; i++) {
                    double ang = i * Math.PI * 2 / 5 + random.nextDouble() * 0.5, r = 4.5 + random.nextDouble() * 1.5;
                    Vec3 p = position().add(Math.cos(ang) * r, 0, Math.sin(ang) * r);
                    CreeperEnderZombie z = ModEntities.CREEPER_ENDER_ZOMBIE.get().create(level());
                    if (z == null) continue;
                    z.moveTo(p.x, p.y, p.z, random.nextFloat() * 360F, 0);
                    z.finalizeSpawn(sl(), level().getCurrentDifficultyAt(blockPosition()), MobSpawnType.MOB_SUMMONED, null, null);
                    z.setCharged(isCharged());
                    if (tg != null) z.setTarget(tg);
                    level().addFreshEntity(z);
                    tpFx(p);
                }
            }
        }
        if (t >= 44) endAttack(0);
    }

    /** 5: two-shot burst of explosive blocks from the giant bow. */
    private void attackBurst(int t, @Nullable LivingEntity tg) {
        if (tg == null) { endAttack(20); return; }
        stopMove();
        face(tg, 30);
        if (t <= 14) entityData.set(DRAW, t * 100 / 14);
        else if (t < 20) entityData.set(DRAW, (t - 14) * 100 / 6);
        if (t == 14 || t == 20) {
            shootBlock(bowPos(), tg, 1.9F);
            level().broadcastEntityEvent(this, EVT_FIRE);
            entityData.set(DRAW, 0);
        }
        armVolley(t, 14, tg);
        if (t >= 38) endAttack(0);
    }

    /** 6: eleven clone arrows: slow / poison / weakness blink in first, the other eight ring the enemy and fire clockwise. */
    private void attackClones(int t, @Nullable LivingEntity tg) {
        if (tg == null) { endAttack(20); return; }
        stopMove();
        face(tg, 12);
        if (t <= 12) entityData.set(DRAW, t * 70 / 12);
        if (t == 12) {
            snd(SoundEvents.ENDERMAN_TELEPORT, 2.0F, 0.4F);
            int[] special = {BeastArrow.SLOW, BeastArrow.POISON, BeastArrow.WEAKNESS};
            float base = (float) Math.atan2(position().z - tg.getZ(), position().x - tg.getX());
            for (int k = 0; k < 11; k++) {
                int mode = k < 3 ? special[k] : BeastArrow.RING;
                BeastArrow ar = BeastArrow.create(level(), this, mode, isCharged());
                double a = -1.35 + k * 0.27;
                Vec3 p = local(Math.sin(a) * 3.6, 6.3 + Math.cos(a) * 1.5, 0.6);
                ar.setPos(p.x, p.y, p.z);
                if (k < 3) {
                    int tp = 10 + k * 18;
                    ar.script(tg, tp, 0, 0, tp + 12);
                } else {
                    int j = k - 3;
                    float ang = base - j * (float) (Math.PI / 4);
                    ar.script(tg, 70, 1, ang, 84 + 4 * j);
                }
                level().addFreshEntity(ar);
            }
        }
        if (t >= 12 && t % 14 == 0) level().broadcastEntityEvent(this, EVT_FIRE);
        if (t >= 134) endAttack(0);
    }

    /** 7: bow with a mini creeper strapped on, exploding on impact. */
    private void attackMini(int t, @Nullable LivingEntity tg) {
        if (tg == null) { endAttack(20); return; }
        stopMove();
        face(tg, 30);
        if (t <= 16) entityData.set(DRAW, t * 100 / 16);
        if (t == 16) {
            shootMini(bowPos(), tg, 2.0F);
            level().broadcastEntityEvent(this, EVT_FIRE);
            entityData.set(DRAW, 0);
        }
        armVolley(t, 16, tg);
        if (t >= 34) endAttack(0);
    }

    /** 8 (phase 2): blink above the enemy, crash down in an explosion, repeat three times. */
    private void attackBombard(int t, @Nullable LivingEntity tg) {
        if (tg == null) { endAttack(20); return; }
        // aux[0]=cycle, aux[1]=state, aux[2]=state timer
        aux[2]++;
        switch (aux[1]) {
            case 0 -> {
                stopMove();
                if (aux[2] == 1) { tpFx(position()); snd(SoundEvents.ENDERMAN_TELEPORT, 2.0F, 0.5F); }
                if (aux[2] >= 8) {
                    Vec3 dst = null;
                    for (int h = 9; h >= 3 && dst == null; h--) {
                        Vec3 c = new Vec3(tg.getX(), tg.getY() + h, tg.getZ());
                        if (level().noCollision(this, getBoundingBox().move(c.x - getX(), c.y - getY(), c.z - getZ()))) dst = c;
                    }
                    if (dst != null) {
                        moveTo(dst.x, dst.y, dst.z, getYRot(), 0);
                        tpFx(dst);
                        setDeltaMovement(0, -1.0, 0);
                        fallDistance = 0;
                        aux[1] = 1; aux[2] = 0;
                        level().broadcastEntityEvent(this, EVT_JUMP);
                    } else { aux[0]++; aux[2] = 0; }
                }
            }
            case 1 -> {
                setDeltaMovement(getDeltaMovement().x * 0.5, Math.min(getDeltaMovement().y, -0.9) - 0.15, getDeltaMovement().z * 0.5);
                fallDistance = 0;
                if (onGround() || aux[2] > 40) {
                    slam(9, 20, 12, 10, 4.2F);
                    aux[1] = 2; aux[2] = 0;
                }
            }
            default -> {
                if (aux[2] >= 10) { aux[0]++; aux[1] = 0; aux[2] = 0; }
            }
        }
        if (aux[0] >= 3) endAttack(0);
        if (t > 220) endAttack(0);
    }

    /** 9 (phase 2): each free ender arm grabs its own enemy (distributed), holds and crushes it independently. */
    private void attackGrab(int t, @Nullable LivingEntity tg) {
        if (tg == null) { endAttack(20); return; }
        stopMove();
        face(tg, 30);
        if (t == 0) {
            List<LivingEntity> en = enemiesNear(position(), 20);
            en.sort(Comparator.comparingDouble(e -> e.distanceToSqr(this)));
            if (!en.contains(tg)) en.add(0, tg);
            int k = 0;
            for (int i = 0; i < 4; i++) {
                if (!armVisible(i) || armVictim[i] != null || armCd[i] > 0) continue;
                LivingEntity v = en.get(k % en.size());
                entityData.set(ARM_T[i], v.getId());
                victims.add(v);
                aux[i] = 1;
                k++;
            }
            snd(SoundEvents.ENDERMAN_STARE, 2.0F, 0.5F);
        }
        if (t == 12) {
            for (int i = 0; i < 4; i++) {
                if (aux[i] != 1) continue;
                Entity e = level().getEntity(entityData.get(ARM_T[i]));
                if (e instanceof LivingEntity v && v.isAlive() && v.distanceTo(this) < 26) {
                    armVictim[i] = v.getUUID();
                    armHold[i] = 90 + i * 22;
                    armAge[i] = 0;
                    armStart[i] = v.position();
                    v.hurt(damageSources().mobAttack(this), 4);
                    level().broadcastEntityEvent(this, EVT_GRAB);
                } else entityData.set(ARM_T[i], -1);
            }
            snd(SoundEvents.ENDERMAN_SCREAM, 2.0F, 0.6F);
        }
        if (t >= 18) { victims.clear(); endAttack(0); }
    }

    /** 10: heavy overhead smash for close range. */
    private void attackMelee(int t, @Nullable LivingEntity tg) {
        stopMove();
        if (tg != null && t < 12) face(tg, 30);
        if (t == 12) {
            level().broadcastEntityEvent(this, EVT_PUNCH);
            Vec3 c = local(0, 0, 3.4);
            sl().sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, pickBlock()), c.x, c.y + 0.2, c.z, 50, 1.2, 0.2, 1.2, 0.3);
            snd(SoundEvents.GENERIC_EXPLODE, 1.5F, 0.6F);
            hurtArea(c, 4.8, (float) getAttributeValue(Attributes.ATTACK_DAMAGE), 1.7, 0.7);
        }
        if (t >= 26) endAttack(0);
    }

    /** 11: lightning strikes, charged phase begins, two more ender arms burst out. */
    private void attackTransform(int t) {
        stopMove();
        invul = Math.max(invul, 5);
        if (t == 0) { snd(SoundEvents.ENDER_DRAGON_GROWL, 3.0F, 0.5F); }
        if (t == 20) {
            LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level());
            if (bolt != null) {
                bolt.moveTo(getX(), getY(), getZ());
                bolt.setVisualOnly(true);
                level().addFreshEntity(bolt);
            }
            entityData.set(CHARGED, true);
            applyCharged();
            if (getHealth() < getMaxHealth() * 0.5F) setHealth(getMaxHealth() * 0.5F);
            level().broadcastEntityEvent(this, EVT_BLAST);
            for (LivingEntity e : enemiesNear(position(), 18)) { e.hurt(damageSources().mobAttack(this), 10); knock(e, position(), 3.0, 0.9); }
            sl().sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 3, getZ(), 150, 2.0, 3.0, 2.0, 0.6);
        }
        if (t >= 74) endAttack(0);
    }

    /** 12: collapse, an ender arm tears loose as a minion, rise again with a quarter of the health. */
    private void attackRevive(int t) {
        stopMove();
        invul = Math.max(invul, 5);
        if (t == 0) {
            releaseAllArms();
            setHealth(getMaxHealth() * 0.25F);
            snd(SoundEvents.RAVAGER_DEATH, 3.0F, 0.4F);
        }
        if (t == 26) detachArm();
        if (t == 50) {
            snd(SoundEvents.ENDER_DRAGON_GROWL, 3.0F, 0.5F);
            sl().sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 3, getZ(), 120, 1.5, 3.0, 1.5, 0.3);
            sl().sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 3, getZ(), 80, 1.5, 3.0, 1.5, 0.5);
        }
        if (t >= 86) endAttack(0);
    }

    /** 13: last arm gone: the dying body pulls everything in and damages it, then blows up scattering bones. */
    private void attackDeath(int t) {
        stopMove();
        invul = 10000;
        if (t == 0) { releaseAllArms(); snd(SoundEvents.ENDER_DRAGON_GROWL, 3.0F, 0.3F); }
        Vec3 c = position().add(0, 3, 0);
        if (t < 80) {
            sl().sendParticles(ParticleTypes.REVERSE_PORTAL, c.x, c.y, c.z, 12, 3.0, 3.0, 3.0, 0.5);
            for (LivingEntity e : enemiesNear(c, 30)) {
                Vec3 d = c.subtract(e.position().add(0, e.getBbHeight() / 2, 0));
                double len = d.length();
                if (len > 2.5) {
                    e.setDeltaMovement(e.getDeltaMovement().scale(0.8).add(d.normalize().scale(0.14 + t * 0.003)));
                    e.hurtMarked = true;
                }
                if (t % 10 == 0 && len < 14) e.hurt(damageSources().mobAttack(this), 3.0F + t / 20.0F);
            }
            if (t % 8 == 0) snd(SoundEvents.ENDERMAN_STARE, 2.0F, 0.4F + t / 160F);
        }
        if (t == 78) level().broadcastEntityEvent(this, EVT_BLAST);
        if (t == 82) {
            explode(c, 8.0F);
            snd(SoundEvents.GENERIC_EXPLODE, 4.0F, 0.5F);
            sl().sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y, c.z, 6, 2, 2, 2, 0);
            for (LivingEntity e : enemiesNear(c, 12)) { e.hurt(damageSources().mobAttack(this), 40); knock(e, c, 2.0, 0.9); }
            for (int i = 0; i < 30; i++) {
                BoneShard b = BoneShard.create(level(), this);
                b.setPos(c.x, c.y, c.z);
                double ang = i * Math.PI * 2 / 30 + (random.nextDouble() - 0.5) * 0.35;
                double sp = 0.9 + random.nextDouble() * 0.5;
                b.setDeltaMovement(Math.cos(ang) * sp + (random.nextDouble() - 0.5) * 0.1, 0.55 + random.nextDouble() * 0.5, Math.sin(ang) * sp + (random.nextDouble() - 0.5) * 0.1);
                level().addFreshEntity(b);
            }
            invul = 0;
            forceKill = true;
            hurt(damageSources().genericKill(), 100000F);
        }
    }

    // ===================================================== loot / persistence =======================================
    @Override
    protected void dropCustomDeathLoot(DamageSource src, int looting, boolean recent) {
        super.dropCustomDeathLoot(src, looting, recent);
        spawnAtLocation(new ItemStack(Items.NETHER_STAR, 2));
        spawnAtLocation(new ItemStack(Items.ENDER_PEARL, 12 + random.nextInt(8)));
        spawnAtLocation(new ItemStack(Items.GUNPOWDER, 24 + random.nextInt(16)));
        spawnAtLocation(new ItemStack(Items.BONE, 24 + random.nextInt(16)));
        spawnAtLocation(new ItemStack(Items.ENCHANTED_GOLDEN_APPLE, 1));
        spawnAtLocation(new ItemStack(Items.CREEPER_HEAD, 1));
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Charged", isCharged());
        tag.putInt("Detached", entityData.get(DETACHED));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(CHARGED, tag.getBoolean("Charged"));
        entityData.set(DETACHED, tag.getInt("Detached"));
        if (isCharged()) applyCharged();
        if (hasCustomName()) bossBar.setName(getDisplayName());
    }

    @Override
    public void setCustomName(@Nullable Component name) {
        super.setCustomName(name);
        bossBar.setName(getDisplayName());
    }
}
