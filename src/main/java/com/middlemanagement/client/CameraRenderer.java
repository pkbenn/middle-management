package com.middlemanagement.client;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.outreach.CameraBlockEntity;
import com.middlemanagement.outreach.CompanyCameraBlock;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Draws a Company Camera's head: turned the way its viewer looks, or slowly sweeping when nobody watches. */
public class CameraRenderer implements BlockEntityRenderer<CameraBlockEntity> {
    public static final ModelResourceLocation HEAD =
            ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "block/company_camera_head"));

    public CameraRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(CameraBlockEntity cam, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (cam.getLevel() == null) return;
        long time = cam.getLevel().getGameTime();
        float yaw = cam.watched(time) ? cam.yaw() : CameraBlockEntity.sweep(time + partialTick);
        float pitch = cam.watched(time) ? cam.pitch() : 0F;
        float facing = cam.getBlockState().getValue(CompanyCameraBlock.FACING).toYRot();
        pose.pushPose();
        pose.translate(0.5, 9.5 / 16.0, 0.5);
        // The head model faces north; turn it clockwise to the mounting direction plus the look, then tilt.
        pose.mulPose(Axis.YN.rotationDegrees(facing + yaw - 180F));
        pose.mulPose(Axis.XN.rotationDegrees(Mth.clamp(pitch, -40F, 70F) * 0.6F));
        pose.translate(-0.5, -9.5 / 16.0, -0.5);
        Minecraft.getInstance().getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(RenderType.cutout()), null,
                Minecraft.getInstance().getModelManager().getModel(HEAD), 1F, 1F, 1F, light, overlay);
        pose.popPose();
    }
}
