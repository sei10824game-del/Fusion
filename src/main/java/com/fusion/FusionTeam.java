package com.fusion;

import com.fusion.entity.*;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

public final class FusionTeam {
    private FusionTeam() {}

    public static boolean isTeam(@Nullable Entity e) {
        return e instanceof MutantBeast || e instanceof CreeperEnderZombie || e instanceof EnderArmMinion
                || e instanceof BeastArrow || e instanceof BeastBlockProjectile || e instanceof BoneShard;
    }

    public static boolean ignoresDamage(DamageSource s) {
        return (s.is(DamageTypeTags.IS_EXPLOSION) || s.is(DamageTypeTags.IS_PROJECTILE))
                && (isTeam(s.getDirectEntity()) || isTeam(s.getEntity()));
    }
}
