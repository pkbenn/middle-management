package com.middlemanagement.places;

import com.middlemanagement.career.CareerService;
import com.middlemanagement.network.Net;
import com.middlemanagement.network.OpenScreenPayload;
import com.mojang.serialization.MapCodec;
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
 * An after-hours terminal, still logged in, in a break room deep in the Overtime: an employee can reach their own desk
 * from it (tasks, turn-ins, the shop), as if from a pocket computer. It's bolted down.
 */
public class AfterHoursTerminalBlock extends com.middlemanagement.terminal.TerminalBlock {
    public static final MapCodec<AfterHoursTerminalBlock> CODEC = simpleCodec(AfterHoursTerminalBlock::new);

    public AfterHoursTerminalBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer sp) {
            var data = CareerService.get(sp);
            if (!data.hired) {
                sp.displayClientMessage(Component.translatable("middlemanagement.after_hours.not_staff").withStyle(ChatFormatting.GRAY), true);
            } else {
                CareerService.tick(sp, data);
                CareerService.sync(sp);
                Net.send(sp, new OpenScreenPayload(OpenScreenPayload.POCKET, BlockPos.ZERO));
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
