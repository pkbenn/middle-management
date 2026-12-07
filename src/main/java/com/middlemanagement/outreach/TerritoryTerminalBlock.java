package com.middlemanagement.outreach;

import com.mojang.serialization.MapCodec;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.network.Net;
import com.middlemanagement.network.OpenScreenPayload;
import com.middlemanagement.terminal.TerminalBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Company Territory Terminal: stands in the lobby; lists towers, your Transit Pads and company villages. */
public class TerritoryTerminalBlock extends TerminalBlock {
    public static final MapCodec<TerritoryTerminalBlock> CODEC = simpleCodec(TerritoryTerminalBlock::new);

    public TerritoryTerminalBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer sp) {
            if (!CareerService.get(sp).hired) {
                sp.displayClientMessage(Component.translatable("middlemanagement.desk.not_employee"), true);
            } else {
                TerritoryService.opened(sp, pos);
                CareerService.sync(sp);
                Net.send(sp, new OpenScreenPayload(OpenScreenPayload.TERRITORY, pos));
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
