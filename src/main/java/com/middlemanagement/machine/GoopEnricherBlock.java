package com.middlemanagement.machine;

import com.mojang.serialization.MapCodec;
import com.middlemanagement.registry.ModBlockEntities;
import com.middlemanagement.registry.ModItems;
import com.middlemanagement.util.ItemMatch;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * Goop Enricher. Right-click with Goop to load it (sneak for the whole stack), right-click empty-handed to take the
 * Enriched Goop out. Needs power: 80 FE a tick while pressing, 8,000 FE per Enriched Goop.
 */
public class GoopEnricherBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public static final MapCodec<GoopEnricherBlock> CODEC = simpleCodec(GoopEnricherBlock::new);
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    public GoopEnricherBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GoopEnricherBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModBlockEntities.GOOP_ENRICHER.get()) return null;
        return (l, p, s, be) -> ((GoopEnricherBlockEntity) be).serverTick();
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        ItemInteractionResult bucket = com.middlemanagement.goop.GoopFluids.useContainer(stack,
                com.middlemanagement.goop.GoopFluids.ENRICHED.get(), level, pos, player, hand, hit.getDirection());
        if (bucket != null) {
            if (player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof GoopEnricherBlockEntity be) status(sp, be);
            return bucket;
        }
        if (!stack.is(ModItems.COMPANY_GOOP.get()) && !stack.is(ModItems.GOOP_BLOCK.get())) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof GoopEnricherBlockEntity be) {
            ItemStack offer = sp.isSecondaryUseActive() ? stack.copy() : stack.copyWithCount(1);
            int used = offer.getCount() - be.insertGoop(offer, false).getCount();
            if (used > 0) {
                if (!sp.isCreative()) stack.shrink(used);
                level.playSound(null, pos, SoundEvents.HONEY_BLOCK_PLACE, SoundSource.BLOCKS, 0.7F, 1.0F);
            }
            status(sp, be);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof GoopEnricherBlockEntity be) {
            int n = sp.isSecondaryUseActive() ? 0 : be.takeEnriched();
            if (n > 0) {
                ItemMatch.give(sp, new ItemStack(ModItems.ENRICHED_GOOP.get()), n);
                level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.6F, 1.2F);
            }
            status(sp, be);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    private static void status(ServerPlayer player, GoopEnricherBlockEntity be) {
        boolean noPower = be.stored() < GoopEnricherBlockEntity.FE_PER_TICK;
        Component msg = Component.translatable("middlemanagement.enricher.status", be.goop(), GoopEnricherBlockEntity.HOLD,
                be.enriched(), String.format("%,d", be.stored()));
        if (noPower) msg = Component.translatable("middlemanagement.enricher.no_power", msg);
        player.displayClientMessage(msg.copy().withStyle(noPower ? ChatFormatting.RED : ChatFormatting.AQUA), true);
    }
}
