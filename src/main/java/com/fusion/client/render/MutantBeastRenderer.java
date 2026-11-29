package com.fusion.client.render;

import com.fusion.FusionMod;
import com.fusion.client.model.MutantBeastModel;
import com.fusion.client.model.ModLayers;
import com.fusion.entity.MutantBeast;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EnergySwirlLayer;
import net.minecraft.resources.ResourceLocation;

public class MutantBeastRenderer extends MobRenderer<MutantBeast, MutantBeastModel> {
    private static final ResourceLocation TEX = new ResourceLocation(FusionMod.ID, "textures/entity/mutant_beast.png");
    private static final ResourceLocation GLOW = new ResourceLocation(FusionMod.ID, "textures/entity/mutant_beast_glow.png");
    private static final ResourceLocation POWER = new ResourceLocation("textures/entity/creeper/creeper_armor.png");

    public MutantBeastRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new MutantBeastModel(ctx.bakeLayer(ModLayers.MUTANT_BEAST)), 2.6F);
        addLayer(new GlowLayer<>(this, GLOW));
        EntityModelSet set = ctx.getModelSet();
        addLayer(new EnergySwirlLayer<>(this) {
            private final MutantBeastModel m = new MutantBeastModel(set.bakeLayer(ModLayers.MUTANT_BEAST));
            @Override protected float xOffset(float t) { return t * 0.01F; }
            @Override protected ResourceLocation getTextureLocation() { return POWER; }
            @Override protected net.minecraft.client.model.EntityModel<MutantBeast> model() { return m; }
            @Override
            public void render(PoseStack p, MultiBufferSource b, int l, MutantBeast e, float s, float a, float pt, float age, float y, float pi) {
                if (e.isCharged()) super.render(p, b, l, e, s, a, pt, age, y, pi);
            }
        });
    }

    @Override public ResourceLocation getTextureLocation(MutantBeast e) { return TEX; }

    @Override
    protected float getFlipDegrees(MutantBeast e) { return 0F; }
}
