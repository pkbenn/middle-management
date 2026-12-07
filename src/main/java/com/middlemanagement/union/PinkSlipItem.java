package com.middlemanagement.union;

import com.middlemanagement.registry.ModBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;

import java.util.List;

/** Pink Slip (round 15): a termination notice printed on goop. Used on the crown of the goop pyramid, it calls Brian. */
public class PinkSlipItem extends Item {
    public PinkSlipItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!context.getLevel().getBlockState(context.getClickedPos()).is(ModBlocks.ENRICHED_GOOP_BLOCK.get())) return InteractionResult.PASS;
        if (context.getLevel() instanceof ServerLevel level && context.getPlayer() instanceof ServerPlayer player) {
            Component why = UnionService.summon(player, level, context.getClickedPos(), context.getItemInHand());
            if (why != null) player.displayClientMessage(why.copy().withStyle(ChatFormatting.GRAY), true);
        }
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("middlemanagement.pink_slip.tooltip").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("middlemanagement.pink_slip.tooltip2").withStyle(ChatFormatting.DARK_RED));
    }
}
