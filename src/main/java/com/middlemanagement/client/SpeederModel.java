package com.middlemanagement.client;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.vehicle.SpeederEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;

/** A blocky hover bike: long body, seat, nose and two side fins. */
public class SpeederModel extends EntityModel<SpeederEntity> {
    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "speeder"), "main");
    private final ModelPart root;

    public SpeederModel(ModelPart root) {
        this.root = root;
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition parts = mesh.getRoot();
        parts.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-6, -4, -12, 12, 4, 24), PartPose.offset(0, 20, 0));
        parts.addOrReplaceChild("seat", CubeListBuilder.create().texOffs(0, 28).addBox(-4, -3, -2, 8, 3, 8), PartPose.offset(0, 16, 0));
        parts.addOrReplaceChild("nose", CubeListBuilder.create().texOffs(32, 28).addBox(-4, -3, -6, 8, 3, 6), PartPose.offset(0, 19, -12));
        parts.addOrReplaceChild("fin_left", CubeListBuilder.create().texOffs(0, 40).addBox(0, -1, -6, 6, 2, 14), PartPose.offset(6, 19, 2));
        parts.addOrReplaceChild("fin_right", CubeListBuilder.create().texOffs(0, 40).mirror().addBox(-6, -1, -6, 6, 2, 14), PartPose.offset(-6, 19, 2));
        parts.addOrReplaceChild("glow", CubeListBuilder.create().texOffs(40, 40).addBox(-5, 0, -10, 10, 1, 20), PartPose.offset(0, 20, 0));
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(SpeederEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        root.y = (float) Math.sin(ageInTicks * 0.1F) * 0.5F;
    }

    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, int color) {
        root.render(pose, buffer, light, overlay, color);
    }
}
