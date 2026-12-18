package com.middlemanagement.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;

/**
 * A stone floor high over a test's own spot, for tests that build a whole structure. Building over the test (rather
 * than thousands of blocks away) keeps it in chunks the server is already ticking, so the mobs a structure places
 * can be found straight away. Each such test runs in a batch of its own (anything standing on another test's floor
 * would be the "surface" for this one) and clears its floor when it passes.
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
                // All the way up: builders find the ground by heightmap, and anything left overhead by another test would be "the ground".
                for (int y = mid.getY(); y < level.getMaxBuildHeight(); y++) {
                    BlockPos p = new BlockPos(mid.getX() + dx, y, mid.getZ() + dz);
                    if (!level.getBlockState(p).isAir()) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
        return mid;
    }

    /** Clears the floor and whatever was built on it, then passes the test. */
    static void succeed(GameTestHelper helper, int up, int r) {
        BlockPos mid = helper.absolutePos(BlockPos.ZERO).above(up);
        for (BlockPos p : BlockPos.betweenClosed(mid.offset(-r - 14, -1, -r - 14), mid.offset(r + 14, 40, r + 14))) {
            if (!helper.getLevel().getBlockState(p).isAir()) helper.getLevel().setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
        }
        helper.succeed();
    }
}
