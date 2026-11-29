package com.fusion.client.model;

import com.fusion.entity.EnderArmMinion;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

public class EnderArmModel extends EntityModel<EnderArmMinion> {
    private final ModelPart arm, fore, hand;
    public EnderArmModel(ModelPart root) {
        arm = root.getChild("arm");
        fore = arm.getChild("fore");
        hand = fore.getChild("hand");
    }

    @Override
    public void setupAnim(EnderArmMinion e, float swing, float amt, float age, float yaw, float pitch) {
        arm.y = 12;
        arm.xRot = -Mth.HALF_PI + 0.25F * Mth.sin(age * 0.3F) + pitch * Mth.DEG_TO_RAD * 0.5F;
        arm.yRot = yaw * Mth.DEG_TO_RAD * 0.5F;
        arm.zRot = 0.15F * Mth.cos(age * 0.25F);
        fore.xRot = 0.35F + 0.3F * Mth.sin(age * 0.35F + 1F);
        hand.xRot = 0.3F * Mth.cos(age * 0.5F);
        float atk = e.attackAnim;
        if (atk > 0) { arm.xRot -= 0.8F * Mth.sin(atk * Mth.PI); hand.xRot += 0.9F * Mth.sin(atk * Mth.PI); }
    }

    @Override
    public void renderToBuffer(PoseStack p, VertexConsumer b, int l, int o, float r, float g, float bl, float a) {
        arm.render(p, b, l, o, r, g, bl, a);
    }
}
