package com.middlemanagement.places;

import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.registry.ModEntities;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * A Mother Pool in the Goop Wilds: a wide, shallow lake of enriched goop with a husk shore and goop grass around it,
 * living goop sitting at the edge like cattle at a trough. Fill a bucket from it carefully: see {@link MotherPool}.
 */
public class MotherPoolFeature extends Feature<NoneFeatureConfiguration> {
    public static final int RADIUS = 11, SHORE = 3;

    public MotherPoolFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        BlockPos o = ctx.origin();
        int y = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, o.getX(), o.getZ());
        if (y <= level.getSeaLevel() + 1 || !level.getFluidState(new BlockPos(o.getX(), y, o.getZ())).isEmpty()) return false;
        build(level, new BlockPos(o.getX(), y, o.getZ()), ctx.random(), true);
        return true;
    }

    /** {@code centre} is the ground in the middle; the goop's surface sits one below it. */
    public static void build(WorldGenLevel level, BlockPos centre, RandomSource r, boolean goop) {
        int surface = centre.getY() - 1;
        double wob = r.nextDouble() * 6;
        for (int dx = -RADIUS - SHORE; dx <= RADIUS + SHORE; dx++) {
            for (int dz = -RADIUS - SHORE; dz <= RADIUS + SHORE; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz) + 1.4 * Math.sin(Math.atan2(dz, dx) * 5 + wob);
                if (d > RADIUS + SHORE) continue;
                int x = centre.getX() + dx, z = centre.getZ() + dz;
                if (d <= RADIUS) {
                    int depth = 1 + (int) Math.round(3 * (1 - d / RADIUS));
                    for (int y = surface + 1; y <= surface + 8; y++) level.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 2);
                    for (int k = 0; k < depth; k++) level.setBlock(new BlockPos(x, surface - k, z), ModBlocks.LIQUID_ENRICHED_GOOP.get().defaultBlockState(), 2);
                    level.setBlock(new BlockPos(x, surface - depth, z), ModBlocks.GOOP_HUSK.get().defaultBlockState(), 2);
                    for (int k = depth + 1; k < depth + 3; k++) {    // seal the bottom and sides so nothing drains
                        level.setBlock(new BlockPos(x, surface - k, z), Blocks.TUFF.defaultBlockState(), 2);
                    }
                } else {
                    int top = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
                    for (int y = surface + 1; y < top; y++) level.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 2);
                    for (int y = surface - 3; y < surface; y++) {
                        level.setBlock(new BlockPos(x, y, z), Blocks.TUFF.defaultBlockState(), 2);
                    }
                    level.setBlock(new BlockPos(x, surface, z), (d < RADIUS + 1.5 ? ModBlocks.GOOP_HUSK : ModBlocks.GOOP_GRASS).get().defaultBlockState(), 2);
                }
            }
        }
        if (!goop) return;
        for (int n = 0; n < 4; n++) {
            Mob m = ModEntities.LIVING_GOOP.get().create(level.getLevel());
            if (m == null) continue;
            double a = r.nextDouble() * Math.PI * 2;
            int x = centre.getX() + (int) Math.round(Math.cos(a) * (RADIUS + 2)), z = centre.getZ() + (int) Math.round(Math.sin(a) * (RADIUS + 2));
            m.moveTo(x + 0.5, surface + 1, z + 0.5, r.nextFloat() * 360, 0);
            m.setPersistenceRequired();
            level.addFreshEntity(m);
        }
    }
}
