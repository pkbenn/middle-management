package com.middlemanagement.company;

import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;

import java.util.List;

/** Use on a block to launch your Field Drone. One drone out at a time. */
public class DroneItem extends Item {
    public DroneItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getPlayer() instanceof ServerPlayer player) || !(context.getLevel() instanceof ServerLevel level)) {
            return InteractionResult.sidedSuccess(context.getLevel().isClientSide());
        }
        DroneEntity existing = DroneEntity.find(player);
        if (existing != null) {
            BlockPos p = existing.blockPosition();
            player.displayClientMessage(Component.translatable("middlemanagement.drone.already", p.getX(), p.getY(), p.getZ())
                    .withStyle(ChatFormatting.RED), true);
            return InteractionResult.SUCCESS;
        }
        DroneEntity drone = ModEntities.DRONE.get().create(level);
        if (drone == null) return InteractionResult.FAIL;
        BlockPos at = context.getClickedPos().relative(context.getClickedFace());
        drone.moveTo(at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, player.getYRot(), 0);
        drone.setOwner(player);
        drone.loadFromItem(context.getItemInHand());
        level.addFreshEntity(drone);
        CareerData data = CareerService.get(player);
        data.extras.putUUID("droneId", drone.getUUID());
        data.extras.putString("droneDim", level.dimension().location().toString());
        if (!player.isCreative()) context.getItemInHand().shrink(1);
        CareerService.sync(player);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("middlemanagement.drone.tooltip1").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("middlemanagement.drone.tooltip2").withStyle(ChatFormatting.DARK_GRAY));
    }
}
