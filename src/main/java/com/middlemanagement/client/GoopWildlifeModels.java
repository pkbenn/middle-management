package com.middlemanagement.client;

import com.middlemanagement.MiddleManagement;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;

/**
 * Round 18: the goop animals' shapes. They are the familiar farm animal shapes, but declared here (with 64 x 32 texture
 * sheets) so the goop coats drawn by tools/textures.py (goop_wildlife) line up with them exactly. Keep the boxes here and
 * in that script the same.
 */
public final class GoopWildlifeModels {
    private GoopWildlifeModels() {}

    public static final ModelLayerLocation COW = layer("goop_cow");
    public static final ModelLayerLocation PIG = layer("goop_pig");
    public static final ModelLayerLocation SHEEP = layer("goop_sheep");
    public static final ModelLayerLocation CHICKEN = layer("goop_chicken");

    private static ModelLayerLocation layer(String name) {
        return new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, name), "main");
    }

    private static final float QUARTER = (float) Math.PI / 2F;

    private static void legs(PartDefinition root, int height, float x, float y, float frontZ, float hindZ) {
        CubeListBuilder leg = CubeListBuilder.create().texOffs(0, 16).addBox(-2, 0, -2, 4, height, 4);
        root.addOrReplaceChild("right_hind_leg", leg, PartPose.offset(-x, y, hindZ));
        root.addOrReplaceChild("left_hind_leg", leg, PartPose.offset(x, y, hindZ));
        root.addOrReplaceChild("right_front_leg", leg, PartPose.offset(-x, y, frontZ));
        root.addOrReplaceChild("left_front_leg", leg, PartPose.offset(x, y, frontZ));
    }

    public static LayerDefinition cow() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4, -4, -6, 8, 8, 6)
                .texOffs(22, 0).addBox(-5, -5, -4, 1, 3, 1)
                .texOffs(22, 0).addBox(4, -5, -4, 1, 3, 1), PartPose.offset(0, 4, -8));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(18, 4).addBox(-6, -10, -7, 12, 18, 10)
                .texOffs(52, 0).addBox(-2, 2, -8, 4, 6, 1), PartPose.offsetAndRotation(0, 5, 2, QUARTER, 0, 0));
        legs(root, 12, 4, 12, -6, 7);
        return LayerDefinition.create(mesh, 64, 32);
    }

    public static LayerDefinition pig() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4, -4, -8, 8, 8, 8)
                .texOffs(16, 16).addBox(-2, 0, -9, 4, 3, 1), PartPose.offset(0, 12, -6));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(28, 8).addBox(-5, -10, -7, 10, 16, 8), PartPose.offsetAndRotation(0, 11, 2, QUARTER, 0, 0));
        legs(root, 6, 3, 18, -5, 7);
        return LayerDefinition.create(mesh, 64, 32);
    }

    public static LayerDefinition sheep() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-3, -4, -6, 6, 6, 8), PartPose.offset(0, 6, -8));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(28, 8).addBox(-4, -10, -7, 8, 16, 6), PartPose.offsetAndRotation(0, 5, 2, QUARTER, 0, 0));
        legs(root, 12, 3, 12, -5, 7);
        return LayerDefinition.create(mesh, 64, 32);
    }

    public static LayerDefinition chicken() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-2, -6, -2, 4, 6, 3), PartPose.offset(0, 15, -4));
        root.addOrReplaceChild("beak", CubeListBuilder.create().texOffs(14, 0).addBox(-2, -4, -4, 4, 2, 2), PartPose.offset(0, 15, -4));
        root.addOrReplaceChild("red_thing", CubeListBuilder.create().texOffs(14, 4).addBox(-1, -2, -3, 2, 2, 2), PartPose.offset(0, 15, -4));
        root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 9).addBox(-3, -4, -3, 6, 8, 6),
                PartPose.offsetAndRotation(0, 16, 0, QUARTER, 0, 0));
        CubeListBuilder leg = CubeListBuilder.create().texOffs(26, 0).addBox(-1, 0, -3, 3, 5, 3);
        root.addOrReplaceChild("right_leg", leg, PartPose.offset(-2, 19, 1));
        root.addOrReplaceChild("left_leg", leg, PartPose.offset(1, 19, 1));
        root.addOrReplaceChild("right_wing", CubeListBuilder.create().texOffs(24, 13).addBox(0, 0, -3, 1, 4, 6), PartPose.offset(-4, 13, 0));
        root.addOrReplaceChild("left_wing", CubeListBuilder.create().texOffs(24, 13).addBox(-1, 0, -3, 1, 4, 6), PartPose.offset(4, 13, 0));
        return LayerDefinition.create(mesh, 64, 32);
    }
}
