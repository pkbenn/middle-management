package com.middlemanagement.places;

import com.middlemanagement.terminal.TerminalBlock;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** The old enlistment terminal in a Recruitment Hall at Home. It still interviews whoever sits down. */
public class EnlistmentTerminalBlock extends TerminalBlock {
    public static final MapCodec<EnlistmentTerminalBlock> CODEC = simpleCodec(EnlistmentTerminalBlock::new);

    public EnlistmentTerminalBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer sp) Enlistment.start(sp, pos);
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
