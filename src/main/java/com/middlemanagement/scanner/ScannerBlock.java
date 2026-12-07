package com.middlemanagement.scanner;

import com.mojang.serialization.MapCodec;
import com.middlemanagement.terminal.TerminalBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Company Scanner: use it while holding an item from another mod to add it to your shop catalog (uses one up). */
public class ScannerBlock extends TerminalBlock {
    public static final MapCodec<ScannerBlock> CODEC = simpleCodec(ScannerBlock::new);

    public ScannerBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (player instanceof ServerPlayer sp) ScannerService.scan(sp, stack);
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer sp) ScannerService.scan(sp, ItemStack.EMPTY);
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
