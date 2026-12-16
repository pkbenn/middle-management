package com.middlemanagement.client;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.life.DuneStriderEntity;
import com.middlemanagement.life.GoopMothEntity;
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
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Round 25: the world's new creatures. */
public final class LifeModels {
    private LifeModels() {}

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, path);
    }

    public static final ModelLayerLocation DUNE_STRIDER = new ModelLayerLocation(id("dune_strider"), "main");
    public static final ModelLayerLocation GOOP_MOTH = new ModelLayerLocation(id("goop_moth"), "main");

    /** A fat little body and two broad wings that flap fast. */
    public static LayerDefinition goopMoth() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition p = mesh.getRoot();
        p.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-1, -1, -2, 2, 2, 4)
                .texOffs(12, 0).addBox(-1.5F, -2.5F, -3, 1, 2, 0).texOffs(12, 0).addBox(0.5F, -2.5F, -3, 1, 2, 0), PartPose.offset(0, 21, 0));
        p.addOrReplaceChild("right_wing", CubeListBuilder.create().texOffs(0, 8).addBox(-6, 0, -3, 6, 0, 6), PartPose.offset(-1, 20.5F, 0));
        p.addOrReplaceChild("left_wing", CubeListBuilder.create().texOffs(0, 14).addBox(0, 0, -3, 6, 0, 6), PartPose.offset(1, 20.5F, 0));
        return LayerDefinition.create(mesh, 32, 32);
    }

    public static class GoopMothModel extends EntityModel<GoopMothEntity> {
        private final ModelPart root;

        public GoopMothModel(ModelPart root) {
            this.root = root;
        }

        @Override
        public void setupAnim(GoopMothEntity e, float limbSwing, float amount, float age, float yaw, float pitch) {
            float flap = Mth.sin(age * 1.6F) * 0.9F;
            root.getChild("right_wing").zRot = flap;
            root.getChild("left_wing").zRot = -flap;
        }

        @Override
        public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, int color) {
            root.render(pose, buffer, light, overlay, color);
        }
    }

    public static class GoopMothRenderer extends MobRenderer<GoopMothEntity, GoopMothModel> {
        private static final ResourceLocation TEXTURE = id("textures/entity/goop_moth.png");

        public GoopMothRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new GoopMothModel(ctx.bakeLayer(GOOP_MOTH)), 0.1F);
        }

        /** They glow faintly: always drawn lit. */
        @Override
        protected int getBlockLightLevel(GoopMothEntity entity, net.minecraft.core.BlockPos pos) {
            return 12;
        }

        @Override
        public ResourceLocation getTextureLocation(GoopMothEntity entity) {
            return TEXTURE;
        }
    }

    /** A tall grazer: plated hump, long neck held forward, four long legs. Head toward -Z. */
    public static LayerDefinition duneStrider() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition p = mesh.getRoot();
        PartDefinition body = p.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-5, -8, -10, 10, 9, 20)
                .texOffs(32, 32).addBox(-3, -11, -6, 6, 3, 12), PartPose.offset(0, 6, 0));
        body.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(72, 32).addBox(-1, -1, 0, 2, 2, 6), PartPose.offsetAndRotation(0, -6, 10, -0.5F, 0, 0));
        PartDefinition neck = p.addOrReplaceChild("neck", CubeListBuilder.create().texOffs(80, 0).addBox(-2, -14, -2, 4, 14, 4),
                PartPose.offsetAndRotation(0, 2, -9, -0.35F, 0, 0));
        neck.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 32).addBox(-2.5F, -3, -7, 5, 5, 8), PartPose.offsetAndRotation(0, -13, 0, 0.35F, 0, 0));
        for (String side : new String[] {"right", "left"}) {
            float x = side.equals("right") ? -3.5F : 3.5F;
            p.addOrReplaceChild(side + "_front_leg", CubeListBuilder.create().texOffs(64, 0).addBox(-1.5F, 0, -1.5F, 3, 18, 3), PartPose.offset(x, 6, -7));
            p.addOrReplaceChild(side + "_hind_leg", CubeListBuilder.create().texOffs(64, 0).addBox(-1.5F, 0, -1.5F, 3, 18, 3), PartPose.offset(x, 6, 7));
        }
        return LayerDefinition.create(mesh, 128, 64);
    }

    public static class DuneStriderModel extends EntityModel<DuneStriderEntity> {
        private final ModelPart root;

        public DuneStriderModel(ModelPart root) {
            this.root = root;
        }

        @Override
        public void setupAnim(DuneStriderEntity e, float limbSwing, float amount, float age, float yaw, float pitch) {
            float swing = Mth.cos(limbSwing * 0.6662F) * 1.1F * amount;
            root.getChild("right_front_leg").xRot = swing;
            root.getChild("left_hind_leg").xRot = swing;
            root.getChild("left_front_leg").xRot = -swing;
            root.getChild("right_hind_leg").xRot = -swing;
            ModelPart neck = root.getChild("neck");
            neck.yRot = yaw * Mth.DEG_TO_RAD * 0.6F;
            neck.xRot = -0.35F + pitch * Mth.DEG_TO_RAD * 0.4F + Mth.sin(age * 0.08F) * 0.03F;
            root.getChild("body").getChild("tail").yRot = Mth.sin(age * 0.15F) * 0.25F;
        }

        @Override
        public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, int color) {
            root.render(pose, buffer, light, overlay, color);
        }
    }

    public static class DuneStriderRenderer extends MobRenderer<DuneStriderEntity, DuneStriderModel> {
        private static final ResourceLocation TEXTURE = id("textures/entity/dune_strider.png");

        public DuneStriderRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new DuneStriderModel(ctx.bakeLayer(DUNE_STRIDER)), 0.9F);
        }

        @Override
        protected void scale(DuneStriderEntity entity, PoseStack pose, float partialTick) {
            if (entity.isBaby()) pose.scale(0.5F, 0.5F, 0.5F);
        }

        @Override
        public ResourceLocation getTextureLocation(DuneStriderEntity entity) {
            return TEXTURE;
        }
    }
}
