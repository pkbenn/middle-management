package com.middlemanagement.client;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.vehicle.SpeederEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Draws the carrier or the freighter: a box model turned to the vehicle's heading. */
public class VehicleRenderer<T extends SpeederEntity> extends EntityRenderer<T> {
    private final ResourceLocation texture;
    private final VehicleModels.Model model;
    private final float scale;

    public VehicleRenderer(EntityRendererProvider.Context context, ModelLayerLocation layer, String texture, float shadow) {
        this(context, layer, texture, shadow, 1.0F);
    }

    public VehicleRenderer(EntityRendererProvider.Context context, ModelLayerLocation layer, String texture, float shadow, float scale) {
        super(context);
        this.scale = scale;
        this.model = new VehicleModels.Model(context.bakeLayer(layer));
        this.texture = ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "textures/entity/" + texture + ".png");
        this.shadowRadius = shadow;
    }

    @Override
    public void render(T entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.translate(0.0, 1.5 * scale, 0.0);
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - Mth.rotLerp(partialTick, entity.yRotO, entity.getYRot())));
        pose.scale(-scale, -scale, scale);
        model.setupAnim(entity, 0, 0, entity.tickCount + partialTick, 0, 0);
        model.renderToBuffer(pose, buffers.getBuffer(model.renderType(texture)), light, OverlayTexture.NO_OVERLAY, -1);
        pose.popPose();
        super.render(entity, yaw, partialTick, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        return texture;
    }
}
