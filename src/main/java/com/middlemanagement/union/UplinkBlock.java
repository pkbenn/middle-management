package com.middlemanagement.union;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import org.joml.Vector3f;

/**
 * Home Office Uplink (round 15): a rack in every tower's lobby that keeps the building talking to Home Office. Only
 * Union members (and creative players) can break it. While it's down, that tower's goop grass front stands still.
 * It drops nothing, and IT puts it back after union.uplinkDownDays (see {@link UplinkService}).
 */
public class UplinkBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<UplinkBlock> CODEC = simpleCodec(UplinkBlock::new);

    public UplinkBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    /** A faint blue blink now and then: it's on. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(4) != 0) return;
        Direction f = state.getValue(FACING);
        double x = pos.getX() + 0.5 + f.getStepX() * 0.52 + (random.nextDouble() - 0.5) * 0.5 * Math.abs(f.getStepZ());
        double z = pos.getZ() + 0.5 + f.getStepZ() * 0.52 + (random.nextDouble() - 0.5) * 0.5 * Math.abs(f.getStepX());
        level.addParticle(new DustParticleOptions(new Vector3f(0.4F, 0.75F, 1.0F), 0.5F), x, pos.getY() + 0.3 + random.nextDouble() * 0.5, z, 0, 0, 0);
    }
}
