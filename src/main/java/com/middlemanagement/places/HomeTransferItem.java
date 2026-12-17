package com.middlemanagement.places;

import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerService;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * A Home Office Transfer Request. Use it (Level 9 and up) to be transferred to Home; use it again there to come back to
 * where you left. Each trip there or back uses one of its stamps.
 */
public class HomeTransferItem extends Item {
    public static final int USES = 16, LEVEL = 9, COOLDOWN = 200;

    public HomeTransferItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer sp)) return InteractionResultHolder.success(stack);
        CareerData data = CareerService.get(sp);
        if (!sp.getAbilities().instabuild && (!data.hired || data.level < LEVEL)) {
            sp.displayClientMessage(Component.translatable("middlemanagement.home_transfer.clearance", LEVEL).withStyle(ChatFormatting.RED), true);
            return InteractionResultHolder.fail(stack);
        }
        if (level.dimension() == Places.HOME) {
            Travel.leave(sp);
        } else if (!Travel.enter(sp, Places.HOME)) {
            return InteractionResultHolder.fail(stack);
        }
        stack.hurtAndBreak(1, sp, hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
        sp.getCooldowns().addCooldown(this, COOLDOWN);
        return InteractionResultHolder.success(stack);
    }

}
