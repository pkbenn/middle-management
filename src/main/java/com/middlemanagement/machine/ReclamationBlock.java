package com.middlemanagement.machine;

import com.mojang.serialization.MapCodec;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.registry.ModBlockEntities;
import com.middlemanagement.registry.ModItems;
import com.middlemanagement.terminal.TerminalBlock;
import com.middlemanagement.util.ItemMatch;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * Reclamation Unit. Use it holding an item to feed it the whole stack. Use it empty-handed to take the Goop it made.
 * Sneak-use empty-handed to get back the items it hasn't processed yet (your undo). Two per player; unlocks at Level {@link #LEVEL}.
 */
public class ReclamationBlock extends TerminalBlock implements EntityBlock {
    public static final MapCodec<ReclamationBlock> CODEC = simpleCodec(ReclamationBlock::new);
    public static final int LEVEL = 2;
    public static final int PER_PLAYER = 2;

    public ReclamationBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ReclamationBlockEntity(pos, state);
    }

    @Nullable
    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModBlockEntities.RECLAMATION.get()) return null;
        return (l, p, s, be) -> ((ReclamationBlockEntity) be).serverTick();
    }

    private static boolean allowed(ServerPlayer player) {
        if (CareerService.get(player).level >= LEVEL || player.isCreative()) return true;
        player.displayClientMessage(Component.translatable("middlemanagement.machine.locked", LEVEL).withStyle(ChatFormatting.RED), true);
        return false;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && placer instanceof ServerPlayer player
                && level.getBlockEntity(pos) instanceof ReclamationBlockEntity be) {
            be.setOwner(player.getUUID());
            MachineLimits.get(player.server).add(player.getUUID(), level.dimension(), pos);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && !level.isClientSide()
                && level.getBlockEntity(pos) instanceof ReclamationBlockEntity be) {
            for (int i = 0; i < ReclamationBlockEntity.INPUT_SLOTS; i++) {
                net.minecraft.world.Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), be.input.getStackInSlot(i).copy());
            }
            int goop = be.takeGoop();
            while (goop > 0) {
                int n = Math.min(64, goop);
                net.minecraft.world.Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), new ItemStack(ModItems.COMPANY_GOOP.get(), n));
                goop -= n;
            }
            if (be.owner() != null && level.getServer() != null) {
                MachineLimits.get(level.getServer()).remove(be.owner(), level.dimension(), pos);
            }
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer sp) || !(level.getBlockEntity(pos) instanceof ReclamationBlockEntity be)) {
            return ItemInteractionResult.sidedSuccess(level.isClientSide());
        }
        if (!allowed(sp)) return ItemInteractionResult.CONSUME;
        if (!ReclamationBlockEntity.accepts(stack)) {
            sp.displayClientMessage(Component.translatable("middlemanagement.reclaim.rejected").withStyle(ChatFormatting.RED), true);
            return ItemInteractionResult.CONSUME;
        }
        ItemStack left = stack.copy();
        for (int i = 0; i < ReclamationBlockEntity.INPUT_SLOTS && !left.isEmpty(); i++) {
            left = be.input.insertItem(i, left, false);
        }
        int fed = stack.getCount() - left.getCount();
        stack.setCount(left.getCount());
        if (fed > 0) {
            level.playSound(null, pos, SoundEvents.HONEY_BLOCK_SLIDE, SoundSource.BLOCKS, 0.8F, 0.8F);
        }
        status(sp, be);
        return ItemInteractionResult.CONSUME;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer sp) || !(level.getBlockEntity(pos) instanceof ReclamationBlockEntity be)) {
            return InteractionResult.sidedSuccess(level.isClientSide());
        }
        if (!allowed(sp)) return InteractionResult.CONSUME;
        if (sp.isShiftKeyDown()) {
            int returned = 0;
            for (int i = 0; i < ReclamationBlockEntity.INPUT_SLOTS; i++) {
                ItemStack s = be.input.extractItem(i, 64, false);
                if (s.isEmpty()) continue;
                returned += s.getCount();
                sp.getInventory().placeItemBackInInventory(s);
            }
            sp.displayClientMessage(Component.translatable("middlemanagement.reclaim.returned", returned).withStyle(ChatFormatting.GRAY), true);
            return InteractionResult.CONSUME;
        }
        int goop = be.takeGoop();
        if (goop > 0) ItemMatch.give(sp, new ItemStack(ModItems.COMPANY_GOOP.get()), goop);
        status(sp, be);
        return InteractionResult.CONSUME;
    }

    private static void status(ServerPlayer player, ReclamationBlockEntity be) {
        player.displayClientMessage(Component.translatable("middlemanagement.reclaim.status", be.queued(), be.progressPercent(), be.goopReady())
                .withStyle(ChatFormatting.AQUA), true);
    }
}
