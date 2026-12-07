package com.middlemanagement.union;

import com.middlemanagement.career.CareerData;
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

/** Union Card (round 15): Dr. Pike's membership card. Right-click to see where things stand. Kept on death. */
public class UnionCardItem extends Item {
    public UnionCardItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp) {
            CareerData data = CareerService.get(sp);
            int step = Union.step(data);
            if (step == Union.NONE) {
                sp.sendSystemMessage(Component.translatable("middlemanagement.union.card_not_yours").withStyle(ChatFormatting.GRAY));
            } else {
                sp.sendSystemMessage(Component.translatable("middlemanagement.union.card_header").withStyle(ChatFormatting.LIGHT_PURPLE));
                sp.sendSystemMessage(Component.translatable("middlemanagement.union.step." + Math.min(step, Union.DONE),
                        Union.cameras(data), Union.CAMERAS_NEEDED).withStyle(ChatFormatting.WHITE));
                if (Union.wanted(data, sp.server.overworld().getGameTime())) {
                    long left = Union.wantedUntil(data) - sp.server.overworld().getGameTime();
                    sp.sendSystemMessage(Component.translatable("middlemanagement.union.card_wanted", Math.max(1, left / 1200))
                            .withStyle(ChatFormatting.RED));
                }
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("middlemanagement.union_card.tooltip").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("middlemanagement.union_card.tooltip2").withStyle(ChatFormatting.DARK_GRAY));
    }
}
