package com.middlemanagement.client;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.gear.LaserBolt;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/**
 * A laser: a short glowing white streak along its flight path, drawn as two crossed quads at full brightness (so it
 * shines at night and in caves) with a soft halo around a hot core.
 */
public class LaserRenderer extends EntityRenderer<LaserBolt> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "textures/entity/laser_bolt.png");
    private static final float HALF_LENGTH = 0.7F;

    public LaserRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(LaserBolt laser, float yaw, float partialTicks, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(Mth.lerp(partialTicks, laser.yRotO, laser.getYRot()) - 90.0F));
        pose.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(partialTicks, laser.xRotO, laser.getXRot())));
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(TEXTURE));
        Matrix4f m = pose.last().pose();
        PoseStack.Pose last = pose.last();
        for (float w : new float[] {0.09F, 0.035F}) {
            int alpha = w > 0.05F ? 110 : 255;
            // Horizontal and vertical quads, both along the laser's length (x).
            quad(vc, m, last, -HALF_LENGTH, HALF_LENGTH, 0, w, alpha, true);
            quad(vc, m, last, -HALF_LENGTH, HALF_LENGTH, 0, w, alpha, false);
        }
        pose.popPose();
        super.render(laser, yaw, partialTicks, pose, buffers, light);
    }

    private static void quad(VertexConsumer vc, Matrix4f m, PoseStack.Pose last, float x0, float x1, float c, float w,
                             int alpha, boolean flat) {
        float[][] corners = flat
                ? new float[][] {{x0, c, -w}, {x1, c, -w}, {x1, c, w}, {x0, c, w}}
                : new float[][] {{x0, -w, c}, {x1, -w, c}, {x1, w, c}, {x0, w, c}};
        float[][] uv = {{0, 0}, {1, 0}, {1, 1}, {0, 1}};
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < 4; i++) {
                int k = pass == 0 ? i : 3 - i;   // both sides
                vc.addVertex(m, corners[k][0], corners[k][1], corners[k][2])
                        .setColor(255, 255, 255, alpha)
                        .setUv(uv[k][0], uv[k][1])
                        .setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(0xF000F0)
                        .setNormal(last, 0.0F, 1.0F, 0.0F);
            }
        }
    }

    @Override
    public ResourceLocation getTextureLocation(LaserBolt laser) {
        return TEXTURE;
    }
}
