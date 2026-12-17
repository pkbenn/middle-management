package com.middlemanagement.security;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;

/** A key for Company Doors. Blank until a door's installer links it; anyone holding a linked card opens those doors. */
public class AccessCardItem extends Item {
    public AccessCardItem(Properties properties) {
        super(properties);
    }

    public static int code(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt("door_code");
    }

    static void link(ItemStack stack, int code) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt("door_code", code));
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return code(stack) != 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        int code = code(stack);
        tooltip.add((code == 0 ? Component.translatable("middlemanagement.access_card.blank")
                : Component.translatable("middlemanagement.access_card.linked", String.format("%05X", code))).withStyle(ChatFormatting.GRAY));
    }
}
