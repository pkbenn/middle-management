package com.middlemanagement.client;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.npc.GuardEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

/** Draws guards with the player model and a company-suit skin. */
public class GuardRenderer extends HumanoidMobRenderer<GuardEntity, GuardModel> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "textures/entity/guard.png");
    /** Round 21: the village watch's own kit (helmet, mail and tabard are in the skin, so its armor isn't drawn). */
    private static final ResourceLocation WATCH =
            ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "textures/entity/village_guard.png");

    public GuardRenderer(EntityRendererProvider.Context context) {
        super(context, new GuardModel(context.bakeLayer(ModelLayers.PLAYER)), 0.5F);
        // Guards wear company armor as their branch rises.
        addLayer(new net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer<>(this,
                new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)),
                context.getModelManager()) {
            @Override
            public void render(com.mojang.blaze3d.vertex.PoseStack pose, net.minecraft.client.renderer.MultiBufferSource buffers, int light,
                               GuardEntity guard, float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks,
                               float netHeadYaw, float headPitch) {
                if (guard.isWatch()) return;
                super.render(pose, buffers, light, guard, limbSwing, limbSwingAmount, partialTick, ageInTicks, netHeadYaw, headPitch);
            }
        });
    }

    @Override
    public ResourceLocation getTextureLocation(GuardEntity entity) {
        return entity.isWatch() ? WATCH : TEXTURE;
    }
}
