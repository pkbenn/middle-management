package com.middlemanagement.client;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.transit.CargoShipEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class CargoShipRenderer extends EntityRenderer<CargoShipEntity> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "textures/entity/cargo_ship.png");
    private final CargoShipModel model;

    public CargoShipRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new CargoShipModel(context.bakeLayer(CargoShipModel.LAYER));
        this.shadowRadius = 2.0F;
    }

    @Override
    public void render(CargoShipEntity entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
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
    public ResourceLocation getTextureLocation(CargoShipEntity entity) {
        return TEXTURE;
    }
}
