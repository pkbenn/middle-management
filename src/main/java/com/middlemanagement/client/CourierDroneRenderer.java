package com.middlemanagement.client;

import com.middlemanagement.life.CourierDroneEntity;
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

/** The Field Drone's model, bigger, with a Company Parcel slung underneath. */
public class CourierDroneRenderer extends EntityRenderer<CourierDroneEntity> {
    private final ItemStack drone = new ItemStack(ModItems.FIELD_DRONE.get());
    private final ItemStack parcel = new ItemStack(ModItems.COMPANY_PARCEL.get());

    public CourierDroneRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.4F;
    }

    @Override
    public void render(CourierDroneEntity e, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.translate(0, 0.4 + Math.sin((e.tickCount + partialTick) / 8.0) * 0.05, 0);
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        pose.pushPose();
        pose.scale(2.0F, 2.0F, 2.0F);
        Minecraft.getInstance().getItemRenderer().renderStatic(drone, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers, e.level(), e.getId());
        pose.popPose();
        pose.translate(0, -0.45, 0);
        Minecraft.getInstance().getItemRenderer().renderStatic(parcel, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers, e.level(), e.getId());
        pose.popPose();
        super.render(e, yaw, partialTick, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(CourierDroneEntity e) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
