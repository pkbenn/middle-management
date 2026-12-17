package com.middlemanagement.places;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** A signed overtime slip: use it and you're working late, somewhere behind the office. */
public class OvertimeSlipItem extends Item {
    public OvertimeSlipItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer sp)) return InteractionResultHolder.success(stack);
        if (level.dimension() == Places.OVERTIME) {
            sp.displayClientMessage(Component.translatable("middlemanagement.overtime_slip.already").withStyle(ChatFormatting.GRAY), true);
            return InteractionResultHolder.fail(stack);
        }
        if (Travel.enter(sp, Places.OVERTIME)) {
            stack.consume(1, sp);
            sp.getCooldowns().addCooldown(this, 40);
        }
        return InteractionResultHolder.success(stack);
    }

}
