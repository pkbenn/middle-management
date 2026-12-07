package com.middlemanagement.keycard;

import com.middlemanagement.career.CareerService;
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
 * An employee keycard. Use it in the air to open your filing drawer remotely (clearance 3 and up).
 * Executive Override cards (creative only) set your career level to the card's level instead, for testing.
 */
public class KeycardItem extends Item {
    public KeycardItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        KeycardInfo info = KeycardService.info(stack);
        if (level.isClientSide() || !(player instanceof ServerPlayer sp) || info == null) {
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        }
        if (info.override()) {
            if (sp.isCreative() || sp.hasPermissions(2)) {
                CareerService.setLevel(sp, info.level());
                sp.sendSystemMessage(Component.translatable("middlemanagement.keycard.override_used", info.level()).withStyle(ChatFormatting.GOLD));
            } else {
                sp.displayClientMessage(Component.translatable("middlemanagement.keycard.override_denied").withStyle(ChatFormatting.RED), true);
            }
        } else if (!KeycardService.worksFor(sp, info)) {
            sp.displayClientMessage(Component.translatable("middlemanagement.keycard.void").withStyle(ChatFormatting.RED), true);
        } else if (info.level() >= KeycardService.WIRELESS_LEVEL) {
            KeycardService.openCabinet(sp);
        } else {
            sp.displayClientMessage(Component.translatable("middlemanagement.keycard.wireless_locked", KeycardService.WIRELESS_LEVEL)
                    .withStyle(ChatFormatting.GRAY), true);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public Component getName(ItemStack stack) {
        KeycardInfo info = KeycardService.info(stack);
        if (info != null && info.override()) {
            return Component.translatable("item.middlemanagement.keycard.override", info.level());
        }
        return super.getName(stack);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        KeycardInfo info = KeycardService.info(stack);
        return info != null && info.override();
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        KeycardInfo info = KeycardService.info(stack);
        if (info == null) {
            tooltip.add(Component.translatable("middlemanagement.keycard.blank").withStyle(ChatFormatting.DARK_GRAY));
            return;
        }
        if (info.override()) {
            tooltip.add(Component.translatable("middlemanagement.keycard.override_tip").withStyle(ChatFormatting.GOLD));
        } else {
            tooltip.add(Component.translatable("middlemanagement.keycard.holder", info.name()).withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(Component.translatable("middlemanagement.keycard.clearance", info.level()).withStyle(ChatFormatting.AQUA));
        if (!info.override() && info.level() >= KeycardService.WIRELESS_LEVEL) {
            tooltip.add(Component.translatable("middlemanagement.keycard.wireless").withStyle(ChatFormatting.DARK_AQUA));
        }
    }
}
