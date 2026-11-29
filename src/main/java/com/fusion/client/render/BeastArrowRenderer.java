package com.fusion.client.render;

import com.fusion.FusionMod;
import com.fusion.entity.BeastArrow;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.CreeperModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ArrowRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

public class BeastArrowRenderer extends ArrowRenderer<BeastArrow> {
    private static final ResourceLocation[] TEX = new ResourceLocation[6];
    static {
        String[] n = {"bomb", "slow", "poison", "weakness", "ring", "mini"};
        for (int i = 0; i < 6; i++) TEX[i] = new ResourceLocation(FusionMod.ID, "textures/entity/arrow_" + n[i] + ".png");
    }
    private static final ResourceLocation CREEPER = new ResourceLocation("textures/entity/creeper/creeper.png");
    private final CreeperModel<BeastArrow> creeper;

    public BeastArrowRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        creeper = new CreeperModel<>(ctx.bakeLayer(ModelLayers.CREEPER));
    }

    @Override public ResourceLocation getTextureLocation(BeastArrow a) { return TEX[Math.min(5, a.getMode())]; }

    @Override
    public void render(BeastArrow a, float yaw, float pt, PoseStack p, MultiBufferSource b, int light) {
        super.render(a, yaw, pt, p, b, light);
        if (a.getMode() != BeastArrow.MINI) return;
        p.pushPose();
        p.mulPose(com.mojang.math.Axis.YP.rotationDegrees(net.minecraft.util.Mth.lerp(pt, a.yRotO, a.getYRot()) - 90.0F));
        p.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(net.minecraft.util.Mth.lerp(pt, a.xRotO, a.getXRot())));
        p.scale(-0.6F, -0.6F, 0.6F);
        p.translate(0.0, -1.0, 0.0);
        p.mulPose(com.mojang.math.Axis.XP.rotationDegrees(90.0F));
        creeper.renderToBuffer(p, b.getBuffer(RenderType.entityCutoutNoCull(CREEPER)), light, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
        p.popPose();
    }
}
