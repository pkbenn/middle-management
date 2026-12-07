package com.middlemanagement.client;

import com.middlemanagement.ending.GoopCoreEntity;
import com.middlemanagement.registry.ModBlocks;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;

/** A goop core: an Enriched Goop Block, full bright, turning and bobbing over its pillar. */
public class GoopCoreRenderer extends EntityRenderer<GoopCoreEntity> {
    public GoopCoreRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.0F;
    }

    @Override
    public void render(GoopCoreEntity core, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        float t = core.tickCount + partialTick;
        pose.pushPose();
        pose.translate(0.0, 0.5 + Mth.sin(t * 0.08F) * 0.15, 0.0);
        pose.mulPose(Axis.YP.rotationDegrees(t * 3.0F));
        pose.mulPose(Axis.XP.rotationDegrees(35.0F));
        pose.mulPose(Axis.ZP.rotationDegrees(45.0F));
        float s = 0.55F + 0.25F * core.health() / Math.max(1.0F, core.maxHealth());
        pose.scale(s, s, s);
        pose.translate(-0.5, -0.5, -0.5);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(ModBlocks.ENRICHED_GOOP_BLOCK.get().defaultBlockState(), pose, buffers,
                LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        pose.popPose();
        super.render(core, yaw, partialTick, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(GoopCoreEntity core) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
