package com.middlemanagement.client;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.office.AuditorEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

/** The auditor: the player model in a charcoal suit, clipboard under one arm. */
public class AuditorRenderer extends HumanoidMobRenderer<AuditorEntity, HumanoidModel<AuditorEntity>> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "textures/entity/auditor.png");

    public AuditorRenderer(EntityRendererProvider.Context context) {
        super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER)), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(AuditorEntity entity) {
        return TEXTURE;
    }
}
