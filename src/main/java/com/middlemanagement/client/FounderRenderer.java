package com.middlemanagement.client;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.ending.FounderEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;

/** The Founder, seen across a field at night: the player model, and eyes that glow white in the dark. */
public class FounderRenderer extends HumanoidMobRenderer<FounderEntity, HumanoidModel<FounderEntity>> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "textures/entity/founder.png");
    private static final RenderType EYES =
            RenderType.eyes(ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "textures/entity/founder_eyes.png"));

    public FounderRenderer(EntityRendererProvider.Context context) {
        super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER)), 0.0F);
        addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return EYES;
            }
        });
    }

    @Override
    public ResourceLocation getTextureLocation(FounderEntity entity) {
        return TEXTURE;
    }
}
