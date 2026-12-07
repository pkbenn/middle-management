package com.middlemanagement.tracking;

import com.middlemanagement.OfficeConfig;
import com.middlemanagement.goop.GoopFuel;
import com.middlemanagement.registry.ModBlockEntities;
import com.middlemanagement.registry.ModItems;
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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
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
 * Signal Jammer: while fuelled, anyone within a 240 x 240 area (full height) can't be found by trackers.
 * The company locator shows 1, 1, 1 and remote viewing fails; other mods' player trackers lose them too.
 * Runs on Goop only (Company Goop, Goop Blocks or Enriched Goop), by hand or from a hopper.
 * A Detector Module (right-click it in) makes it list and announce everyone who walks into its area.
 */
public class SignalJammerBlock extends Block implements EntityBlock {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    public SignalJammerBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SignalJammerBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModBlockEntities.SIGNAL_JAMMER.get()) return null;
        return (l, p, s, be) -> ((SignalJammerBlockEntity) be).serverTick();
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (placer instanceof Player player && level.getBlockEntity(pos) instanceof SignalJammerBlockEntity jammer) {
            jammer.setOwner(player);
        }
    }

    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof SignalJammerBlockEntity jammer ? jammer.signal() : 0;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        boolean fuel = GoopFuel.value(stack) > 0;
        boolean module = stack.is(ModItems.DETECTOR_MODULE.get());
        if (!fuel && !module) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.getBlockEntity(pos) instanceof SignalJammerBlockEntity jammer && player instanceof ServerPlayer sp) {
            if (module) {
                if (jammer.hasDetector()) {
                    sp.displayClientMessage(Component.translatable("middlemanagement.detector.already").withStyle(ChatFormatting.GRAY), true);
                } else {
                    jammer.installDetector();
                    if (!sp.isCreative()) stack.shrink(1);
                    level.playSound(null, pos, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 0.6F, 1.4F);
                    sp.displayClientMessage(Component.translatable("middlemanagement.detector.installed").withStyle(ChatFormatting.AQUA), true);
                }
            } else {
                // One item, or the whole stack while sneaking.
                ItemStack offer = sp.isSecondaryUseActive() ? stack.copy() : stack.copyWithCount(1);
                ItemStack left = jammer.input.insertItem(0, offer, false);
                int used = offer.getCount() - left.getCount();
                if (used > 0) {
                    if (!sp.isCreative()) stack.shrink(used);
                    level.playSound(null, pos, SoundEvents.HONEY_BLOCK_PLACE, SoundSource.BLOCKS, 0.7F, 1.2F);
                    status(sp, jammer);
                } else {
                    sp.displayClientMessage(Component.translatable("middlemanagement.jammer.full").withStyle(ChatFormatting.GRAY), true);
                }
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof SignalJammerBlockEntity jammer) {
            status(sp, jammer);
            if (jammer.hasDetector()) {
                var names = jammer.seenNow();
                sp.sendSystemMessage(names.isEmpty()
                        ? Component.translatable("middlemanagement.detector.nobody").withStyle(ChatFormatting.GRAY)
                        : Component.translatable("middlemanagement.detector.list", String.join(", ", names)).withStyle(ChatFormatting.GOLD));
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    private static void status(ServerPlayer player, SignalJammerBlockEntity jammer) {
        long minutes = jammer.fuel() / 20 / 60;
        Component msg = jammer.fuel() > 0
                ? Component.translatable("middlemanagement.jammer.on", minutes / 60, String.format("%02d", minutes % 60),
                        OfficeConfig.jammerRadius() * 2)
                : Component.translatable("middlemanagement.jammer.off");
        player.displayClientMessage(msg.copy().withStyle(jammer.fuel() > 0 ? ChatFormatting.AQUA : ChatFormatting.RED), true);
    }
}
