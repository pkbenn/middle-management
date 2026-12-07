package com.middlemanagement.client;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.transit.CargoShipEntity;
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

/**
 * A blocky company freighter: a long hull, three cargo containers on the deck, a bridge at the back, a sloped nose,
 * two engine pods and a glowing strip underneath. Texture is 256 x 256 (textures/entity/cargo_ship.png).
 */
public class CargoShipModel extends EntityModel<CargoShipEntity> {
    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "cargo_ship"), "main");
    private final ModelPart root;

    public CargoShipModel(ModelPart root) {
        this.root = root;
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition parts = mesh.getRoot();
        // Model space: y grows downward, 24 is the ground; -z is the front.
        parts.addOrReplaceChild("hull", CubeListBuilder.create().texOffs(0, 0).addBox(-14, -8, -28, 28, 8, 56), PartPose.offset(0, 22, 0));
        for (int i = 0; i < 3; i++) {
            parts.addOrReplaceChild("container" + i, CubeListBuilder.create().texOffs(0, 64).addBox(-12, -8, -7, 24, 8, 14),
                    PartPose.offset(0, 14, -18 + i * 15));
        }
        parts.addOrReplaceChild("bridge", CubeListBuilder.create().texOffs(80, 64).addBox(-10, -10, -5, 20, 10, 10), PartPose.offset(0, 14, 22));
        parts.addOrReplaceChild("nose", CubeListBuilder.create().texOffs(160, 64).addBox(-10, -6, -8, 20, 6, 8), PartPose.offset(0, 21, -28));
        parts.addOrReplaceChild("engine_left", CubeListBuilder.create().texOffs(80, 90).addBox(-3, -3, -6, 6, 6, 12), PartPose.offset(17, 18, 18));
        parts.addOrReplaceChild("engine_right", CubeListBuilder.create().texOffs(80, 90).mirror().addBox(-3, -3, -6, 6, 6, 12), PartPose.offset(-17, 18, 18));
        parts.addOrReplaceChild("glow", CubeListBuilder.create().texOffs(0, 110).addBox(-12, 0, -25, 24, 1, 50), PartPose.offset(0, 22, 0));
        return LayerDefinition.create(mesh, 256, 256);
    }

    @Override
    public void setupAnim(CargoShipEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        root.y = (float) Math.sin(ageInTicks * 0.05F) * 0.6F;
    }

    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, int color) {
        root.render(pose, buffer, light, overlay, color);
    }
}
