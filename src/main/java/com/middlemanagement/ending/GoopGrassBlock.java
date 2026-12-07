package com.middlemanagement.ending;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Company turf. Where the takeover has reached, the grass is Goop. A loose block never spreads by itself: like sculk, it
 * grows when something dies nearby ({@link TakeoverService#grow}). Around a tower the takeover also pushes it outward
 * ({@link TakeoverService#creepAround}). Animals won't spawn on it and plants won't grow on it (it isn't grass or dirt).
 * Silk Touch picks it up; otherwise it drops dirt.
 */
public class GoopGrassBlock extends Block {
    public GoopGrassBlock(Properties properties) {
        super(properties);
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
