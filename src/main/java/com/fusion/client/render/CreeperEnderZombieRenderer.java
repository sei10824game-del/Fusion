package com.fusion.client.render;

import com.fusion.FusionMod;
import com.fusion.entity.CreeperEnderZombie;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.ZombieModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.EnergySwirlLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class CreeperEnderZombieRenderer extends HumanoidMobRenderer<CreeperEnderZombie, ZombieModel<CreeperEnderZombie>> {
    private static final ResourceLocation TEX = new ResourceLocation(FusionMod.ID, "textures/entity/creeper_ender_zombie.png");
    private static final ResourceLocation GLOW = new ResourceLocation(FusionMod.ID, "textures/entity/creeper_ender_zombie_glow.png");
    private static final ResourceLocation POWER = new ResourceLocation("textures/entity/creeper/creeper_armor.png");

    public CreeperEnderZombieRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new ZombieModel<>(ctx.bakeLayer(ModelLayers.ZOMBIE)), 0.5F);
        addLayer(new GlowLayer<>(this, GLOW));
        var set = ctx.getModelSet();
        addLayer(new EnergySwirlLayer<>(this) {
            private final ZombieModel<CreeperEnderZombie> m = new ZombieModel<>(set.bakeLayer(ModelLayers.ZOMBIE));
            @Override protected float xOffset(float t) { return t * 0.01F; }
            @Override protected ResourceLocation getTextureLocation() { return POWER; }
            @Override protected net.minecraft.client.model.EntityModel<CreeperEnderZombie> model() { return m; }
            @Override
            public void render(PoseStack p, MultiBufferSource b, int l, CreeperEnderZombie e, float s, float a, float pt, float age, float y, float pi) {
                if (e.isCharged()) super.render(p, b, l, e, s, a, pt, age, y, pi);
            }
        });
    }

    private static float swell(CreeperEnderZombie e, float pt) {
        int f = e.getFuse();
        return f < 0 ? 0 : Mth.clamp((CreeperEnderZombie.FUSE_TIME - f + pt) / CreeperEnderZombie.FUSE_TIME, 0, 1);
    }

    @Override
    protected void scale(CreeperEnderZombie e, PoseStack p, float pt) {
        float s = swell(e, pt);
        float w = 1.0F + Mth.sin(s * 100.0F) * s * 0.01F;
        s = s * s * s * s;
        p.scale((1.0F + s * 0.4F) * w, (1.0F + s * 0.1F) / w, (1.0F + s * 0.4F) * w);
    }

    @Override
    protected float getWhiteOverlayProgress(CreeperEnderZombie e, float pt) {
        float s = swell(e, pt);
        return (int) (s * 10.0F) % 2 == 0 ? 0.0F : Mth.clamp(s, 0.5F, 1.0F);
    }

    @Override public ResourceLocation getTextureLocation(CreeperEnderZombie e) { return TEX; }
}
