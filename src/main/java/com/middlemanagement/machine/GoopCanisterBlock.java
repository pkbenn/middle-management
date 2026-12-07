package com.middlemanagement.machine;

import com.middlemanagement.registry.ModItems;
import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Goop Canister. Put it next to a Transit Pad (any side, or under it) and the pad burns 1 Goop from it per trip.
 * Right-click with Goop to fill it (sneak to pour the whole stack), empty-handed to read the gauge.
 */
public class GoopCanisterBlock extends BaseEntityBlock {
    public static final MapCodec<GoopCanisterBlock> CODEC = simpleCodec(GoopCanisterBlock::new);
    /** 0 empty, 4 full: drives the window texture. */
    public static final IntegerProperty FILL = IntegerProperty.create("fill", 0, 4);
    private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 15, 14);

    public GoopCanisterBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FILL, 0));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FILL);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GoopCanisterBlockEntity(pos, state);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof GoopCanisterBlockEntity c) {
            return c.goop() <= 0 ? 0 : 1 + c.goop() * 14 / GoopCanisterBlockEntity.CAPACITY;
        }
        return 0;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        ItemInteractionResult bucket = com.middlemanagement.goop.GoopFluids.useContainer(stack,
                com.middlemanagement.goop.GoopFluids.GOOP.get(), level, pos, player, hand, hit.getDirection());
        if (bucket != null) {
            if (player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof GoopCanisterBlockEntity c) status(sp, c);
            return bucket;
        }
        if (GoopCanisterBlockEntity.goopIn(stack) <= 0) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof GoopCanisterBlockEntity c) {
            ItemStack offer = sp.isSecondaryUseActive() ? stack.copy() : stack.copyWithCount(1);
            int used = offer.getCount() - c.insertGoop(offer, false).getCount();
            if (used > 0) {
                if (!sp.isCreative()) stack.shrink(used);
                level.playSound(null, pos, SoundEvents.HONEY_BLOCK_PLACE, SoundSource.BLOCKS, 0.7F, 1.0F);
            }
            status(sp, c);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof GoopCanisterBlockEntity c) status(sp, c);
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof GoopCanisterBlockEntity c && c.goop() > 0) {
            // Breaking the canister spills what's in it as Goop Blocks and Goop, so nothing is lost.
            int goop = c.goop();
            for (int blocks = goop / 9; blocks > 0; blocks -= 64) {
                Block.popResource(level, pos, new ItemStack(ModItems.GOOP_BLOCK.get(), Math.min(64, blocks)));
            }
            if (goop % 9 > 0) Block.popResource(level, pos, new ItemStack(ModItems.COMPANY_GOOP.get(), goop % 9));
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    private static void status(ServerPlayer player, GoopCanisterBlockEntity c) {
        player.displayClientMessage(Component.translatable("middlemanagement.canister.status", c.goop(), GoopCanisterBlockEntity.CAPACITY)
                .withStyle(ChatFormatting.AQUA), true);
    }
}
