package com.middlemanagement.terminal;

import com.middlemanagement.network.Net;
import com.mojang.serialization.MapCodec;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.network.OpenScreenPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.network.PacketDistributor;

/** The lobby terminal. Applicants answer its questions and get hired. */
public class HiringTerminalBlock extends TerminalBlock {
    public static final MapCodec<HiringTerminalBlock> CODEC = simpleCodec(HiringTerminalBlock::new);

    public HiringTerminalBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer) {
            com.middlemanagement.career.CareerData data = CareerService.get(serverPlayer);
            if (data.hired) {
                // Hired at another branch: move here and keep everything.
                if (com.middlemanagement.worldgen.TowerService.transfer(serverPlayer, data, pos)) {
                    CareerService.sync(serverPlayer);
                } else {
                    // Our own branch: print or upgrade the employee's keycard, then the requisition window (Level 4+).
                    com.middlemanagement.keycard.KeycardService.serviceAtTerminal(serverPlayer);
                    if (com.middlemanagement.career.CareerLevels.hasShop(data.level)) {
                        CareerService.sync(serverPlayer);
                        Net.send(serverPlayer, new OpenScreenPayload(OpenScreenPayload.REQUISITION, pos));
                    }
                }
            } else {
                Net.send(serverPlayer, new OpenScreenPayload(OpenScreenPayload.HIRING, pos));
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
