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
        thrusters(p, y, z, 186, 14);
    }

    /** Pod UVs at (u, v), nozzle at (u, v + 20), fin at (u + 38, v): tools/textures.py vehicle_thrusters() matches. */
    private static void thrusters(PartDefinition p, float y, float z, int u, int v) {
        for (int side = -1; side <= 1; side += 2) {
            String s = side < 0 ? "right" : "left";
            CubeListBuilder pod = CubeListBuilder.create().texOffs(u, v);
            CubeListBuilder nozzle = CubeListBuilder.create().texOffs(u, v + 20);
            CubeListBuilder fin = CubeListBuilder.create().texOffs(u + 38, v);
            if (side < 0) { pod.mirror(); nozzle.mirror(); fin.mirror(); }
            p.addOrReplaceChild("pod_" + s, pod.addBox(-3, -3, 0, 6, 6, 12), PartPose.offset(side * 21, y, z));
            p.addOrReplaceChild("nozzle_" + s, nozzle.addBox(-2, -2, 0, 4, 4, 1), PartPose.offset(side * 21, y, z + 12));
            p.addOrReplaceChild("fin_" + s, fin.addBox(-0.5F, -7, 0, 1, 7, 8), PartPose.offset(side * 21, y - 3, z + 3));
        }
    }

    /** Round 23b: half again as long, with a fourth bench row (eight seats). */
    public static LayerDefinition carrier() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition p = mesh.getRoot();
        p.addOrReplaceChild("hull", CubeListBuilder.create().texOffs(0, 0).addBox(-18, -6, -38, 36, 6, 76), PartPose.offset(0, 22, 0));
        p.addOrReplaceChild("wall_left", CubeListBuilder.create().texOffs(0, 84).addBox(-1, -8, -38, 2, 8, 76), PartPose.offset(17, 16, 0));
        p.addOrReplaceChild("wall_right", CubeListBuilder.create().texOffs(0, 84).mirror().addBox(-1, -8, -38, 2, 8, 76), PartPose.offset(-17, 16, 0));
        for (int row = 0; row < 4; row++) {
            int z = -27 + row * 18;
            p.addOrReplaceChild("bench" + row, CubeListBuilder.create().texOffs(160, 84).addBox(-14, -3, -4, 28, 3, 8), PartPose.offset(0, 16, z));
            p.addOrReplaceChild("back" + row, CubeListBuilder.create().texOffs(160, 96).addBox(-14, -6, 0, 28, 6, 2), PartPose.offset(0, 13, z + 4));
        }
        p.addOrReplaceChild("windshield", CubeListBuilder.create().texOffs(160, 106).addBox(-16, -8, 0, 32, 8, 1), PartPose.offset(0, 16, -38));
        p.addOrReplaceChild("nose", CubeListBuilder.create().texOffs(160, 116).addBox(-16, -5, -6, 32, 5, 6), PartPose.offset(0, 22, -38));
        p.addOrReplaceChild("glow", CubeListBuilder.create().texOffs(0, 170).addBox(-15, 0, -35, 30, 1, 70), PartPose.offset(0, 22, 0));
        thrusters(p, 19, 24, 200, 172);
        return LayerDefinition.create(mesh, 256, 256);
    }

    public static final ModelLayerLocation ORNITHOPTER =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "ornithopter"), "main");

    /**
     * Round 23b: a long, insect-like ornithopter in the carrier's white-and-blue livery, drawn at 1.5x (see
     * MiddleManagementClient). An enclosed cabin: a ribbed glass cockpit up front for pilot and co-pilot, a closed
     * crew compartment behind with a gun window each side, a wing spine on the roof carrying four long wings a side
     * (two pairs, beating out of step like a dragonfly), twin engines, a segmented tail and four landing legs.
     */
    public static LayerDefinition ornithopter() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition p = mesh.getRoot();
        p.addOrReplaceChild("hull", CubeListBuilder.create().texOffs(0, 0).addBox(-10, -8, -14, 20, 8, 30), PartPose.offset(0, 22, 0));
        p.addOrReplaceChild("cabin", CubeListBuilder.create().texOffs(100, 0).addBox(-10, -12, 0, 20, 12, 22), PartPose.offset(0, 14, -6));
        p.addOrReplaceChild("canopy", CubeListBuilder.create().texOffs(184, 0).addBox(-8, -12, -18, 16, 12, 18), PartPose.offset(0, 14, -6));
        p.addOrReplaceChild("chin", CubeListBuilder.create().texOffs(0, 40).addBox(-8, -8, -10, 16, 8, 10), PartPose.offset(0, 22, -14));
        p.addOrReplaceChild("nose", CubeListBuilder.create().texOffs(56, 40).addBox(-5, -6, -4, 10, 6, 4), PartPose.offset(0, 19, -24));
        p.addOrReplaceChild("tail1", CubeListBuilder.create().texOffs(88, 40).addBox(-4, -7, 0, 8, 7, 18), PartPose.offset(0, 20, 16));
        p.addOrReplaceChild("tail2", CubeListBuilder.create().texOffs(144, 40).addBox(-2.5F, -5, 0, 5, 5, 18), PartPose.offset(0, 19, 34));
        p.addOrReplaceChild("fin", CubeListBuilder.create().texOffs(192, 40).addBox(-0.5F, -8, 0, 1, 8, 6), PartPose.offset(0, 14, 46));
        p.addOrReplaceChild("spine", CubeListBuilder.create().texOffs(0, 60).addBox(-3, -4, 0, 6, 4, 22), PartPose.offset(0, 2, -4));
        for (int side = -1; side <= 1; side += 2) {
            String s = side < 0 ? "r" : "l";
            CubeListBuilder gun = CubeListBuilder.create().texOffs(60, 76);
            if (side < 0) gun.mirror().addBox(-8, -1, -1, 8, 2, 2); else gun.addBox(0, -1, -1, 8, 2, 2);
            p.addOrReplaceChild("gun_" + s, gun, PartPose.offset(side * 10, 9, 2));
            p.addOrReplaceChild("engine_" + s, CubeListBuilder.create().texOffs(60, 60).addBox(-2, -2, 0, 4, 4, 10),
                    PartPose.offset(side * 12, 14, 6));
            for (int z : new int[] {-10, 12}) {
                String k = s + (z < 0 ? "f" : "b");
                p.addOrReplaceChild("leg_" + k, CubeListBuilder.create().texOffs(84, 76).addBox(-0.5F, 0, -0.5F, 1, 3, 1), PartPose.offset(side * 8, 21, z));
                p.addOrReplaceChild("foot_" + k, CubeListBuilder.create().texOffs(90, 76).addBox(-1.5F, 0, -2.5F, 3, 1, 5), PartPose.offset(side * 8, 23, z));
            }
            for (int wing = 1; wing <= 4; wing++) {
                CubeListBuilder w = CubeListBuilder.create().texOffs(0, 90);
                if (side < 0) w.mirror().addBox(-44, -0.5F, -4, 44, 1, 8); else w.addBox(0, -0.5F, -4, 44, 1, 8);
                // 1-2: front pair (upper, lower); 3-4: rear pair.
                p.addOrReplaceChild("wing_" + s + wing, w, PartPose.offset(side * 3, wing % 2 == 1 ? -2.5F : -0.5F, wing <= 2 ? 1 : 15));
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
    public static class Model extends EntityModel<net.minecraft.world.entity.Entity> {
        private final ModelPart root;

        public Model(ModelPart root) {
            this.root = root;
        }

        @Override
        public void setupAnim(net.minecraft.world.entity.Entity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
            root.y = (float) Math.sin(ageInTicks * 0.08F) * 0.4F;
            if (root.hasChild("wing_l1")) {
                // Ornithopter wings: a fast beat, the rear pair half a beat behind the front, lower wings a touch late.
                float speed = entity.isVehicle() || entity instanceof com.middlemanagement.transit.CargoShipEntity || entity.getDeltaMovement().lengthSqr() > 0.001 ? 0.9F : 0.15F;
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
