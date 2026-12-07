package com.middlemanagement.client;

import com.middlemanagement.company.DroneEntity;
import com.middlemanagement.registry.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Draws the Field Drone using its 3D item model, bobbing gently and turned the way it's flying. */
public class DroneRenderer extends EntityRenderer<DroneEntity> {
    private final ItemStack model = new ItemStack(ModItems.FIELD_DRONE.get());

    public DroneRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.3F;
    }

    @Override
    public void render(DroneEntity drone, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        float bob = (float) Math.sin((drone.tickCount + partialTick) / 8.0) * 0.04F;
        pose.translate(0, 0.2 + bob, 0);
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        pose.scale(1.4F, 1.4F, 1.4F);
        Minecraft.getInstance().getItemRenderer().renderStatic(model, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY,
                pose, buffers, drone.level(), drone.getId());
        pose.popPose();
        super.render(drone, yaw, partialTick, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(DroneEntity drone) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
