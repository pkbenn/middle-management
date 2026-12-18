package com.middlemanagement.places;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

/** A page of the Observation Log, found in the old lab in the Overtime. Use it to read it. */
public class ObservationLogItem extends Item {
    public static final int PAGES = 7;

    public ObservationLogItem(Properties properties) {
        super(properties);
    }

    public static int page(ItemStack stack) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return Math.floorMod(tag.getInt("page"), PAGES);
    }

    public static ItemStack of(int page) {
        ItemStack stack = new ItemStack(AfterHours.OBSERVATION_LOG.get());
        CompoundTag tag = new CompoundTag();
        tag.putInt("page", page);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stack;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide()) {
            int page = page(stack);
            player.sendSystemMessage(Component.translatable("middlemanagement.observation_log.title." + page).withStyle(ChatFormatting.AQUA));
            player.sendSystemMessage(Component.translatable("middlemanagement.observation_log.text." + page).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable("item.middlemanagement.observation_log.numbered", page(stack) + 1);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("middlemanagement.observation_log.title." + page(stack)).withStyle(ChatFormatting.GRAY));
    }
}
