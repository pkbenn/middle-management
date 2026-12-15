package com.middlemanagement.client;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.boss.EggSacEntity;
import com.middlemanagement.boss.NestQueenEntity;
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
import net.minecraft.world.entity.Mob;

/** Round 25: the Nest Queen and her egg sacs. */
public final class BossModels {
    private BossModels() {}

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, path);
    }

    public static final ModelLayerLocation NEST_QUEEN = new ModelLayerLocation(id("nest_queen"), "main");
    public static final ModelLayerLocation EGG_SAC = new ModelLayerLocation(id("egg_sac"), "main");

    /** A swollen abdomen behind a low thorax, a head with two hooked mandibles, six short stubby legs. Head toward -Z. */
    public static LayerDefinition nestQueen() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition p = mesh.getRoot();
        p.addOrReplaceChild("abdomen", CubeListBuilder.create().texOffs(0, 0).addBox(-9, -10, 0, 18, 14, 20)
                .texOffs(76, 0).addBox(-5, -13, 4, 10, 3, 12), PartPose.offset(0, 16, -2));
        p.addOrReplaceChild("thorax", CubeListBuilder.create().texOffs(0, 34).addBox(-6, -5, -8, 12, 9, 10), PartPose.offset(0, 16, -2));
        PartDefinition head = p.addOrReplaceChild("head", CubeListBuilder.create().texOffs(44, 34).addBox(-4.5F, -4, -7, 9, 8, 7), PartPose.offset(0, 15, -10));
        head.addOrReplaceChild("right_mandible", CubeListBuilder.create().texOffs(76, 16).addBox(-1, -1, -6, 2, 2, 6), PartPose.offsetAndRotation(-3, 2, -6, 0, 0.4F, 0));
        head.addOrReplaceChild("left_mandible", CubeListBuilder.create().texOffs(76, 16).addBox(-1, -1, -6, 2, 2, 6), PartPose.offsetAndRotation(3, 2, -6, 0, -0.4F, 0));
        for (int i = 0; i < 3; i++) {
            float z = -8 + i * 5;
            p.addOrReplaceChild("right_leg" + i, CubeListBuilder.create().texOffs(96, 16).addBox(-8, -1, -1, 8, 2, 2), PartPose.offsetAndRotation(-5, 19, z, 0, 0, -0.5F));
            p.addOrReplaceChild("left_leg" + i, CubeListBuilder.create().texOffs(96, 16).addBox(0, -1, -1, 8, 2, 2), PartPose.offsetAndRotation(5, 19, z, 0, 0, 0.5F));
        }
        return LayerDefinition.create(mesh, 128, 64);
    }

    public static LayerDefinition eggSac() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("sac", CubeListBuilder.create().texOffs(0, 0).addBox(-6, -11, -6, 12, 11, 12)
                .texOffs(0, 24).addBox(-4, -14, -4, 8, 3, 8), PartPose.offset(0, 24, 0));
        return LayerDefinition.create(mesh, 64, 64);
    }

    public static class QueenModel extends EntityModel<NestQueenEntity> {
        private final ModelPart root;

        public QueenModel(ModelPart root) {
            this.root = root;
        }

        @Override
        public void setupAnim(NestQueenEntity e, float limbSwing, float amount, float age, float yaw, float pitch) {
            float breathe = 1 + Mth.sin(age * 0.12F) * 0.04F;
            ModelPart abdomen = root.getChild("abdomen");
            abdomen.xScale = breathe;
            abdomen.yScale = breathe;
            ModelPart head = root.getChild("head");
            head.yRot = yaw * Mth.DEG_TO_RAD;
            head.xRot = pitch * Mth.DEG_TO_RAD;
            float snap = Mth.sin(age * 0.5F) * 0.15F;
            head.getChild("right_mandible").yRot = 0.4F + snap;
            head.getChild("left_mandible").yRot = -0.4F - snap;
            for (int i = 0; i < 3; i++) {
                float w = Mth.cos(limbSwing * 0.9F + i * 2.1F) * 0.5F * amount;
                root.getChild("right_leg" + i).yRot = w;
                root.getChild("left_leg" + i).yRot = -w;
            }
        }

        @Override
        public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, int color) {
            root.render(pose, buffer, light, overlay, color);
        }
    }

    public static class SacModel extends EntityModel<EggSacEntity> {
        private final ModelPart root;

        public SacModel(ModelPart root) {
            this.root = root;
        }

        @Override
        public void setupAnim(EggSacEntity e, float limbSwing, float amount, float age, float yaw, float pitch) {
            float q = 1 + Mth.sin(age * 0.6F) * 0.05F;
            ModelPart sac = root.getChild("sac");
            sac.xScale = q;
            sac.zScale = q;
            sac.yScale = 2 - q;
        }

        @Override
        public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, int color) {
            root.render(pose, buffer, light, overlay, color);
        }
    }

    /** One renderer for both: a model, a texture and a scale. */
    public static class Renderer<T extends Mob, M extends EntityModel<T>> extends MobRenderer<T, M> {
        private final ResourceLocation texture;
        private final float size;

        public Renderer(EntityRendererProvider.Context ctx, M model, String texture, float size, float shadow) {
            super(ctx, model, shadow);
            this.texture = id("textures/entity/" + texture + ".png");
            this.size = size;
        }

        @Override
        protected void scale(T entity, PoseStack pose, float partialTick) {
            pose.scale(size, size, size);
        }

        @Override
        public ResourceLocation getTextureLocation(T entity) {
            return texture;
        }
    }

    public static Renderer<NestQueenEntity, QueenModel> queen(EntityRendererProvider.Context ctx) {
        return new Renderer<>(ctx, new QueenModel(ctx.bakeLayer(NEST_QUEEN)), "nest_queen", 1.6F, 1.6F);
    }

    public static Renderer<EggSacEntity, SacModel> sac(EntityRendererProvider.Context ctx) {
        return new Renderer<>(ctx, new SacModel(ctx.bakeLayer(EGG_SAC)), "egg_sac", 1.0F, 0.5F);
    }
}
