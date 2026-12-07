package com.middlemanagement.outreach;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

/** Use it on a village bell to make the village a company partner community (see {@link VillageService}). */
public class PartnershipCharterItem extends Item {
    public PartnershipCharterItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!context.getLevel().getBlockState(context.getClickedPos()).is(Blocks.BELL)) return InteractionResult.PASS;
        if (context.getPlayer() instanceof ServerPlayer player) {
            VillageService.acquire(player, context.getClickedPos(), context.getItemInHand());
        }
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("middlemanagement.charter.tooltip1").withStyle(net.minecraft.ChatFormatting.GRAY));
        tooltip.add(Component.translatable("middlemanagement.charter.tooltip2", VillageService.CAMERAS_NEEDED).withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
    }
}
