package com.middlemanagement.client;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.wildlife.GoopChickenEntity;
import com.middlemanagement.wildlife.GoopCowEntity;
import com.middlemanagement.wildlife.GoopDrifterEntity;
import com.middlemanagement.wildlife.GoopPigEntity;
import com.middlemanagement.wildlife.GoopSheepEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.ChickenModel;
import net.minecraft.client.model.CowModel;
import net.minecraft.client.model.PigModel;
import net.minecraft.client.model.SheepModel;
import net.minecraft.client.model.SlimeModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.SlimeOuterLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Round 18: renderers for the goop animals and the Goop Drifter. */
public final class GoopWildlifeRenderers {
    private GoopWildlifeRenderers() {}

    static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "textures/entity/" + name + ".png");
    }

    public static final class Cow extends MobRenderer<GoopCowEntity, CowModel<GoopCowEntity>> {
        private static final ResourceLocation TEXTURE = texture("goop_cow");

        public Cow(EntityRendererProvider.Context ctx) {
            super(ctx, new CowModel<>(ctx.bakeLayer(GoopWildlifeModels.COW)), 0.7F);
        }

        @Override
        public ResourceLocation getTextureLocation(GoopCowEntity entity) {
            return TEXTURE;
        }
    }

    public static final class Pig extends MobRenderer<GoopPigEntity, PigModel<GoopPigEntity>> {
        private static final ResourceLocation TEXTURE = texture("goop_pig");

        public Pig(EntityRendererProvider.Context ctx) {
            super(ctx, new PigModel<>(ctx.bakeLayer(GoopWildlifeModels.PIG)), 0.7F);
        }

        @Override
        public ResourceLocation getTextureLocation(GoopPigEntity entity) {
            return TEXTURE;
        }
    }

    public static final class Sheep extends MobRenderer<GoopSheepEntity, SheepModel<GoopSheepEntity>> {
        private static final ResourceLocation TEXTURE = texture("goop_sheep");

        public Sheep(EntityRendererProvider.Context ctx) {
            super(ctx, new SheepModel<>(ctx.bakeLayer(GoopWildlifeModels.SHEEP)), 0.7F);
        }

        @Override
        public ResourceLocation getTextureLocation(GoopSheepEntity entity) {
            return TEXTURE;
        }
    }

    public static final class Chicken extends MobRenderer<GoopChickenEntity, ChickenModel<GoopChickenEntity>> {
        private static final ResourceLocation TEXTURE = texture("goop_chicken");

        public Chicken(EntityRendererProvider.Context ctx) {
            super(ctx, new ChickenModel<>(ctx.bakeLayer(GoopWildlifeModels.CHICKEN)), 0.3F);
        }

        @Override
        public ResourceLocation getTextureLocation(GoopChickenEntity entity) {
            return TEXTURE;
        }

        /** Wing flapping, as for a chicken. */
        @Override
        protected float getBob(GoopChickenEntity c, float partialTick) {
            float flap = Mth.lerp(partialTick, c.oFlap, c.flap);
            float speed = Mth.lerp(partialTick, c.oFlapSpeed, c.flapSpeed);
            return (Mth.sin(flap) + 1.0F) * speed;
        }
    }

    /** A small goop jelly: the slime shape, gently pulsing, faintly lit from inside. */
    public static final class Drifter extends MobRenderer<GoopDrifterEntity, SlimeModel<GoopDrifterEntity>> {
        private static final ResourceLocation TEXTURE = texture("goop_drifter");

        public Drifter(EntityRendererProvider.Context ctx) {
            super(ctx, new SlimeModel<>(ctx.bakeLayer(ModelLayers.SLIME)), 0.2F);
            addLayer(new SlimeOuterLayer<>(this, ctx.getModelSet()));
        }

        @Override
        public ResourceLocation getTextureLocation(GoopDrifterEntity entity) {
            return TEXTURE;
        }

        @Override
        protected void scale(GoopDrifterEntity e, PoseStack pose, float partialTick) {
            float pulse = Mth.sin((e.tickCount + partialTick) * 0.15F + e.getId()) * 0.06F;
            pose.scale(0.6F + pulse, 0.6F - pulse, 0.6F + pulse);
        }

        @Override
        protected int getBlockLightLevel(GoopDrifterEntity entity, BlockPos pos) {
            return Math.max(9, super.getBlockLightLevel(entity, pos));
        }
    }
}
