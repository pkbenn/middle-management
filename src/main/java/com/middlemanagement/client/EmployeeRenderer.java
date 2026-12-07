package com.middlemanagement.client;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.npc.EmployeeEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

/** Company employees: the player model in business casual, four looks. */
public class EmployeeRenderer extends HumanoidMobRenderer<EmployeeEntity, HumanoidModel<EmployeeEntity>> {
    private static final ResourceLocation[] TEXTURES = new ResourceLocation[EmployeeEntity.VARIANTS];

    static {
        for (int i = 0; i < TEXTURES.length; i++) {
            TEXTURES[i] = ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "textures/entity/employee_" + i + ".png");
        }
    }

    public EmployeeRenderer(EntityRendererProvider.Context context) {
        super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER)), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(EmployeeEntity entity) {
        return TEXTURES[entity.variant()];
    }
}
