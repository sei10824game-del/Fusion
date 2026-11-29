package com.fusion.client;

import com.fusion.FusionMod;
import com.fusion.client.model.BeastLayers;
import com.fusion.client.model.ModLayers;
import com.fusion.client.render.*;
import com.fusion.registry.ModEntities;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = FusionMod.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {}

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions e) {
        e.registerLayerDefinition(ModLayers.MUTANT_BEAST, BeastLayers::beast);
        e.registerLayerDefinition(ModLayers.ENDER_ARM, BeastLayers::enderArm);
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(ModEntities.MUTANT_BEAST.get(), MutantBeastRenderer::new);
        e.registerEntityRenderer(ModEntities.CREEPER_ENDER_ZOMBIE.get(), CreeperEnderZombieRenderer::new);
        e.registerEntityRenderer(ModEntities.ENDER_ARM.get(), EnderArmRenderer::new);
        e.registerEntityRenderer(ModEntities.BEAST_ARROW.get(), BeastArrowRenderer::new);
        e.registerEntityRenderer(ModEntities.BEAST_BLOCK.get(), BeastBlockRenderer::new);
        e.registerEntityRenderer(ModEntities.BONE_SHARD.get(), ctx -> new ThrownItemRenderer<>(ctx, 1.4F, true));
    }
}
