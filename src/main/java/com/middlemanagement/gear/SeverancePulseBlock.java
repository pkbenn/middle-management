package com.middlemanagement.gear;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;

import java.util.ArrayList;
import java.util.List;

/**
 * The Severance Pulse: a one-shot EMP. Right-click it or give it a redstone signal and it counts down
 * {@link #COUNTDOWN} seconds, then empties every battery in {@link #RADIUS} blocks: FE in blocks that let it out,
 * FE in everything everyone carries or wears, and all Synergy Suit charge. Suits stay offline for
 * {@link #LOCKOUT_TICKS} even on credit billing, fliers drop (with slow falling), and the pulse is used up.
 * It doesn't care who set it off.
 */
public class SeverancePulseBlock extends Block {
    public static final IntegerProperty COUNT = IntegerProperty.create("count", 0, 5);
    public static final int COUNTDOWN = 5;
    public static final int RADIUS = 16;
    public static final int LOCKOUT_TICKS = 600;
    public static final String LOCKOUT_KEY = "middlemanagement_severed_until";

    public SeverancePulseBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(COUNT, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(COUNT);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide()) arm(level, pos, state);
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        if (!level.isClientSide() && level.hasNeighborSignal(pos)) arm(level, pos, state);
    }

    public static void arm(Level level, BlockPos pos, BlockState state) {
        if (state.getValue(COUNT) != 0) return;
        level.setBlock(pos, state.setValue(COUNT, COUNTDOWN), Block.UPDATE_ALL);
        level.scheduleTick(pos, state.getBlock(), 20);
        level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 1.0F, 1.2F);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int count = state.getValue(COUNT);
        if (count == 0) return;
        if (count > 1) {
            level.setBlock(pos, state.setValue(COUNT, count - 1), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 1.0F, 1.2F + (COUNTDOWN - count) * 0.15F);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 6, 0.3, 0.2, 0.3, 0.05);
            level.scheduleTick(pos, this, 20);
            return;
        }
        level.removeBlock(pos, false);
        pulse(level, pos);
    }

    /** Fires the pulse centred on {@code pos}. Returns the FE it destroyed. */
    public static long pulse(ServerLevel level, BlockPos pos) {
        long gone = 0;
        AABB area = new AABB(pos).inflate(RADIUS);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, area, LivingEntity::isAlive)) {
            gone += EnergyDrain.drainEntity(e, Integer.MAX_VALUE);
            if (e instanceof ServerPlayer p && !p.getAbilities().instabuild && !p.isSpectator()) {
                p.getPersistentData().putLong(LOCKOUT_KEY, level.getGameTime() + LOCKOUT_TICKS);
                if (p.getAbilities().flying) {
                    p.getAbilities().flying = false;
                    p.onUpdateAbilities();
                }
                p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 200));
                p.displayClientMessage(Component.translatable("middlemanagement.pulse.hit").withStyle(ChatFormatting.RED), true);
            }
        }
        List<BlockPos> stores = new ArrayList<>();
        ChunkPos lo = new ChunkPos(pos.offset(-RADIUS, 0, -RADIUS)), hi = new ChunkPos(pos.offset(RADIUS, 0, RADIUS));
        for (int cx = lo.x; cx <= hi.x; cx++) {
            for (int cz = lo.z; cz <= hi.z; cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                for (BlockEntity be : level.getChunk(cx, cz).getBlockEntities().values()) {
                    if (be.getBlockPos().distSqr(pos) <= RADIUS * RADIUS) stores.add(be.getBlockPos());
                }
            }
        }
        for (BlockPos at : stores) {
            for (int i = 0; i < 64; i++) {   // big batteries hand power out in slices
                int got = EnergyDrain.drainBlock(level, at, Integer.MAX_VALUE);
                gone += got;
                if (got <= 0) break;
            }
        }
        level.playSound(null, pos, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 3.0F, 0.6F);
        level.playSound(null, pos, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 1.5F, 1.6F);
        level.sendParticles(ParticleTypes.FLASH, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 1, 0, 0, 0, 0);
        for (int i = 0; i < 48; i++) {
            double a = i * Math.PI * 2 / 48;
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5 + Math.cos(a) * 3, pos.getY() + 0.6,
                    pos.getZ() + 0.5 + Math.sin(a) * 3, 1, Math.cos(a), 0, Math.sin(a), 0.6);
        }
        return gone;
    }

    /** Whether a pulse knocked this player's suit offline. */
    public static boolean severed(Player player) {
        return player.getPersistentData().getLong(LOCKOUT_KEY) > player.level().getGameTime();
    }
}
