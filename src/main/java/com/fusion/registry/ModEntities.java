package com.fusion.registry;

import com.fusion.FusionMod;
import com.fusion.entity.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, FusionMod.ID);

    public static final RegistryObject<EntityType<CreeperEnderZombie>> CREEPER_ENDER_ZOMBIE = ENTITIES.register(
            "creeper_ender_zombie", () -> EntityType.Builder.of(CreeperEnderZombie::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F).clientTrackingRange(8).build("creeper_ender_zombie"));

    public static final RegistryObject<EntityType<MutantBeast>> MUTANT_BEAST = ENTITIES.register(
            "mutant_beast", () -> EntityType.Builder.of(MutantBeast::new, MobCategory.MONSTER)
                    .sized(3.4F, 6.0F).fireImmune().clientTrackingRange(16).build("mutant_beast"));

    public static final RegistryObject<EntityType<BeastArrow>> BEAST_ARROW = ENTITIES.register(
            "beast_arrow", () -> EntityType.Builder.<BeastArrow>of(BeastArrow::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F).clientTrackingRange(8).updateInterval(1).build("beast_arrow"));

    public static final RegistryObject<EntityType<BeastBlockProjectile>> BEAST_BLOCK = ENTITIES.register(
            "beast_block", () -> EntityType.Builder.<BeastBlockProjectile>of(BeastBlockProjectile::new, MobCategory.MISC)
                    .sized(1.0F, 1.0F).clientTrackingRange(10).updateInterval(1).build("beast_block"));

    public static final RegistryObject<EntityType<BoneShard>> BONE_SHARD = ENTITIES.register(
            "bone_shard", () -> EntityType.Builder.<BoneShard>of(BoneShard::new, MobCategory.MISC)
                    .sized(0.4F, 0.4F).clientTrackingRange(10).updateInterval(1).build("bone_shard"));

    public static final RegistryObject<EntityType<EnderArmMinion>> ENDER_ARM = ENTITIES.register(
            "ender_arm", () -> EntityType.Builder.of(EnderArmMinion::new, MobCategory.MONSTER)
                    .sized(1.0F, 1.0F).fireImmune().clientTrackingRange(10).build("ender_arm"));

    public static void onAttributes(EntityAttributeCreationEvent e) {
        e.put(CREEPER_ENDER_ZOMBIE.get(), CreeperEnderZombie.createAttributes().build());
        e.put(MUTANT_BEAST.get(), MutantBeast.createAttributes().build());
        e.put(ENDER_ARM.get(), EnderArmMinion.createAttributes().build());
    }

    private ModEntities() {}
}
