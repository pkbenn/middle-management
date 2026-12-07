package com.middlemanagement.client;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.vehicle.SpeederEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class SpeederRenderer extends EntityRenderer<SpeederEntity> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "textures/entity/speeder.png");
    private final SpeederModel model;

    public SpeederRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new SpeederModel(context.bakeLayer(SpeederModel.LAYER));
        this.shadowRadius = 0.8F;
    }

    @Override
    public void render(SpeederEntity entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.translate(0.0, 1.5, 0.0);
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - Mth.rotLerp(partialTick, entity.yRotO, entity.getYRot())));
        pose.scale(-1.0F, -1.0F, 1.0F);
        model.setupAnim(entity, 0, 0, entity.tickCount + partialTick, 0, 0);
        model.renderToBuffer(pose, buffers.getBuffer(model.renderType(TEXTURE)), light, OverlayTexture.NO_OVERLAY, -1);
        pose.popPose();
        super.render(entity, yaw, partialTick, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(SpeederEntity entity) {
        return TEXTURE;
    }
}
