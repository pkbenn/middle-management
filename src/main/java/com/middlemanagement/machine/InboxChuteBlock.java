package com.middlemanagement.machine;

import com.mojang.serialization.MapCodec;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.network.Net;
import com.middlemanagement.network.OpenScreenPayload;
import com.middlemanagement.terminal.TerminalBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Inbox Chute: a company mail slot. Place one at your base to hand in delivery tasks without going to your desk.
 * It opens your task list like the pager does, but hand-ins work.
 */
public class InboxChuteBlock extends TerminalBlock {
    public static final MapCodec<InboxChuteBlock> CODEC = simpleCodec(InboxChuteBlock::new);

    public InboxChuteBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer sp) {
            if (CareerService.get(sp).hired) {
                CareerService.sync(sp);
                Net.send(sp, new OpenScreenPayload(OpenScreenPayload.CHUTE, pos));
            } else {
                sp.displayClientMessage(Component.translatable("middlemanagement.dispenser.not_employee").withStyle(ChatFormatting.RED), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
