package com.middlemanagement.security;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * Company Door: an alloy door that ignores hands and redstone and opens only for an Access Card linked to it, then
 * shuts itself after {@link #OPEN_TICKS}. Whoever installs it links cards: sneak-use a blank card on it to cut a key, or
 * a card already linked to another of your doors to put this one on the same key. An Override Tablet forces it.
 */
public class CompanyDoorBlock extends DoorBlock implements EntityBlock {
    public static final int OPEN_TICKS = 100;

    public CompanyDoorBlock(Properties properties) {
        super(BlockSetType.IRON, properties);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? new CompanyDoorBlockEntity(pos, state) : null;
    }

    @Nullable
    static CompanyDoorBlockEntity lock(Level level, BlockPos pos, BlockState state) {
        BlockPos lower = state.getValue(HALF) == DoubleBlockHalf.LOWER ? pos : pos.below();
        return level.getBlockEntity(lower) instanceof CompanyDoorBlockEntity be ? be : null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        CompanyDoorBlockEntity lock = lock(level, pos, state);
        if (lock != null && !level.isClientSide()) {
            lock.code = 1 + level.random.nextInt(0xFFFFF);
            lock.owner = placer instanceof Player p ? p.getUUID() : null;
            lock.setChanged();
        }
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(Security.ACCESS_CARD.get())) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide()) return ItemInteractionResult.SUCCESS;
        CompanyDoorBlockEntity lock = lock(level, pos, state);
        if (lock == null) return ItemInteractionResult.FAIL;
        int card = AccessCardItem.code(stack);
        if (player.isShiftKeyDown() && player.getUUID().equals(lock.owner)) {
            if (card == 0) {
                AccessCardItem.link(stack, lock.code);
                player.displayClientMessage(Component.translatable("middlemanagement.door.linked").withStyle(ChatFormatting.AQUA), true);
            } else {
                lock.code = card;
                lock.setChanged();
                player.displayClientMessage(Component.translatable("middlemanagement.door.rekeyed").withStyle(ChatFormatting.AQUA), true);
            }
            level.playSound(null, pos, com.middlemanagement.registry.ModSounds.KEYCARD_ACCEPT.get(), SoundSource.BLOCKS, 0.6F, 1.4F);
            return ItemInteractionResult.CONSUME;
        }
        if (card != 0 && card == lock.code) {
            open(level, pos, state);
            level.playSound(null, pos, com.middlemanagement.registry.ModSounds.KEYCARD_ACCEPT.get(), SoundSource.BLOCKS, 0.6F, 1.0F);
        } else {
            level.playSound(null, pos, com.middlemanagement.registry.ModSounds.KEYCARD_DENY.get(), SoundSource.BLOCKS, 0.6F, 1.0F);
            player.displayClientMessage(Component.translatable("middlemanagement.door.denied").withStyle(ChatFormatting.RED), true);
        }
        return ItemInteractionResult.CONSUME;
    }

    /** Opens the door and shuts it again after {@link #OPEN_TICKS}. */
    public static void open(Level level, BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof CompanyDoorBlock door)) return;
        BlockPos lower = state.getValue(HALF) == DoubleBlockHalf.LOWER ? pos : pos.below();
        door.setOpen(null, level, level.getBlockState(lower), lower, true);
        level.scheduleTick(lower, door, OPEN_TICKS);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(OPEN)) setOpen(null, level, state, pos, false);
    }

    /** Redstone does nothing: only a card (or a tablet) opens it. */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {}

    /** Tells the door's installer, if online, that someone is working on it. */
    static void alarm(ServerLevel level, BlockPos pos, BlockState state, Player by) {
        CompanyDoorBlockEntity lock = lock(level, pos, state);
        if (lock == null || lock.owner == null) return;
        Player owner = level.getServer().getPlayerList().getPlayer(lock.owner);
        if (owner != null && owner != by) {
            owner.sendSystemMessage(Component.translatable("middlemanagement.door.alarm", by.getDisplayName(), pos.getX(), pos.getY(), pos.getZ())
                    .withStyle(ChatFormatting.RED));
        }
        level.playSound(null, pos, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 1.5F, 0.6F);
    }
}
