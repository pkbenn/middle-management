package com.middlemanagement.client;

import com.middlemanagement.places.GrinnerEntity;
import com.middlemanagement.places.StrayEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.OcelotModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

/** Round 29's things from the Overtime's dark rooms. The Team Builder uses {@link SuitedBossRenderer}. */
public final class AfterHoursRenderers {
    private AfterHoursRenderers() {}

    /** Only the grin and the eyes, glowing: the skin under them is see-through, and it casts no shadow. */
    public static final class Grinner extends HumanoidMobRenderer<GrinnerEntity, HumanoidModel<GrinnerEntity>> {
        private static final ResourceLocation TEXTURE = GoopifiedRenderers.texture("grinner");

        public Grinner(EntityRendererProvider.Context ctx) {
            super(ctx, new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER)), 0.0F);
            addLayer(GoopifiedRenderers.eyes(this, "grinner_eyes"));
        }

        @Override
        public ResourceLocation getTextureLocation(GrinnerEntity entity) {
            return TEXTURE;
        }
    }

    /** Long and low on the ocelot's frame, drawn pale and hairless. */
    public static final class Stray extends MobRenderer<StrayEntity, OcelotModel<StrayEntity>> {
        private static final ResourceLocation TEXTURE = GoopifiedRenderers.texture("stray");

        public Stray(EntityRendererProvider.Context ctx) {
            super(ctx, new OcelotModel<>(ctx.bakeLayer(ModelLayers.OCELOT)), 0.5F);
        }

        @Override
        public ResourceLocation getTextureLocation(StrayEntity entity) {
            return TEXTURE;
        }
    }
}
