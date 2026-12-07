package com.middlemanagement.gear;

import com.middlemanagement.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * Company Alloy Shield: twice a shield's durability, back up 3 seconds after an axe hit instead of 5, and projectiles
 * that hit it fly straight back at whoever fired them (see {@link AlloyGearEvents}).
 */
public class AlloyShieldItem extends ShieldItem {
    public static final int DURABILITY = 672;
    /** Ticks the shield is down after an axe hit (vanilla: 100). */
    public static final int AXE_COOLDOWN = 60;

    public AlloyShieldItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack repair) {
        return repair.is(ModItems.COMPANY_ALLOY.get());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable("middlemanagement.alloy_shield.tooltip").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("middlemanagement.alloy_shield.tooltip2").withStyle(ChatFormatting.GRAY));
    }
}
