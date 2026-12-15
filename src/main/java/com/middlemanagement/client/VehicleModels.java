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

/** Box models for the carrier (open six-seater) and the freighter (two-seat cab, cargo box behind), each with twin thruster pods. Front is -z. */
public final class VehicleModels {
    public static final ModelLayerLocation CARRIER =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "carrier"), "main");
    public static final ModelLayerLocation FREIGHTER =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "freighter"), "main");

    private VehicleModels() {}

    /** Round 22: twin thruster pods on the hull's flanks, each with a glowing nozzle and a tail fin. Same UVs in both atlases. */
    private static void thrusters(PartDefinition p, float y, float z) {
        for (int side = -1; side <= 1; side += 2) {
            String s = side < 0 ? "right" : "left";
            CubeListBuilder pod = CubeListBuilder.create().texOffs(186, 14);
            CubeListBuilder nozzle = CubeListBuilder.create().texOffs(186, 34);
            CubeListBuilder fin = CubeListBuilder.create().texOffs(224, 14);
            if (side < 0) { pod.mirror(); nozzle.mirror(); fin.mirror(); }
            p.addOrReplaceChild("pod_" + s, pod.addBox(-3, -3, 0, 6, 6, 12), PartPose.offset(side * 21, y, z));
            p.addOrReplaceChild("nozzle_" + s, nozzle.addBox(-2, -2, 0, 4, 4, 1), PartPose.offset(side * 21, y, z + 12));
            p.addOrReplaceChild("fin_" + s, fin.addBox(-0.5F, -7, 0, 1, 7, 8), PartPose.offset(side * 21, y - 3, z + 3));
        }
    }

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
        thrusters(p, 19, 12);
        return LayerDefinition.create(mesh, 256, 192);
    }

    public static final ModelLayerLocation ORNITHOPTER =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "ornithopter"), "main");

    /** Round 23: a cabin with a glass canopy, a tail boom and fin, landing skids, a nose gun and two pairs of flapping wings. */
    public static LayerDefinition ornithopter() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition p = mesh.getRoot();
        p.addOrReplaceChild("cabin", CubeListBuilder.create().texOffs(0, 0).addBox(-6, -10, -12, 12, 10, 20), PartPose.offset(0, 21, 0));
        p.addOrReplaceChild("canopy", CubeListBuilder.create().texOffs(0, 32).addBox(-5, -6, -12, 10, 6, 10), PartPose.offset(0, 11, 0));
        p.addOrReplaceChild("boom", CubeListBuilder.create().texOffs(64, 0).addBox(-2, -2, 0, 4, 4, 22), PartPose.offset(0, 15, 8));
        p.addOrReplaceChild("fin", CubeListBuilder.create().texOffs(64, 28).addBox(-0.5F, -7, 0, 1, 7, 5), PartPose.offset(0, 13, 25));
        p.addOrReplaceChild("gun", CubeListBuilder.create().texOffs(40, 32).addBox(-1, -1, -6, 2, 2, 6), PartPose.offset(0, 19, -12));
        for (int side = -1; side <= 1; side += 2) {
            String s = side < 0 ? "r" : "l";
            p.addOrReplaceChild("skid_" + s, CubeListBuilder.create().texOffs(76, 28).addBox(-0.5F, 0, -10, 1, 1, 20), PartPose.offset(side * 5, 23, 0));
            p.addOrReplaceChild("strut_" + s, CubeListBuilder.create().texOffs(40, 42).addBox(-0.5F, 0, -0.5F, 1, 2, 1), PartPose.offset(side * 5, 21, 0));
            for (int pair = 1; pair <= 2; pair++) {
                int len = pair == 1 ? 30 : 24;
                CubeListBuilder wing = CubeListBuilder.create().texOffs(0, 50);
                if (side < 0) wing.mirror().addBox(-len, -0.5F, -3, len, 1, 6);
                else wing.addBox(0, -0.5F, -3, len, 1, 6);
                p.addOrReplaceChild("wing_" + s + pair, wing, PartPose.offset(side * 6, 12, pair == 1 ? -4 : 5));
            }
        }
        return LayerDefinition.create(mesh, 128, 64);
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
        thrusters(p, 19, 14);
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
            if (root.hasChild("wing_l1")) {
                // Ornithopter wings: a fast beat, the rear pair half a beat behind, slower when parked.
                float speed = entity.isVehicle() || entity.getDeltaMovement().lengthSqr() > 0.001 ? 0.9F : 0.15F;
                for (int pair = 1; pair <= 2; pair++) {
                    float flap = (float) Math.sin(ageInTicks * speed + (pair == 2 ? Math.PI : 0)) * 0.45F;
                    root.getChild("wing_l" + pair).zRot = flap;
                    root.getChild("wing_r" + pair).zRot = -flap;
                }
            }
        }

        @Override
        public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, int color) {
            root.render(pose, buffer, light, overlay, color);
        }
    }
}
