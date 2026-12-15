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
        p.addOrReplaceChild("wall_left", CubeListBuilder.create().texOffs(0, 62).addBox(-1, -8, -26, 2, 8, 52), PartPose.offset(17, 16, 0));
        p.addOrReplaceChild("wall_right", CubeListBuilder.create().texOffs(0, 62).mirror().addBox(-1, -8, -26, 2, 8, 52), PartPose.offset(-17, 16, 0));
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

    /**
     * Round 23b: a long, insect-like black ornithopter. A framed glass bubble up front for pilot and co-pilot side by
     * side, open gunner doors with swivel guns on both flanks, a wing spine on a pylon carrying four long veined wings a
     * side (two pairs, beating out of step like a dragonfly), twin rear engines, a segmented tail and four landing legs.
     */
    public static LayerDefinition ornithopter() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition p = mesh.getRoot();
        p.addOrReplaceChild("hull", CubeListBuilder.create().texOffs(0, 0).addBox(-7, -6, -13, 14, 6, 26), PartPose.offset(0, 22, 0));
        p.addOrReplaceChild("canopy", CubeListBuilder.create().texOffs(80, 0).addBox(-7, -17, -16, 14, 17, 16), PartPose.offset(0, 16, -8));
        p.addOrReplaceChild("nose", CubeListBuilder.create().texOffs(140, 0).addBox(-5, -6, -3, 10, 6, 3), PartPose.offset(0, 21, -24));
        p.addOrReplaceChild("tail1", CubeListBuilder.create().texOffs(0, 34).addBox(-3, -6, 0, 6, 6, 16), PartPose.offset(0, 20, 13));
        p.addOrReplaceChild("tail2", CubeListBuilder.create().texOffs(44, 34).addBox(-2, -4, 0, 4, 4, 16), PartPose.offset(0, 19, 29));
        p.addOrReplaceChild("fin", CubeListBuilder.create().texOffs(84, 34).addBox(-0.5F, -6, 0, 1, 6, 5), PartPose.offset(0, 15, 39));
        p.addOrReplaceChild("spine", CubeListBuilder.create().texOffs(96, 34).addBox(-3, -4, -10, 6, 4, 20), PartPose.offset(0, -2, 3));
        p.addOrReplaceChild("pylon", CubeListBuilder.create().texOffs(148, 34).addBox(-1, 0, -1, 2, 18, 2), PartPose.offset(0, -2, 10));
        for (int side = -1; side <= 1; side += 2) {
            String s = side < 0 ? "r" : "l";
            CubeListBuilder gun = CubeListBuilder.create().texOffs(156, 34);
            if (side < 0) gun.mirror().addBox(-8, -1, -1, 8, 2, 2); else gun.addBox(0, -1, -1, 8, 2, 2);
            p.addOrReplaceChild("gun_" + s, gun, PartPose.offset(side * 7, 15, -5));
            p.addOrReplaceChild("engine_" + s, CubeListBuilder.create().texOffs(166, 0).addBox(-1.5F, -1.5F, 0, 3, 3, 8),
                    PartPose.offset(side * 8.5F, 15, 8));
            for (int z : new int[] {-9, 9}) {
                p.addOrReplaceChild("leg_" + s + (z < 0 ? "f" : "b"), CubeListBuilder.create().texOffs(188, 0).addBox(-0.5F, 0, -0.5F, 1, 3, 1),
                        PartPose.offset(side * 6, 21, z));
                p.addOrReplaceChild("foot_" + s + (z < 0 ? "f" : "b"), CubeListBuilder.create().texOffs(196, 0).addBox(-1, 0, -2, 2, 1, 4),
                        PartPose.offset(side * 6, 23, z));
            }
            for (int wing = 1; wing <= 4; wing++) {
                CubeListBuilder w = CubeListBuilder.create().texOffs(0, 62);
                if (side < 0) w.mirror().addBox(-40, -0.5F, -3.5F, 40, 1, 7); else w.addBox(0, -0.5F, -3.5F, 40, 1, 7);
                // 1-2: front pair (upper, lower); 3-4: rear pair.
                p.addOrReplaceChild("wing_" + s + wing, w, PartPose.offset(side * 3, wing % 2 == 1 ? -5 : -3, wing <= 2 ? -4 : 9));
            }
        }
        return LayerDefinition.create(mesh, 256, 128);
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
                // Ornithopter wings: a fast beat, the rear pair half a beat behind the front, lower wings a touch late.
                float speed = entity.isVehicle() || entity.getDeltaMovement().lengthSqr() > 0.001 ? 0.9F : 0.15F;
                for (int wing = 1; wing <= 4; wing++) {
                    double phase = (wing > 2 ? Math.PI : 0) + (wing % 2 == 0 ? 0.5 : 0);
                    float flap = (float) Math.sin(ageInTicks * speed + phase) * 0.4F + (wing % 2 == 0 ? -0.12F : 0.08F);
                    root.getChild("wing_l" + wing).zRot = flap;
                    root.getChild("wing_r" + wing).zRot = -flap;
                }
            }
        }

        @Override
        public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, int color) {
            root.render(pose, buffer, light, overlay, color);
        }
    }
}
