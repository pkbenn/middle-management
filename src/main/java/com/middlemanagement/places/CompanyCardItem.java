package com.middlemanagement.places;

import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerService;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;

/**
 * A Company Credit Card left behind in the Pale. Each one still carries a balance (set by the loot table in its
 * "credits" data); use it on your desk computer and the balance moves to your account.
 */
public class CompanyCardItem extends Item {
    public static final long DEFAULT_BALANCE = 250_000;

    public CompanyCardItem(Properties properties) {
        super(properties);
    }

    public static long balance(ItemStack stack) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return tag.contains("credits") ? Math.max(0, tag.getLong("credits")) : DEFAULT_BALANCE;
    }

    public static ItemStack of(long credits) {
        ItemStack stack = new ItemStack(Places.COMPANY_CARD.get());
        CompoundTag tag = new CompoundTag();
        tag.putLong("credits", credits);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stack;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("middlemanagement.company_card.balance", String.format("%,d", balance(stack))).withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("middlemanagement.company_card.how").withStyle(ChatFormatting.GRAY));
    }

    /** The desk computer takes the card held in the main hand. */
    public static boolean cashIn(ServerPlayer player) {
        ItemStack held = player.getMainHandItem();
        if (!held.is(Places.COMPANY_CARD.get())) return false;
        CareerData data = CareerService.get(player);
        if (!data.hired) return false;
        long credits = balance(held);
        if (!player.getAbilities().instabuild) held.shrink(1);
        data.credits += credits;
        CareerService.sync(player);
        player.sendSystemMessage(Component.translatable("middlemanagement.company_card.paid", String.format("%,d", credits)).withStyle(ChatFormatting.GREEN));
        player.level().playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8F, 0.7F);
        return true;
    }
}
