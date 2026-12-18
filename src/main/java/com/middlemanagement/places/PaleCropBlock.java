package com.middlemanagement.places;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Pale wheat: what Evergreen grows now. White stalks and soft bulbs where the grain used to be. It only grows in the
 * Pale (anywhere else the seeds sit in the ground and do nothing). Ripe wheat gives bulbs and a few goop blobs: a
 * farm in the Pale earns a living (person's call, 2026-12-17), and only there.
 */
public class PaleCropBlock extends CropBlock {
    public static final MapCodec<PaleCropBlock> CODEC = simpleCodec(PaleCropBlock::new);

    public PaleCropBlock(Properties properties) {
        super(properties);
    }

    @Override
    public MapCodec<? extends CropBlock> codec() {
        return CODEC;
    }

    @Override
    protected ItemLike getBaseSeedId() {
        return Places.PALE_SEEDS.get();
    }

    /** Only the Pale is dead enough for it. */
    public static boolean grows(ServerLevel level) {
        return level.dimension() == Places.HOME;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (grows(level)) super.randomTick(state, level, pos, random);
    }

    @Override
    public boolean isValidBonemealTarget(net.minecraft.world.level.LevelReader level, BlockPos pos, BlockState state) {
        return level instanceof ServerLevel server ? grows(server) && super.isValidBonemealTarget(level, pos, state)
                : super.isValidBonemealTarget(level, pos, state);
    }

    /** Light doesn't matter: nothing here has seen real sun in years. */
    @Override
    protected boolean canSurvive(BlockState state, net.minecraft.world.level.LevelReader level, BlockPos pos) {
        return mayPlaceOn(level.getBlockState(pos.below()), level, pos.below());
    }
}
