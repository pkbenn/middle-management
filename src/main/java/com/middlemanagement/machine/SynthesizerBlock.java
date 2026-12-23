package com.middlemanagement.machine;

import com.mojang.serialization.MapCodec;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.economy.GoopWallet;
import com.middlemanagement.goop.GoopFluids;
import com.middlemanagement.network.Net;
import com.middlemanagement.network.OpenScreenPayload;
import com.middlemanagement.registry.ModBlockEntities;
import com.middlemanagement.terminal.TerminalBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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
import net.neoforged.neoforge.fluids.FluidUtil;
import org.jetbrains.annotations.Nullable;

/**
 * Synthesizer: goop and power in, anything unlocked in the store out. Goop dropped in by hand or pipe is processed (the
 * front spins) and saved to a goop account it can be spent from later.
 */
public class SynthesizerBlock extends TerminalBlock implements EntityBlock {
    public static final MapCodec<SynthesizerBlock> CODEC = simpleCodec(SynthesizerBlock::new);
    /** Processing goop right now. */
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    public SynthesizerBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(LIT);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (placer instanceof ServerPlayer player && level.getBlockEntity(pos) instanceof SynthesizerBlockEntity be) be.claim(player);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof SynthesizerBlockEntity be) be.uploadAll();
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    /** Goop in hand goes into the machine: the whole stack, or a bucket of Liquid Goop. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        boolean bucket = FluidUtil.getFluidContained(stack).filter(f -> !GoopFluids.itemFor(f).isEmpty()).isPresent();
        if (!bucket && GoopWallet.blobsIn(stack.getItem()) == 0) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof SynthesizerBlockEntity be && unlocked(sp)) {
            be.claim(sp);
            if (bucket) {
                be.pour(sp, hand);
            } else {
                be.deposit(sp, (long) stack.getCount() * GoopWallet.blobsIn(stack.getItem()));
                if (!sp.isCreative()) stack.setCount(0);
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    private static boolean unlocked(ServerPlayer player) {
        if (CareerService.get(player).level >= SynthesisService.FIRST_TIER || player.isCreative()) return true;
        player.displayClientMessage(Component.translatable("middlemanagement.machine.locked", SynthesisService.FIRST_TIER)
                .withStyle(ChatFormatting.RED), true);
        return false;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT)) return;
        for (int i = 0; i < 2; i++) {
            level.addParticle(ParticleTypes.ITEM_SLIME, pos.getX() + 0.2 + random.nextDouble() * 0.6, pos.getY() + 1.05,
                    pos.getZ() + 0.2 + random.nextDouble() * 0.6, 0, 0.05, 0);
        }
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SynthesizerBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModBlockEntities.SYNTHESIZER.get()) return null;
        return (l, p, s, be) -> ((SynthesizerBlockEntity) be).serverTick();
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer sp && unlocked(sp)) {
            if (level.getBlockEntity(pos) instanceof SynthesizerBlockEntity be) be.claim(sp);
            CareerService.sync(sp);
            Net.send(sp, new OpenScreenPayload(OpenScreenPayload.SYNTH, pos));
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
