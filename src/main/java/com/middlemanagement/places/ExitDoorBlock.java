package com.middlemanagement.places;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A plain grey door under a lit EXIT sign. In the Overtime it takes you back where you came in (with any Lost Interns
 * following you). Anywhere else it's just a door that opens onto nothing. It drops itself, so you can take one home or
 * fit one in your base down there.
 */
public class ExitDoorBlock extends DoorBlock {
    public ExitDoorBlock(BlockSetType type, Properties properties) {
        super(type, properties);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.dimension() != Places.OVERTIME) {
            if (player instanceof ServerPlayer sp) {
                sp.displayClientMessage(Component.translatable("middlemanagement.exit_door.nothing").withStyle(ChatFormatting.GRAY), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide());
        }
        if (player instanceof ServerPlayer sp) Travel.exit(sp);
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
