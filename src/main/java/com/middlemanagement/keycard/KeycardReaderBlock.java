package com.middlemanagement.keycard;

import com.mojang.serialization.MapCodec;
import com.middlemanagement.worldgen.TowerData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Keycard reader: swipe a card with enough clearance and it gives a 3-second redstone pulse, so it opens an iron door
 * next to it. Sneak-use with your card to change the clearance it asks for (up to your own), except on readers inside
 * a company tower.
 */
public class KeycardReaderBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<KeycardReaderBlock> CODEC = simpleCodec(KeycardReaderBlock::new);
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    public static final IntegerProperty CLEARANCE = IntegerProperty.create("clearance", 1, 12);
    private static final int PULSE_TICKS = 60;

    public KeycardReaderBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(POWERED, false).setValue(CLEARANCE, 1));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, POWERED, CLEARANCE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        int card = KeycardService.clearance(sp);
        int needed = state.getValue(CLEARANCE);
        if (sp.isShiftKeyDown() && card > 0) {
            if (TowerData.get((ServerLevel) level).containing(pos) != null) {
                sp.displayClientMessage(Component.translatable("middlemanagement.reader.company_owned").withStyle(ChatFormatting.RED), true);
                return InteractionResult.CONSUME;
            }
            int next = needed >= card ? 1 : needed + 1;
            level.setBlock(pos, state.setValue(CLEARANCE, next), Block.UPDATE_ALL);
            sp.displayClientMessage(Component.translatable("middlemanagement.reader.set", next).withStyle(ChatFormatting.AQUA), true);
            return InteractionResult.CONSUME;
        }
        if (card >= needed) {
            level.setBlock(pos, state.setValue(POWERED, true), Block.UPDATE_ALL);
            level.updateNeighborsAt(pos, this);
            level.scheduleTick(pos, this, PULSE_TICKS);
            level.playSound(null, pos, com.middlemanagement.registry.ModSounds.KEYCARD_ACCEPT.get(), SoundSource.BLOCKS, 0.6F, 1.0F);
        } else {
            level.playSound(null, pos, com.middlemanagement.registry.ModSounds.KEYCARD_DENY.get(), SoundSource.BLOCKS, 0.6F, 1.0F);
            sp.displayClientMessage(Component.translatable(card == 0 ? "middlemanagement.keycard.required" : "middlemanagement.reader.denied", needed)
                    .withStyle(ChatFormatting.RED), true);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(POWERED)) {
            level.setBlock(pos, state.setValue(POWERED, false), Block.UPDATE_ALL);
            level.updateNeighborsAt(pos, this);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!moved && !state.is(newState.getBlock()) && state.getValue(POWERED)) {
            level.updateNeighborsAt(pos, this);
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return state.getValue(POWERED) ? 15 : 0;
    }
}
