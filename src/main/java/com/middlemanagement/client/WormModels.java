package com.middlemanagement.client;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.desert.ElderWormEntity;
import com.middlemanagement.desert.SandbiterEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Round 24: the Sandbiter and the Elder Worm. */
public final class WormModels {
    private WormModels() {}

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, path);
    }

    public static final ModelLayerLocation SANDBITER = new ModelLayerLocation(id("sandbiter"), "main");
    public static final ModelLayerLocation WORM_HEAD = new ModelLayerLocation(id("elder_worm_head"), "main");
    public static final ModelLayerLocation WORM_SEGMENT = new ModelLayerLocation(id("elder_worm_segment"), "main");

    // ---------------------------------------------------------------- sandbiter

    /** Four ringed segments tapering back from a head with a round, toothed mouth (head toward -Z, like vanilla mobs). */
    public static LayerDefinition sandbiter() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition p = mesh.getRoot();
        p.addOrReplaceChild("seg0", CubeListBuilder.create().texOffs(0, 0).addBox(-3, -3, -5, 6, 6, 5), PartPose.offset(0, 20, -3));
        p.addOrReplaceChild("seg1", CubeListBuilder.create().texOffs(24, 0).addBox(-2.5F, -2.5F, 0, 5, 5, 5), PartPose.offset(0, 20.5F, -3));
        p.addOrReplaceChild("seg2", CubeListBuilder.create().texOffs(0, 12).addBox(-2, -2, 0, 4, 4, 5), PartPose.offset(0, 21, 2));
        p.addOrReplaceChild("seg3", CubeListBuilder.create().texOffs(20, 12).addBox(-1.5F, -1.5F, 0, 3, 3, 4), PartPose.offset(0, 21.5F, 7));
        return LayerDefinition.create(mesh, 64, 32);
    }

    public static class SandbiterModel extends EntityModel<SandbiterEntity> {
        private final ModelPart root;

        public SandbiterModel(ModelPart root) {
            this.root = root;
        }

        @Override
        public void setupAnim(SandbiterEntity e, float limbSwing, float limbSwingAmount, float age, float yaw, float pitch) {
            // A wriggle that runs down the body, faster when it moves.
            float speed = 0.3F + limbSwingAmount * 0.8F;
            for (int i = 0; i < 4; i++) {
                ModelPart seg = root.getChild("seg" + i);
                seg.x = Mth.sin(age * speed - i * 1.1F) * (0.4F + i * 0.35F);
                seg.yRot = Mth.cos(age * speed - i * 1.1F) * 0.15F;
            }
            root.getChild("seg0").xRot = -pitch * Mth.DEG_TO_RAD * 0.5F;
        }

        @Override
        public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, int color) {
            root.render(pose, buffer, light, overlay, color);
        }
    }

    public static class SandbiterRenderer extends MobRenderer<SandbiterEntity, SandbiterModel> {
        private final ResourceLocation texture;
        private final float size, length;

        public SandbiterRenderer(EntityRendererProvider.Context ctx) {
            this(ctx, id("textures/entity/sandbiter.png"), 1.0F, 1.0F);
        }

        private SandbiterRenderer(EntityRendererProvider.Context ctx, ResourceLocation texture, float size, float length) {
            super(ctx, new SandbiterModel(ctx.bakeLayer(SANDBITER)), 0.4F * size);
            this.texture = texture;
            this.size = size;
            this.length = length;
        }

        /** The Veinworm: the same worm at twice the size, in its own veined hide. */
        public static SandbiterRenderer veinworm(EntityRendererProvider.Context ctx) {
            return new SandbiterRenderer(ctx, id("textures/entity/veinworm.png"), 2.6F, 3.6F);   // thick and long: about 4 blocks nose to tail
        }

        @Override
        protected void scale(SandbiterEntity entity, PoseStack pose, float partialTick) {
            pose.scale(size, size, length);
        }

        @Override
        public ResourceLocation getTextureLocation(SandbiterEntity entity) {
            return texture;
        }
    }

    // ---------------------------------------------------------------- the Elder Worm

    /**
     * The head, mouth toward +Z, 16 units across (drawn at 8x, so 8 blocks): a ringed neck, a dark throat, and four
     * toothed jaw petals hinged round the rim that fold shut underground and peel open when it strikes.
     */
    public static LayerDefinition wormHead() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition p = mesh.getRoot();
        p.addOrReplaceChild("neck", CubeListBuilder.create().texOffs(0, 0).addBox(-8, -8, -6, 16, 16, 12)
                .texOffs(56, 28).addBox(-9, -9, -5, 18, 18, 2), PartPose.ZERO);   // collar ring behind the mouth
        p.addOrReplaceChild("throat", CubeListBuilder.create().texOffs(56, 12).addBox(-7, -7, 0, 14, 14, 1), PartPose.offset(0, 0, 5.2F));
        for (int k = 0; k < 4; k++) {
            PartDefinition rim = p.addOrReplaceChild("rim" + k, CubeListBuilder.create(), PartPose.rotation(0, 0, k * Mth.HALF_PI));
            CubeListBuilder jaw = CubeListBuilder.create().texOffs(56, 0).addBox(-8, -1, 0, 16, 2, 8)
                    .texOffs(56, 0).addBox(-5, -1, 8, 10, 2, 3);   // narrower tip, so the petal tapers
            for (int t = 0; t < 5; t++) jaw.texOffs(104, 0).addBox(-6 + t * 3, 1, 1.5F, 1, 3, 1);       // outer row of teeth, pointing in
            for (int t = 0; t < 4; t++) jaw.texOffs(104, 0).addBox(-4.5F + t * 3, 1, 5.5F, 1, 3, 1);    // inner row
            rim.addOrReplaceChild("jaw", jaw, PartPose.offset(0, -7, 6));
        }
        return LayerDefinition.create(mesh, 128, 64);
    }

    /** A body segment, 14 units across (7 blocks at 8x) and 12 long. */
    public static LayerDefinition wormSegment() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 28).addBox(-7, -7, -6, 14, 14, 12)
                .texOffs(56, 28).addBox(-8, -8, -1, 16, 16, 2), PartPose.ZERO);   // raised ring: the body reads as segments
        return LayerDefinition.create(mesh, 128, 64);
    }

    public static class ElderWormRenderer extends EntityRenderer<ElderWormEntity> {
        private static final ResourceLocation TEXTURE = id("textures/entity/elder_worm.png");
        private static final float SCALE = 8.0F;
        private final ModelPart head;
        private final ModelPart segment;

        public ElderWormRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
            this.head = ctx.bakeLayer(WORM_HEAD);
            this.segment = ctx.bakeLayer(WORM_SEGMENT);
            this.shadowRadius = 0;
        }

        @Override
        public boolean shouldRender(ElderWormEntity worm, Frustum frustum, double x, double y, double z) {
            return worm.distanceToSqr(x, y, z) < 256 * 256;
        }

        @Override
        public void render(ElderWormEntity worm, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
            VertexConsumer buf = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
            Vec3 headPos = worm.getPosition(partialTick);
            float open = worm.jawsOpen() ? 0.9F : -0.35F;
            float bite = worm.jawsOpen() ? Mth.sin((worm.tickCount + partialTick) * 0.25F) * 0.12F : 0;
            for (int k = 0; k < 4; k++) head.getChild("rim" + k).getChild("jaw").xRot = open + bite;   // positive flares the petal outward
            // The body, tail first so the head draws over it.
            for (int i = ElderWormEntity.SEGMENTS - 1; i >= 0; i--) {
                Vec3 at = worm.segment(i);
                Vec3 ahead = i == 0 ? worm.position() : worm.segment(i - 1);
                float s = SCALE * ElderWormEntity.segmentSize(i) / 7.0F;
                draw(segment, pose, buf, worm, headPos, at, ahead.subtract(at), s);
            }
            draw(head, pose, buf, worm, headPos, worm.position(), worm.position().subtract(worm.segment(0)), SCALE);
            super.render(worm, yaw, partialTick, pose, buffers, light);
        }

        /** Draws {@code part} centred over {@code bottom}, its +Z pointing along {@code dir}. */
        private void draw(ModelPart part, PoseStack pose, VertexConsumer buf, ElderWormEntity worm, Vec3 origin, Vec3 bottom, Vec3 dir, float scale) {
            Vec3 centre = bottom.add(0, ElderWormEntity.HEAD_SIZE / 2, 0);
            int light = LevelRenderer.getLightColor(worm.level(), BlockPos.containing(centre));
            double len = dir.length();
            Vec3 d = len > 1e-4 ? dir.scale(1 / len) : new Vec3(0, 1, 0);
            float yRot = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
            float xRot = (float) Math.toDegrees(-Math.asin(Mth.clamp(d.y, -1, 1)));
            pose.pushPose();
            pose.translate(centre.x - origin.x, centre.y - origin.y, centre.z - origin.z);
            pose.mulPose(Axis.YP.rotationDegrees(-yRot));
            pose.mulPose(Axis.XP.rotationDegrees(xRot));
            pose.scale(-scale, -scale, scale);
            part.render(pose, buf, light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }

        @Override
        public ResourceLocation getTextureLocation(ElderWormEntity entity) {
            return TEXTURE;
        }
    }
}
