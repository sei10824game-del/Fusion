package com.fusion;

import com.fusion.client.model.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ModelBakeTest {
    static int quads;
    static final VertexConsumer SINK = new VertexConsumer() {
        public VertexConsumer vertex(double x, double y, double z) { quads++; return this; }
        public VertexConsumer color(int r, int g, int b, int a) { return this; }
        public VertexConsumer uv(float u, float v) { return this; }
        public VertexConsumer overlayCoords(int u, int v) { return this; }
        public VertexConsumer uv2(int u, int v) { return this; }
        public VertexConsumer normal(float x, float y, float z) { return this; }
        public void endVertex() {}
        public void defaultColor(int r, int g, int b, int a) {}
        public void unsetDefaultColor() {}
    };

    @Test
    void beastBakes() {
        var m = new MutantBeastModel(BeastLayers.beast().bakeRoot());
        m.renderToBuffer(new PoseStack(), SINK, 0, 0, 1, 1, 1, 1);
        assertTrue(quads > 500);
    }

    @Test
    void armBakes() {
        var m = new EnderArmModel(BeastLayers.enderArm().bakeRoot());
        m.renderToBuffer(new PoseStack(), SINK, 0, 0, 1, 1, 1, 1);
    }
}
