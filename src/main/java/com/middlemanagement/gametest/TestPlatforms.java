package com.middlemanagement.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;

/**
 * A stone floor high over a test's own spot, for tests that build a whole structure. Building over the test (rather
 * than thousands of blocks away) keeps it in chunks the server is already ticking, so the mobs a structure places
 * can be found straight away. Each test picks its own height so neighbouring tests' floors don't meet.
 */
final class TestPlatforms {
    private TestPlatforms() {}

    /** Lays a (2r+1)-square floor {@code up} blocks over the test and returns the spot just above its middle. */
    static BlockPos platform(GameTestHelper helper, int up, int r) {
        ServerLevel level = helper.getLevel();
        BlockPos mid = helper.absolutePos(BlockPos.ZERO).above(up);
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                level.setBlock(mid.offset(dx, -1, dz), Blocks.STONE.defaultBlockState(), 2);
                for (int h = 0; h < 24; h++) level.setBlock(mid.offset(dx, h, dz), Blocks.AIR.defaultBlockState(), 2);
            }
        }
        return mid;
    }
}
