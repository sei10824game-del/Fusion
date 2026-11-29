package com.fusion;

import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public class FusionEvents {
    /** Fusion mobs are not hurt / knocked by their own side's explosions. */
    @SubscribeEvent
    public void onDetonate(ExplosionEvent.Detonate e) {
        if (FusionTeam.isTeam(e.getExplosion().getDirectSourceEntity())
                || FusionTeam.isTeam(e.getExplosion().getIndirectSourceEntity())) {
            e.getAffectedEntities().removeIf(FusionTeam::isTeam);
        }
    }

    @SubscribeEvent
    public void onAttack(LivingAttackEvent e) {
        if (FusionTeam.isTeam(e.getEntity()) && FusionTeam.ignoresDamage(e.getSource())) e.setCanceled(true);
    }
}
