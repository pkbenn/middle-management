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

/** Box models for the carrier (open six-seater) and the freighter (two-seat cab, cargo box behind). Front is -z. */
public final class VehicleModels {
    public static final ModelLayerLocation CARRIER =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "carrier"), "main");
    public static final ModelLayerLocation FREIGHTER =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "freighter"), "main");

    private VehicleModels() {}

    public static LayerDefinition carrier() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition p = mesh.getRoot();
        p.addOrReplaceChild("hull", CubeListBuilder.create().texOffs(0, 0).addBox(-18, -6, -26, 36, 6, 52), PartPose.offset(0, 22, 0));
        p.addOrReplaceChild("wall_left", CubeListBuilder.create().texOffs(0, 60).addBox(-1, -8, -26, 2, 8, 52), PartPose.offset(17, 16, 0));
        p.addOrReplaceChild("wall_right", CubeListBuilder.create().texOffs(0, 60).mirror().addBox(-1, -8, -26, 2, 8, 52), PartPose.offset(-17, 16, 0));
        for (int row = 0; row < 3; row++) {
            int z = -17 + row * 17;
            p.addOrReplaceChild("bench" + row, CubeListBuilder.create().texOffs(110, 60).addBox(-14, -3, -4, 28, 3, 8), PartPose.offset(0, 16, z));
            p.addOrReplaceChild("back" + row, CubeListBuilder.create().texOffs(110, 74).addBox(-14, -6, 0, 28, 6, 2), PartPose.offset(0, 13, z + 4));
        }
        p.addOrReplaceChild("windshield", CubeListBuilder.create().texOffs(110, 84).addBox(-16, -8, 0, 32, 8, 1), PartPose.offset(0, 16, -26));
        p.addOrReplaceChild("nose", CubeListBuilder.create().texOffs(180, 0).addBox(-16, -5, -6, 32, 5, 6), PartPose.offset(0, 22, -26));
        p.addOrReplaceChild("glow", CubeListBuilder.create().texOffs(0, 122).addBox(-15, 0, -23, 30, 1, 46), PartPose.offset(0, 22, 0));
        return LayerDefinition.create(mesh, 256, 192);
    }

    public static LayerDefinition freighter() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition p = mesh.getRoot();
        p.addOrReplaceChild("chassis", CubeListBuilder.create().texOffs(0, 0).addBox(-18, -6, -28, 36, 6, 56), PartPose.offset(0, 22, 0));
        p.addOrReplaceChild("container", CubeListBuilder.create().texOffs(0, 64).addBox(-17, -18, 0, 34, 18, 30), PartPose.offset(0, 16, -2));
        p.addOrReplaceChild("bench", CubeListBuilder.create().texOffs(130, 64).addBox(-14, -3, -4, 28, 3, 8), PartPose.offset(0, 16, -15));
        p.addOrReplaceChild("windshield", CubeListBuilder.create().texOffs(130, 78).addBox(-16, -8, 0, 32, 8, 1), PartPose.offset(0, 16, -28));
        p.addOrReplaceChild("nose", CubeListBuilder.create().texOffs(130, 90).addBox(-16, -5, -6, 32, 5, 6), PartPose.offset(0, 22, -28));
        p.addOrReplaceChild("glow", CubeListBuilder.create().texOffs(0, 114).addBox(-15, 0, -25, 30, 1, 50), PartPose.offset(0, 22, 0));
        return LayerDefinition.create(mesh, 256, 192);
    }

    /** Any of the box models above, bobbing gently like the speeder. */
    public static class Model extends EntityModel<SpeederEntity> {
        private final ModelPart root;

        public Model(ModelPart root) {
            this.root = root;
        }

        @Override
        public void setupAnim(SpeederEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
            root.y = (float) Math.sin(ageInTicks * 0.08F) * 0.4F;
        }

        @Override
        public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, int color) {
            root.render(pose, buffer, light, overlay, color);
        }
    }
}
