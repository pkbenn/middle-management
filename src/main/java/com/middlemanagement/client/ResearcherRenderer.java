package com.middlemanagement.client;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.research.ResearcherEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

/** Dr. Pike: the player model in a lab coat. */
public class ResearcherRenderer extends HumanoidMobRenderer<ResearcherEntity, HumanoidModel<ResearcherEntity>> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "textures/entity/researcher.png");

    public ResearcherRenderer(EntityRendererProvider.Context context) {
        super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER)), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(ResearcherEntity entity) {
        return TEXTURE;
    }
}
