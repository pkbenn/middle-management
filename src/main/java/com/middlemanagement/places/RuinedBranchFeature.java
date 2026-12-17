package com.middlemanagement.places;

import com.middlemanagement.registry.ModBlocks;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * A ruined company branch at Home: an 11 x 11 concrete shell, four to nine floors, windows blown out, the top floors
 * half gone. Under the lobby, down a ladder, a vault lined with Company Alloy: the branch's chest, its records, and
 * the Last Shareholder still standing guard.
 */
public class RuinedBranchFeature extends Feature<NoneFeatureConfiguration> {
    public static final int SIZE = 11, FLOOR_HEIGHT = 5;

    public RuinedBranchFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        BlockPos o = ctx.origin();
        if (HomeLandmarks.nearBreach(level.getSeed(), o)) return false;   // the bowl is dug out from under them
        int y = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, o.getX() + SIZE / 2, o.getZ() + SIZE / 2);
        if (y <= level.getSeaLevel() || !level.getFluidState(new BlockPos(o.getX() + SIZE / 2, y, o.getZ() + SIZE / 2)).isEmpty()) return false;
        build(level, new BlockPos(o.getX(), y, o.getZ()), ctx.random(), true);
        return true;
    }

    /** Builds a branch with its lobby floor at {@code base} (its north-west corner). */
    public static void build(WorldGenLevel level, BlockPos base, RandomSource r, boolean guard) {
        BlockState wall = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState(), slab = Blocks.GRAY_CONCRETE.defaultBlockState();
        BlockState glass = Blocks.GRAY_STAINED_GLASS.defaultBlockState();
        int floors = 4 + r.nextInt(6);
        // Footings down to the ground so nothing floats.
        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                for (int d = 1; d <= 12; d++) {
                    BlockPos p = base.offset(x, -d, z);
                    if (level.getBlockState(p).isSolid() && level.getFluidState(p).isEmpty()) break;
                    level.setBlock(p, Blocks.TUFF.defaultBlockState(), 2);
                }
            }
        }
        for (int f = 0; f < floors; f++) {
            int by = base.getY() + f * FLOOR_HEIGHT;
            double decay = 0.04 + f * 0.05, top = f == floors - 1 ? 0.5 : 0;
            for (int x = 0; x < SIZE; x++) {
                for (int z = 0; z < SIZE; z++) {
                    if (f == 0 || r.nextDouble() > decay + top) set(level, base.getX() + x, by, base.getZ() + z, slab);
                    boolean edge = x == 0 || z == 0 || x == SIZE - 1 || z == SIZE - 1;
                    boolean corner = (x == 0 || x == SIZE - 1) && (z == 0 || z == SIZE - 1);
                    for (int h = 1; h < FLOOR_HEIGHT; h++) {
                        BlockState s = Blocks.AIR.defaultBlockState();
                        if (edge) {
                            int along = (x == 0 || x == SIZE - 1) ? z : x;
                            boolean window = !corner && (h == 2 || h == 3) && along % 3 != 0;
                            s = window ? (r.nextInt(4) == 0 ? glass : Blocks.AIR.defaultBlockState()) : wall;
                            if (!corner && r.nextDouble() < decay + top) s = Blocks.AIR.defaultBlockState();
                        } else if (f > 0 && x == SIZE / 2 && z != SIZE / 2 && (f % 2 == 1) && r.nextDouble() > decay) {
                            s = Places.WALLPAPER.get().defaultBlockState();     // the old open-plan offices, still papered
                        }
                        if (f == 0 && z == 0 && x == SIZE / 2 && h <= 2) s = Blocks.AIR.defaultBlockState();   // the front door
                        set(level, base.getX() + x, by + h, base.getZ() + z, s);
                    }
                }
            }
        }
        vault(level, base, r, guard);
    }

    private static void vault(WorldGenLevel level, BlockPos base, RandomSource r, boolean guard) {
        BlockState alloy = ModBlocks.COMPANY_ALLOY_BLOCK.get().defaultBlockState();
        int y0 = base.getY() - 7;
        for (int x = 1; x <= 9; x++) {
            for (int z = 1; z <= 9; z++) {
                for (int y = y0; y < base.getY(); y++) {
                    boolean shell = x == 1 || x == 9 || z == 1 || z == 9 || y == y0 || y == base.getY() - 1;
                    set(level, base.getX() + x, y, base.getZ() + z, shell ? alloy : Blocks.AIR.defaultBlockState());
                }
            }
        }
        // Ladder down the north wall from the lobby floor.
        BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH);
        for (int y = y0 + 1; y <= base.getY(); y++) set(level, base.getX() + 5, y, base.getZ() + 2, ladder);
        set(level, base.getX() + 5, base.getY() - 2, base.getZ() + 6, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        chest(level, base.offset(5, y0 + 1 - base.getY(), 8), r, Places.HOME_VAULT);
        chest(level, base.offset(3, y0 + 1 - base.getY(), 8), r, Places.HOME_ARCHIVE);
        if (!guard) return;
        LastShareholderEntity boss = Places.LAST_SHAREHOLDER.get().create(level.getLevel());
        if (boss == null) return;
        boss.moveTo(base.getX() + 5.5, y0 + 1, base.getZ() + 5.5, 180, 0);
        level.addFreshEntity(boss);
    }

    private static void chest(WorldGenLevel level, BlockPos at, RandomSource r, net.minecraft.resources.ResourceKey<net.minecraft.world.level.storage.loot.LootTable> loot) {
        level.setBlock(at, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH), 2);
        RandomizableContainer.setBlockEntityLootTable(level, r, at, loot);
    }

    private static void set(WorldGenLevel level, int x, int y, int z, BlockState s) {
        level.setBlock(new BlockPos(x, y, z), s, 2);
    }
}
