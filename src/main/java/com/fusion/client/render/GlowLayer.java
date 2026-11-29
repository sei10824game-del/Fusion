package com.fusion.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

/** Fullbright emissive overlay (eyes, ender cracks). */
public class GlowLayer<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
    private final ResourceLocation tex;
    public GlowLayer(RenderLayerParent<T, M> parent, ResourceLocation tex) { super(parent); this.tex = tex; }

    @Override
    public void render(PoseStack pose, MultiBufferSource buf, int light, T e, float s, float a, float pt, float age, float yaw, float pitch) {
        if (e.isInvisible()) return;
        getParentModel().renderToBuffer(pose, buf.getBuffer(RenderType.eyes(tex)), 0xF000F0, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
    }
}
