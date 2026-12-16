package com.middlemanagement.desert;

import com.middlemanagement.registry.ModBlocks;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Lifeblood Purifier: once a second it turns up to {@link #PER_SECOND} goop grass blocks within {@link #RADIUS}
 * back into grass, nearest first by scan order, so the lawn can't hold ground round it. No fuel: the serum in it is
 * the cost.
 */
public class LifebloodPurifierBlock extends Block {
    public static final MapCodec<LifebloodPurifierBlock> CODEC = simpleCodec(LifebloodPurifierBlock::new);
    public static final int RADIUS = 16, PER_SECOND = 8;

    public LifebloodPurifierBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        if (!old.is(this)) level.scheduleTick(pos, this, 20);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        purify(level, pos);
        level.scheduleTick(pos, this, 20);
    }

    /** Turns back up to {@link #PER_SECOND} goop grass blocks; returns how many. */
    public static int purify(ServerLevel level, BlockPos centre) {
        int done = 0;
        // shortcut: scans the whole cube each second (33x17x33); fine for a handful of purifiers, cache spots if servers lag.
        for (BlockPos p : BlockPos.betweenClosed(centre.offset(-RADIUS, -8, -RADIUS), centre.offset(RADIUS, 8, RADIUS))) {
            if (!level.getBlockState(p).is(ModBlocks.GOOP_GRASS.get())) continue;
            level.setBlockAndUpdate(p, Blocks.GRASS_BLOCK.defaultBlockState());
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX() + 0.5, p.getY() + 1.1, p.getZ() + 0.5, 2, 0.3, 0.1, 0.3, 0);
            if (++done >= PER_SECOND) break;
        }
        return done;
    }
}
