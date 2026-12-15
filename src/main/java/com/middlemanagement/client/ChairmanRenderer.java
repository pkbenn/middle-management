package com.middlemanagement.client;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.boss.ChairmanEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

/** The Chairman: the player model in a navy pinstripe suit with a gold tie. */
public class ChairmanRenderer extends HumanoidMobRenderer<ChairmanEntity, HumanoidModel<ChairmanEntity>> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "textures/entity/chairman.png");

    public ChairmanRenderer(EntityRendererProvider.Context context) {
        super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER)), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(ChairmanEntity entity) {
        return TEXTURE;
    }
}
