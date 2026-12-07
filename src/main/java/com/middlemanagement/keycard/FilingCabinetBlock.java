package com.middlemanagement.keycard;

import com.mojang.serialization.MapCodec;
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
 * Office Filing Cabinet: opens your personal filing drawer, the same drawer from every cabinet (like an ender chest).
 * You need your keycard on you.
 */
public class FilingCabinetBlock extends TerminalBlock {
    public static final MapCodec<FilingCabinetBlock> CODEC = simpleCodec(FilingCabinetBlock::new);

    public FilingCabinetBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer sp) {
            if (KeycardService.clearance(sp) > 0) {
                KeycardService.openCabinet(sp);
            } else {
                sp.displayClientMessage(Component.translatable("middlemanagement.keycard.required").withStyle(ChatFormatting.RED), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
