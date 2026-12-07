package com.middlemanagement.ending;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * Company turf. Where the takeover has reached, the grass is Goop. A loose block never spreads by itself: like sculk, it
 * grows when something dies nearby ({@link TakeoverService#grow}). Around a tower the takeover also pushes it outward
 * ({@link TakeoverService#creepAround}). Animals won't spawn on it and plants won't grow on it (it isn't grass or dirt).
 * Silk Touch picks it up; otherwise it drops dirt.
 */
public class GoopGrassBlock extends Block {
    /**
     * Round 17: which sides join more goop grass. The lawn is drawn as one tissue across joined sides; an open side gets
     * a frayed edge where the goop thins out into the ground. Joined by default, so lawns in worlds from before this
     * show no seams until something next to them changes.
     */
    public static final BooleanProperty NORTH = BlockStateProperties.NORTH;
    public static final BooleanProperty EAST = BlockStateProperties.EAST;
    public static final BooleanProperty SOUTH = BlockStateProperties.SOUTH;
    public static final BooleanProperty WEST = BlockStateProperties.WEST;

    public GoopGrassBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(NORTH, true).setValue(EAST, true).setValue(SOUTH, true).setValue(WEST, true));
    }

    public static BooleanProperty side(Direction dir) {
        return switch (dir) {
            case NORTH -> NORTH;
            case EAST -> EAST;
            case SOUTH -> SOUTH;
            default -> WEST;
        };
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH, EAST, SOUTH, WEST);
    }

    /** The state that matches what's around {@code pos}: a side is joined where the block next to it is goop grass too. */
    public BlockState joined(BlockGetter level, BlockPos pos, BlockState state) {
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            state = state.setValue(side(dir), level.getBlockState(pos.relative(dir)).is(this));
        }
        return state;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return joined(context.getLevel(), context.getClickedPos(), defaultBlockState());
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return dir.getAxis().isHorizontal() ? state.setValue(side(dir), neighbor.is(this)) : state;
    }

    /** Most goop grass is set straight into the world (the creep, deaths, Herobrine's arrival): fix its sides as it lands. */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (level.isClientSide()) return;
        BlockState want = joined(level, pos, state);
        if (want != state) level.setBlock(pos, want, Block.UPDATE_CLIENTS);
    }

    /** Now and then a pale spore drifts up off it, and very rarely something underneath it clicks. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(6000) == 0) {
            level.playLocalSound(pos, SoundEvents.SCULK_CLICKING, SoundSource.BLOCKS, 0.25F, 0.55F + random.nextFloat() * 0.2F, false);
        }
        if (random.nextInt(12) != 0 || !level.getBlockState(pos.above()).isAir()) return;
        level.addParticle(ParticleTypes.WHITE_ASH, pos.getX() + random.nextDouble(), pos.getY() + 1.05, pos.getZ() + random.nextDouble(),
                0.0, 0.02, 0.0);
    }
}
