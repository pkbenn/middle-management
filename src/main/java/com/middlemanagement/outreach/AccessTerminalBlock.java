package com.middlemanagement.outreach;

import com.mojang.serialization.MapCodec;
import com.middlemanagement.terminal.TerminalBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * Company Access Terminal: puts the village it stands in on file for whoever placed it (see {@link AccessService}).
 * Only its owner can break it; it shrugs off explosions.
 */
public class AccessTerminalBlock extends TerminalBlock {
    public static final MapCodec<AccessTerminalBlock> CODEC = simpleCodec(AccessTerminalBlock::new);

    public AccessTerminalBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    /** The server refuses the placement (and says why) outside a village, or in someone else's. */
    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        if (context.getLevel() instanceof ServerLevel level && context.getPlayer() instanceof ServerPlayer player) {
            Component why = AccessService.refusal(player, level, context.getClickedPos());
            if (why != null) {
                player.displayClientMessage(why.copy().withStyle(ChatFormatting.RED), true);
                return null;
            }
        }
        return super.getStateForPlacement(context);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level instanceof ServerLevel server && placer instanceof ServerPlayer player) {
            AccessService.claimed(player, server, pos);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel server) {
            AccessService.released(server, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer sp) {
            TerritoryData.Claim c = TerritoryData.get(sp.server).claimByTerminal(level.dimension(), pos);
            if (c == null) {
                sp.displayClientMessage(Component.translatable("middlemanagement.access.unregistered"), true);
            } else if (!c.owner.equals(sp.getUUID())) {
                sp.displayClientMessage(Component.translatable("middlemanagement.access.info", c.name, c.ownerName), true);
            } else {
                AccessService.open(sp, pos);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
