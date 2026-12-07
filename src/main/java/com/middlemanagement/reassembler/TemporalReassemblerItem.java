package com.middlemanagement.reassembler;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Personal Temporal Reassembler: catalogues every cell of the holder, then puts them back together somewhere else.
 * Right-click to open the saved-locations screen. Trips cost credits, more the farther you go.
 */
public class TemporalReassemblerItem extends Item {
    public TemporalReassemblerItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp) ReassemblerService.open(sp);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("middlemanagement.reassembler.tooltip1").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("middlemanagement.reassembler.tooltip2").withStyle(ChatFormatting.DARK_GRAY));
    }

    public static boolean isHolding(Player player) {
        return player.getMainHandItem().getItem() instanceof TemporalReassemblerItem
                || player.getOffhandItem().getItem() instanceof TemporalReassemblerItem;
    }
}
