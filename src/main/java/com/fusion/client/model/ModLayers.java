package com.fusion.client.model;

import com.fusion.FusionMod;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.resources.ResourceLocation;

public final class ModLayers {
    public static final ModelLayerLocation MUTANT_BEAST = new ModelLayerLocation(new ResourceLocation(FusionMod.ID, "mutant_beast"), "main");
    public static final ModelLayerLocation ENDER_ARM = new ModelLayerLocation(new ResourceLocation(FusionMod.ID, "ender_arm"), "main");
    private ModLayers() {}
}
