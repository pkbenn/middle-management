package com.middlemanagement.item;

import com.middlemanagement.career.CareerService;
import com.middlemanagement.network.Net;
import com.middlemanagement.network.OpenScreenPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * The Employee Handbook: an illustrated manual with chapters, pictures and recipes (GuideME, when installed), or a
 * plain book with one section per level when it isn't. Issued at hire; a book and one Goop make another.
 */
public class EmployeeHandbookItem extends Item {
    public EmployeeHandbookItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp) {
            if (!CareerService.get(sp).hired) {
                sp.displayClientMessage(Component.translatable("middlemanagement.handbook.not_employee").withStyle(ChatFormatting.GRAY), true);
            } else {
                CareerService.sync(sp);
                // The illustrated manual (GuideME, as in the pack's other guidebooks); a plain book without it.
                if (!com.middlemanagement.compat.GuideMeCompat.openHandbook(sp)) {
                    Net.send(sp, new OpenScreenPayload(OpenScreenPayload.HANDBOOK, BlockPos.ZERO));
                }
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }
}
