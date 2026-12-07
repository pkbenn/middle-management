package com.middlemanagement.client;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.ending.BrianEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;

/**
 * Brian in person. He arrives in the Founder's suit, then looks like what he is: Herobrine, with his brother's face and
 * eyes that are all goop, and in the second phase the goop showing through. The eyes glow in every form.
 */
public class BrianRenderer extends HumanoidMobRenderer<BrianEntity, HumanoidModel<BrianEntity>> {
    private static final ResourceLocation SUIT =
            ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "textures/entity/founder.png");
    private static final ResourceLocation HEROBRINE =
            ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "textures/entity/herobrine.png");
    private static final ResourceLocation GOOP =
            ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "textures/entity/herobrine_goop.png");
    private static final RenderType EYES =
            RenderType.eyes(ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "textures/entity/founder_eyes.png"));

    public BrianRenderer(EntityRendererProvider.Context context) {
        super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER)), 0.5F);
        addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return EYES;
            }
        });
        // Round 16: while the goop shell is up, a slow white swirl over him, a size bigger (like a charged creeper).
        HumanoidModel<BrianEntity> shellModel = new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR));
        addLayer(new net.minecraft.client.renderer.entity.layers.EnergySwirlLayer<>(this) {
            @Override
            protected float xOffset(float tickCount) {
                return tickCount * 0.006F;
            }

            @Override
            protected ResourceLocation getTextureLocation() {
                return SHELL;
            }

            @Override
            protected net.minecraft.client.model.EntityModel<BrianEntity> model() {
                return shellModel;
            }
        });
    }

    private static final ResourceLocation SHELL =
            ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "textures/entity/goop_shell.png");

    @Override
    public ResourceLocation getTextureLocation(BrianEntity entity) {
        return switch (entity.form()) {
            case BrianEntity.HEROBRINE -> HEROBRINE;
            case BrianEntity.GOOP -> GOOP;
            default -> SUIT;
        };
    }
}
