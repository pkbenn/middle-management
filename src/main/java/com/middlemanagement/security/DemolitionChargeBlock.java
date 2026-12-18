package com.middlemanagement.security;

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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The Demolition Charge: the total-destruction option. Arm it (use it) and it counts down {@link #FUSE} seconds,
 * ringing an alarm everyone within {@link #WARN_RANGE} blocks hears, then blows like a charged creeper and dissolves
 * every company block within {@link #RADIUS}. Inside a running Harmony Projector's field it fizzles and is lost, so
 * the projector has to be starved first. Breaking it while armed defuses it, and an armed charge drops nothing (its loot table checks).
 */
public class DemolitionChargeBlock extends Block {
    public static final IntegerProperty COUNT = IntegerProperty.create("count", 0, 20);
    public static final int FUSE = 20, RADIUS = 4, WARN_RANGE = 96;

    public DemolitionChargeBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(COUNT, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(COUNT);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server && state.getValue(COUNT) == 0) {
            level.setBlock(pos, state.setValue(COUNT, FUSE), 3);
            level.scheduleTick(pos, this, 20);
            for (ServerPlayer p : server.players()) {
                if (p.distanceToSqr(Vec3.atCenterOf(pos)) < WARN_RANGE * WARN_RANGE) {
                    p.sendSystemMessage(Component.translatable("middlemanagement.demolition.armed", FUSE, pos.getX(), pos.getY(), pos.getZ())
                            .withStyle(ChatFormatting.RED));
                }
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int count = state.getValue(COUNT);
        if (count == 0) return;
        if (count > 1) {
            level.setBlock(pos, state.setValue(COUNT, count - 1), 3);
            level.playSound(null, pos, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 3.0F, count <= 5 ? 1.6F : 0.8F);
            level.scheduleTick(pos, this, 20);
            return;
        }
        level.removeBlock(pos, false);
        if (HarmonyProjectorBlockEntity.covering(level, Vec3.atCenterOf(pos)) != null) {
            level.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 40, 0.4, 0.4, 0.4, 0.02);
            level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 2.0F, 0.6F);
            return;
        }
        level.explode(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 6.0F, Level.ExplosionInteraction.TNT);
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-RADIUS, -RADIUS, -RADIUS), pos.offset(RADIUS, RADIUS, RADIUS))) {
            if (p.distSqr(pos) <= RADIUS * RADIUS && AlloySolventItem.flasks(level.getBlockState(p)) > 0
                    && HarmonyProjectorBlockEntity.covering(level, Vec3.atCenterOf(p)) == null) {
                level.destroyBlock(p, false);
            }
        }
    }
}
