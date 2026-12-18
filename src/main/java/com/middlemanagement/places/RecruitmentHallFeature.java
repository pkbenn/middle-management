package com.middlemanagement.places;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * A Recruitment Hall at Home: a long concrete hall where the war's volunteers signed up. Rows of desks facing an old
 * enlistment terminal at the far end, red banners on the walls, a filing chest. The roof has partly come in.
 * 15 long (x) by 11 wide (z), front door on the south side, terminal at the north end.
 */
public class RecruitmentHallFeature extends Feature<NoneFeatureConfiguration> {
    public static final int LENGTH = 11, WIDTH = 15, HEIGHT = 6;

    public RecruitmentHallFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        BlockPos o = ctx.origin();
        if (HomeLandmarks.nearBreach(level.getSeed(), o)) return false;   // the bowl is dug out from under them
        int y = HomeLandmarks.height(level, true, o.getX() + WIDTH / 2, o.getZ() + LENGTH / 2);
        if (y <= level.getSeaLevel() || !level.getFluidState(new BlockPos(o.getX() + WIDTH / 2, y, o.getZ() + LENGTH / 2)).isEmpty()) return false;
        for (int[] c : new int[][] {{0, 0}, {WIDTH - 1, 0}, {0, LENGTH - 1}, {WIDTH - 1, LENGTH - 1}}) {   // only on fairly level ground
            if (Math.abs(HomeLandmarks.height(level, true, o.getX() + c[0], o.getZ() + c[1]) - y) > 3) return false;
        }
        build(level, new BlockPos(o.getX(), y, o.getZ()), ctx.random());
        return true;
    }

    /** Builds the hall with its floor at {@code base} (north-west corner). Returns the terminal's position. */
    public static BlockPos build(WorldGenLevel level, BlockPos base, RandomSource r) {
        BlockState wall = Blocks.GRAY_CONCRETE.defaultBlockState(), trim = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
        for (int x = 0; x < WIDTH; x++) {
            for (int z = 0; z < LENGTH; z++) {
                for (int d = 1; d <= 10; d++) {
                    BlockPos p = base.offset(x, -d, z);
                    if (level.getBlockState(p).isSolid()) break;
                    set(level, p, Blocks.TUFF.defaultBlockState());
                }
                set(level, base.offset(x, -1, z), (x + z) % 2 == 0 ? Blocks.POLISHED_TUFF.defaultBlockState() : Blocks.TUFF_BRICKS.defaultBlockState());
                boolean edge = x == 0 || z == 0 || x == WIDTH - 1 || z == LENGTH - 1;
                for (int h = 0; h < HEIGHT; h++) {
                    BlockState s = Blocks.AIR.defaultBlockState();
                    if (edge) {
                        s = h == HEIGHT - 1 ? trim : wall;
                        int along = (x == 0 || x == WIDTH - 1) ? z : x;
                        boolean corner = (x == 0 || x == WIDTH - 1) && (z == 0 || z == LENGTH - 1);
                        if (!corner && h >= 2 && h <= 3 && along % 3 == 1) {
                            s = r.nextInt(3) == 0 ? Blocks.GRAY_STAINED_GLASS_PANE.defaultBlockState() : Blocks.AIR.defaultBlockState();
                        }
                    }
                    set(level, base.offset(x, h, z), s);
                }
                if (r.nextInt(6) != 0) set(level, base.offset(x, HEIGHT, z), Blocks.SMOOTH_STONE_SLAB.defaultBlockState().setValue(net.minecraft.world.level.block.SlabBlock.TYPE, SlabType.BOTTOM));
            }
        }
        // The door, south side middle.
        for (int h = 0; h < 3; h++) for (int dx = -1; dx <= 1; dx++) set(level, base.offset(WIDTH / 2 + dx, h, LENGTH - 1), Blocks.AIR.defaultBlockState());
        // Desks in rows facing north: a slab desk, a stair chair behind it.
        for (int row = 0; row < 3; row++) {
            int z = 4 + row * 2;
            for (int x = 2; x < WIDTH - 2; x++) {
                if (x == WIDTH / 2) continue;       // the aisle
                set(level, base.offset(x, 0, z), Blocks.SPRUCE_SLAB.defaultBlockState().setValue(net.minecraft.world.level.block.SlabBlock.TYPE, SlabType.TOP));
                if (r.nextInt(4) != 0) {
                    set(level, base.offset(x, 0, z + 1), Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH));
                }
                if (r.nextInt(5) == 0) set(level, base.offset(x, 1, z), Blocks.CANDLE.defaultBlockState());
            }
        }
        // The terminal on a low stage at the north end, facing the room.
        for (int dx = -2; dx <= 2; dx++) set(level, base.offset(WIDTH / 2 + dx, 0, 1), Blocks.POLISHED_DEEPSLATE.defaultBlockState());
        BlockPos terminal = base.offset(WIDTH / 2, 1, 1);
        set(level, terminal, Places.ENLISTMENT_TERMINAL.get().defaultBlockState().setValue(EnlistmentTerminalBlock.FACING, Direction.SOUTH));
        // Red banners on the north wall either side of the stage.
        for (int dx : new int[] {-4, 4}) {
            set(level, base.offset(WIDTH / 2 + dx, 3, 1), Blocks.RED_WALL_BANNER.defaultBlockState().setValue(WallBannerBlock.FACING, Direction.SOUTH));
        }
        BlockPos chest = base.offset(1, 0, 1);
        set(level, chest, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH));
        RandomizableContainer.setBlockEntityLootTable(level, r, chest, Places.HOME_HALL);
        set(level, base.offset(WIDTH - 2, 0, 1), Blocks.LANTERN.defaultBlockState());
        return terminal;
    }

    private static void set(WorldGenLevel level, BlockPos p, BlockState s) {
        level.setBlock(p, s, 2);
    }
}
