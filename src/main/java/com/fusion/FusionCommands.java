package com.fusion;

import com.fusion.entity.MutantBeast;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** /fusion attack <1-13>: makes the nearest Mutant Beast use that attack on the nearest enemy (test helper). */
public class FusionCommands {
    @SubscribeEvent
    public void register(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("fusion").requires(s -> s.hasPermission(2))
                .then(Commands.literal("attack").then(Commands.argument("id", IntegerArgumentType.integer(1, 13)).executes(c -> {
                    var src = c.getSource();
                    var pos = src.getPosition();
                    var box = new AABB(pos, pos).inflate(64);
                    MutantBeast b = src.getLevel().getEntitiesOfClass(MutantBeast.class, box).stream()
                            .min(java.util.Comparator.comparingDouble(x -> x.distanceToSqr(pos))).orElse(null);
                    if (b == null) { src.sendFailure(Component.literal("no beast nearby")); return 0; }
                    LivingEntity t = src.getLevel().getEntitiesOfClass(LivingEntity.class, box,
                            x -> !FusionTeam.isTeam(x) && x != b && x.isAlive()).stream()
                            .min(java.util.Comparator.comparingDouble(x -> x.distanceToSqr(b))).orElse(null);
                    if (t == null) { src.sendFailure(Component.literal("no target nearby")); return 0; }
                    b.setTarget(t);
                    b.forceAttack(IntegerArgumentType.getInteger(c, "id"));
                    return 1;
                }))));
    }
}
