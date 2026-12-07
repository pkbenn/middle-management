package com.middlemanagement.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jetbrains.annotations.Nullable;

/**
 * Settles a tower into the land around it. The whole site is levelled to the tower's ground floor, and the ground
 * for {@link #APRON} blocks around it eases back to the natural height (a smooth S-curve, so hills slope down to the
 * plaza instead of ending in a cut). Dirt goes under filled ground and the original top block (grass, sand, snow,
 * end stone ...) goes back on top, so it looks like it was always there.
 * <p>
 * Runs during world generation, one chunk at a time, and for {@code /middlemanagement tower place}.
 */
public final class TerrainBlend {
    public static final int APRON = 16;
    /** In a live world, trees and plants standing on cut ground are cleared up to this far above it. */
    private static final int CLEAR_ABOVE = 32;

    private TerrainBlend() {}

    /**
     * @param limit only columns inside this box are touched (the chunk being generated), or null for all
     * @param worldgen true during world generation (no trees exist yet, and the WG heightmap is the one to read)
     */
    public static void apply(LevelAccessor level, BlockPos origin, @Nullable BoundingBox limit, boolean worldgen) {
        int ground = origin.getY() - 1;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = TowerLayout.SITE_MIN_X - APRON; x <= TowerLayout.SITE_MAX_X + APRON; x++) {
            for (int z = TowerLayout.SITE_MIN_Z - APRON; z <= TowerLayout.SITE_MAX_Z + APRON; z++) {
                int wx = origin.getX() + x, wz = origin.getZ() + z;
                if (limit != null && (wx < limit.minX() || wx > limit.maxX() || wz < limit.minZ() || wz > limit.maxZ())) continue;
                // The tower itself sets every block of its footprint.
                if (TowerLayout.inFootprint(x, z)) continue;
                int dx = Math.max(0, Math.max(TowerLayout.SITE_MIN_X - x, x - TowerLayout.SITE_MAX_X));
                int dz = Math.max(0, Math.max(TowerLayout.SITE_MIN_Z - z, z - TowerLayout.SITE_MAX_Z));
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > APRON) continue;
                column(level, pos, wx, wz, ground, d / APRON, worldgen);
            }
        }
    }

    /** Smoothstep: 0 at the site's edge, 1 at the apron's outer edge, flat at both ends. */
    static double weight(double t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }

    private static void column(LevelAccessor level, BlockPos.MutableBlockPos pos, int x, int z, int ground, double t, boolean worldgen) {
        int top = level.getHeight(worldgen ? Heightmap.Types.WORLD_SURFACE_WG : Heightmap.Types.WORLD_SURFACE, x, z) - 1;
        int surface = top;
        while (surface > level.getMinBuildHeight() && !isTerrain(level.getBlockState(pos.set(x, surface, z)))) {
            if (!level.getBlockState(pos).getFluidState().isEmpty()) return; // water or lava on top: leave it be
            surface--;
        }
        if (surface <= level.getMinBuildHeight() + 1) return; // nothing to stand on (End void)
        int target = (int) Math.round(ground + (surface - ground) * weight(t));
        if (target == surface) return;
        BlockState topBlock = level.getBlockState(pos.set(x, surface, z));
        BlockState below = level.getBlockState(pos.set(x, surface - 1, z));
        BlockState fill = isTerrain(below) && below.getFluidState().isEmpty() ? below : Blocks.DIRT.defaultBlockState();
        if (topBlock.is(Blocks.GRASS_BLOCK) || topBlock.is(Blocks.PODZOL) || topBlock.is(Blocks.MYCELIUM)) {
            fill = Blocks.DIRT.defaultBlockState();
        }
        if (target < surface) {
            int clearTo = worldgen ? surface : Math.max(top, surface) + CLEAR_ABOVE;
            for (int y = target + 1; y <= clearTo; y++) {
                pos.set(x, y, z);
                BlockState s = level.getBlockState(pos);
                if (s.isAir()) {
                    if (y > top) break;
                    continue;
                }
                if (y > surface && !clearable(s)) continue;
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            level.setBlock(pos.set(x, target, z), topBlock, Block.UPDATE_CLIENTS);
        } else {
            level.setBlock(pos.set(x, surface, z), fill, Block.UPDATE_CLIENTS);
            for (int y = surface + 1; y < target; y++) level.setBlock(pos.set(x, y, z), fill, Block.UPDATE_CLIENTS);
            level.setBlock(pos.set(x, target, z), topBlock, Block.UPDATE_CLIENTS);
            BlockState above = level.getBlockState(pos.set(x, target + 1, z));
            if (!above.isAir() && clearable(above)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** Ground worth standing on: solid, and not part of a tree. */
    private static boolean isTerrain(BlockState s) {
        return s.isSolid() && !s.is(BlockTags.LOGS) && !s.is(BlockTags.LEAVES) && s.getFluidState().isEmpty()
                && !s.is(Blocks.SNOW) && !s.is(BlockTags.REPLACEABLE);
    }

    /** What may be cleared off cut ground in a live world: trees, plants, snow. Never someone's build. */
    private static boolean clearable(BlockState s) {
        return s.is(BlockTags.LOGS) || s.is(BlockTags.LEAVES) || s.is(BlockTags.REPLACEABLE) || s.is(Blocks.SNOW)
                || s.is(BlockTags.FLOWERS) || s.is(BlockTags.SAPLINGS) || s.canBeReplaced() || s.is(Blocks.VINE)
                || s.is(Blocks.BAMBOO) || s.is(Blocks.SUGAR_CANE) || s.is(Blocks.CACTUS) || s.is(Blocks.MOSS_CARPET);
    }
}
