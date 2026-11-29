package com.fusion.client.render;

import com.fusion.FusionMod;
import com.fusion.client.model.EnderArmModel;
import com.fusion.client.model.ModLayers;
import com.fusion.entity.EnderArmMinion;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public class EnderArmRenderer extends MobRenderer<EnderArmMinion, EnderArmModel> {
    private static final ResourceLocation TEX = new ResourceLocation(FusionMod.ID, "textures/entity/mutant_beast.png");
    private static final ResourceLocation GLOW = new ResourceLocation(FusionMod.ID, "textures/entity/mutant_beast_glow.png");

    public EnderArmRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new EnderArmModel(ctx.bakeLayer(ModLayers.ENDER_ARM)), 0.3F);
        addLayer(new GlowLayer<>(this, GLOW));
    }

    @Override public ResourceLocation getTextureLocation(EnderArmMinion e) { return TEX; }
    @Override protected float getFlipDegrees(EnderArmMinion e) { return 0F; }
}
