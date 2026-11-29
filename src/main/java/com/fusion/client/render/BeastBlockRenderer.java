package com.fusion.client.render;

import com.fusion.entity.BeastBlockProjectile;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;

public class BeastBlockRenderer extends EntityRenderer<BeastBlockProjectile> {
    public BeastBlockRenderer(EntityRendererProvider.Context ctx) { super(ctx); shadowRadius = 0.5F; }

    @Override
    public void render(BeastBlockProjectile e, float yaw, float pt, PoseStack p, MultiBufferSource b, int light) {
        p.pushPose();
        float t = e.tickCount + pt;
        p.translate(0, 0.5, 0);
        p.mulPose(com.mojang.math.Axis.XP.rotationDegrees(t * 14));
        p.mulPose(com.mojang.math.Axis.YP.rotationDegrees(t * 9));
        p.scale(1.3F, 1.3F, 1.3F);
        p.translate(-0.5, -0.5, -0.5);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(e.getState(), p, b, 0xF000F0, OverlayTexture.NO_OVERLAY);
        p.popPose();
    }

    @Override public ResourceLocation getTextureLocation(BeastBlockProjectile e) { return TextureAtlas.LOCATION_BLOCKS; }
}
