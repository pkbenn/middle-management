package com.middlemanagement.union;

import com.middlemanagement.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

/**
 * The goop pyramid from Dr. Pike's third email: a 5 by 5 floor of Goop Blocks, a 3 by 3 layer of Goop Blocks centered
 * on it, one Enriched Goop Block on top (the crown), and a redstone torch on each side of the crown.
 */
public final class Pyramid {
    private Pyramid() {}

    public static boolean complete(Level level, BlockPos crown) {
        if (!level.getBlockState(crown).is(ModBlocks.ENRICHED_GOOP_BLOCK.get())) return false;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (!level.getBlockState(crown.offset(dx, -1, dz)).is(ModBlocks.GOOP_BLOCK.get())) return false;
            }
        }
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (!level.getBlockState(crown.offset(dx, -2, dz)).is(ModBlocks.GOOP_BLOCK.get())) return false;
            }
        }
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (!level.getBlockState(crown.relative(d)).is(Blocks.REDSTONE_TORCH)) return false;
        }
        return true;
    }

    /** Builds one (for tests and the screenshot run). {@code crown} is where the Enriched Goop Block goes. */
    public static void build(Level level, BlockPos crown) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                level.setBlock(crown.offset(dx, -2, dz), ModBlocks.GOOP_BLOCK.get().defaultBlockState(), 3);
                if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) level.setBlock(crown.offset(dx, -1, dz), ModBlocks.GOOP_BLOCK.get().defaultBlockState(), 3);
            }
        }
        level.setBlock(crown, ModBlocks.ENRICHED_GOOP_BLOCK.get().defaultBlockState(), 3);
        for (Direction d : Direction.Plane.HORIZONTAL) level.setBlock(crown.relative(d), Blocks.REDSTONE_TORCH.defaultBlockState(), 3);
    }
}
