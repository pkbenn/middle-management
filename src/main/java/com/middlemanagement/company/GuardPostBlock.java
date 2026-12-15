package com.middlemanagement.company;

import com.middlemanagement.goop.GoopFuel;
import com.middlemanagement.registry.ModBlockEntities;
import com.middlemanagement.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/** Guard Post. Right-click with a Guard Contract to hire a guard (3 max), with goop to stock the medicine that heals them. */
public class GuardPostBlock extends Block implements EntityBlock {
    public GuardPostBlock(Properties properties) {
        super(properties);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GuardPostBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModBlockEntities.GUARD_POST.get()) return null;
        return (l, p, s, be) -> ((GuardPostBlockEntity) be).serverTick();
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (placer instanceof Player player && level.getBlockEntity(pos) instanceof GuardPostBlockEntity post) post.setOwner(player);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof GuardPostBlockEntity post) {
            post.dismiss();
            // Contracts aren't lost with the post.
            if (post.contracts() > 0) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), new ItemStack(ModItems.GUARD_CONTRACT.get(), post.contracts()));
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        boolean contract = stack.is(ModItems.GUARD_CONTRACT.get());
        boolean fuel = GoopFuel.value(stack) > 0;
        if (!contract && !fuel) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof GuardPostBlockEntity post) {
            if (!post.isOwner(sp)) {
                sp.displayClientMessage(Component.translatable("middlemanagement.guardpost.not_yours", post.ownerName()).withStyle(ChatFormatting.RED), true);
                return ItemInteractionResult.sidedSuccess(level.isClientSide());
            }
            if (contract) {
                if (post.addContract()) {
                    if (!sp.isCreative()) stack.shrink(1);
                    level.playSound(null, pos, SoundEvents.VILLAGER_WORK_CARTOGRAPHER, SoundSource.BLOCKS, 1.0F, 1.0F);
                } else {
                    sp.displayClientMessage(Component.translatable("middlemanagement.guardpost.full", GuardPostBlockEntity.MAX_GUARDS).withStyle(ChatFormatting.GRAY), true);
                    return ItemInteractionResult.sidedSuccess(level.isClientSide());
                }
            } else {
                ItemStack offer = sp.isSecondaryUseActive() ? stack.copy() : stack.copyWithCount(1);
                int used = offer.getCount() - post.input.insertItem(0, offer, false).getCount();
                if (used > 0 && !sp.isCreative()) stack.shrink(used);
                if (used > 0) level.playSound(null, pos, SoundEvents.HONEY_BLOCK_PLACE, SoundSource.BLOCKS, 0.7F, 1.2F);
            }
            status(sp, post);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof GuardPostBlockEntity post) status(sp, post);
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    private static void status(ServerPlayer player, GuardPostBlockEntity post) {
        int hearts = post.goop() * GuardPostBlockEntity.HP_PER_GOOP / 2;
        Component msg = post.contracts() == 0
                ? Component.translatable("middlemanagement.guardpost.none")
                : post.goop() == 0
                ? Component.translatable("middlemanagement.guardpost.off_duty", post.contracts())
                : Component.translatable("middlemanagement.guardpost.status", post.contracts(), GuardPostBlockEntity.MAX_GUARDS, post.goop(), hearts);
        player.displayClientMessage(msg.copy().withStyle(post.goop() > 0 && post.contracts() > 0 ? ChatFormatting.AQUA : ChatFormatting.YELLOW), true);
    }
}
