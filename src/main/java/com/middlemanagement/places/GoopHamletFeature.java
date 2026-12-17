package com.middlemanagement.places;

import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.registry.ModEntities;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * A hamlet at Home that the goop took quietly. A bell on a post in the middle, four or five small houses around it with
 * the beds still made, a dead field, gravel paths, goop grass coming up through everything, and the villagers still
 * there, gone white, keeping to their routines. Everything stays within 14 blocks of the origin, so it fits the
 * 3 x 3 chunks a feature may write to.
 */
public class GoopHamletFeature extends Feature<NoneFeatureConfiguration> {
    public static final int RADIUS = 14, HOUSE = 5;

    public GoopHamletFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        BlockPos o = ctx.origin();
        if (HomeLandmarks.nearBreach(level.getSeed(), o)) return false;   // the bowl is dug out from under them
        int y = HomeLandmarks.height(level, true, o.getX(), o.getZ());
        if (y <= level.getSeaLevel() + 1 || !level.getFluidState(new BlockPos(o.getX(), y, o.getZ())).isEmpty()) return false;
        // Too steep for a village: the corners must sit within 4 blocks of the middle.
        for (int[] c : new int[][] {{-10, -10}, {10, -10}, {-10, 10}, {10, 10}}) {
            if (Math.abs(HomeLandmarks.height(level, true, o.getX() + c[0], o.getZ() + c[1]) - y) > 4) return false;
        }
        build(level, new BlockPos(o.getX(), y, o.getZ()), ctx.random(), true);
        return true;
    }

    /** Builds a hamlet around {@code centre} (ground level, the bell's post stands on it). */
    public static void build(WorldGenLevel level, BlockPos centre, RandomSource r, boolean people) {
        // The square: gravel, a cobbled post, the bell hanging from nothing in particular.
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) ground(level, centre.offset(dx, -1, dz), Blocks.GRAVEL.defaultBlockState());   // the ground itself: gravel level with it would pull the post into a wall and drop the bell
        }
        set(level, centre, Blocks.COBBLED_DEEPSLATE_WALL.defaultBlockState());
        set(level, centre.above(), Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.FLOOR)
                .setValue(BellBlock.FACING, Direction.NORTH));
        // Houses on a ring, doors to the square. One slot is the field instead.
        int houses = 4 + r.nextInt(2), field = r.nextInt(houses + 1);
        boolean chestPlaced = false;
        for (int i = 0; i <= houses; i++) {
            double a = (i + r.nextDouble() * 0.3) * Math.PI * 2 / (houses + 1);
            int hx = (int) Math.round(Math.cos(a) * 9), hz = (int) Math.round(Math.sin(a) * 9);
            BlockPos at = surface(level, centre.offset(hx, 0, hz));
            path(level, centre, at);
            if (i == field) {
                deadField(level, at, r);
            } else {
                house(level, at, Direction.getNearest(centre.getX() - at.getX(), 0, centre.getZ() - at.getZ()), r, !chestPlaced);
                chestPlaced = true;
            }
        }
        // Goop grass coming up through the paths and yards.
        for (int n = 0; n < 40; n++) {
            BlockPos p = surface(level, centre.offset(r.nextInt(2 * RADIUS + 1) - RADIUS, 0, r.nextInt(2 * RADIUS + 1) - RADIUS)).below();
            BlockState s = level.getBlockState(p);
            if (s.is(Blocks.GRAVEL) || s.is(Blocks.LIGHT_GRAY_CONCRETE_POWDER) || s.is(Blocks.GRAY_CONCRETE_POWDER) || s.is(Blocks.COARSE_DIRT)) {
                set(level, p, ModBlocks.GOOP_GRASS.get().defaultBlockState());
            }
        }
        if (!people) return;
        int folk = 3 + r.nextInt(3);
        for (int n = 0; n < folk; n++) spawn(level, Places.GOOP_VILLAGER.get().create(level.getLevel()), centre, r);
        for (int n = 0; n < 2; n++) spawn(level, ModEntities.LIVING_GOOP.get().create(level.getLevel()), centre, r);
    }

    private static void spawn(WorldGenLevel level, Mob mob, BlockPos centre, RandomSource r) {
        if (mob == null) return;
        BlockPos p = surface(level, centre.offset(r.nextInt(9) - 4, 0, r.nextInt(9) - 4));
        if (p.equals(centre.above()) || p.equals(centre)) p = surface(level, centre.offset(3, 0, 0));
        mob.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, r.nextFloat() * 360, 0);
        mob.setPersistenceRequired();
        level.addFreshEntity(mob);
    }

    /** A five-by-five cottage: tuff brick sill, stripped spruce walls, a slab roof falling in, door facing the square. */
    private static void house(WorldGenLevel level, BlockPos floor, Direction door, RandomSource r, boolean chest) {
        BlockState sill = Blocks.TUFF_BRICKS.defaultBlockState(), wall = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState();
        BlockState roof = Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(net.minecraft.world.level.block.SlabBlock.TYPE, SlabType.BOTTOM);
        int half = HOUSE / 2;
        for (int dx = -half; dx <= half; dx++) {
            for (int dz = -half; dz <= half; dz++) {
                ground(level, floor.offset(dx, -1, dz), Blocks.TUFF_BRICKS.defaultBlockState());
                boolean edge = Math.abs(dx) == half || Math.abs(dz) == half;
                for (int h = 0; h < 4; h++) {
                    BlockState s = Blocks.AIR.defaultBlockState();
                    if (edge) s = h == 0 ? sill : (h == 2 && (dx == 0 || dz == 0) ? Blocks.AIR.defaultBlockState() : wall);
                    if (edge && h == 3) s = r.nextInt(5) == 0 ? Blocks.AIR.defaultBlockState() : wall;
                    set(level, floor.offset(dx, h, dz), s);
                }
                if (r.nextInt(4) != 0) set(level, floor.offset(dx, 4, dz), roof);
            }
        }
        // The door, on the side that faces the square.
        BlockPos gap = floor.relative(door, half);
        set(level, gap.above(), Blocks.AIR.defaultBlockState());
        set(level, gap.above(2), Blocks.AIR.defaultBlockState());
        set(level, gap, Blocks.AIR.defaultBlockState());
        // Inside: a made bed, a table with a candle that hasn't been lit in years.
        Direction bedFacing = Direction.EAST;
        BlockPos foot = floor.offset(-1, 0, 1), head = foot.relative(bedFacing);
        set(level, foot, Blocks.WHITE_BED.defaultBlockState().setValue(BedBlock.FACING, bedFacing).setValue(BedBlock.PART, BedPart.FOOT));
        set(level, head, Blocks.WHITE_BED.defaultBlockState().setValue(BedBlock.FACING, bedFacing).setValue(BedBlock.PART, BedPart.HEAD));
        set(level, floor.offset(1, 0, -1), Blocks.SPRUCE_FENCE.defaultBlockState());
        set(level, floor.offset(1, 1, -1), Blocks.SPRUCE_PRESSURE_PLATE.defaultBlockState());
        set(level, floor.offset(1, 2, -1), Blocks.AIR.defaultBlockState());
        set(level, floor.offset(-1, 0, -1), Blocks.CANDLE.defaultBlockState());
        if (chest) {
            BlockPos c = floor.offset(1, 0, 1);
            set(level, c, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.WEST));
            RandomizableContainer.setBlockEntityLootTable(level, RandomSource.create(r.nextLong()), c, Places.HOME_HAMLET);
        }
    }

    /**
     * The field: pale wheat on farmland around a channel of liquid goop (it waters nothing; it's what they have), a
     * fence that gave up, and the harvest stacked where the hay bales used to go: goop blocks, and enriched goop for
     * a good year.
     */
    private static void deadField(WorldGenLevel level, BlockPos at, RandomSource r) {
        BlockPos ground = HomeLandmarks.surface(level, at.getX(), at.getZ()).below();
        int y = ground.getY();
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                BlockPos p = new BlockPos(at.getX() + dx, y, at.getZ() + dz);
                boolean rim = Math.abs(dx) == 3 || Math.abs(dz) == 3;
                for (int h = 1; h <= 3; h++) set(level, p.above(h), Blocks.AIR.defaultBlockState());
                if (rim) {
                    ground(level, p, Blocks.COARSE_DIRT.defaultBlockState());
                    if (r.nextInt(3) != 0) set(level, p.above(), Blocks.SPRUCE_FENCE.defaultBlockState());
                } else if (dx == 0) {
                    ground(level, p, ModBlocks.LIQUID_GOOP.get().defaultBlockState());
                } else {
                    ground(level, p, Blocks.FARMLAND.defaultBlockState().setValue(net.minecraft.world.level.block.FarmBlock.MOISTURE, 7));
                    set(level, p.above(), Places.PALE_CROP.get().defaultBlockState().setValue(PaleCropBlock.AGE, 3 + r.nextInt(5)));
                }
            }
        }
        // The harvest, stacked by the gate.
        for (int i = 0; i < 3; i++) {
            BlockPos p = HomeLandmarks.surface(level, at.getX() + 4, at.getZ() - 1 + i);
            set(level, p, (r.nextInt(3) == 0 ? ModBlocks.ENRICHED_GOOP_BLOCK : ModBlocks.GOOP_BLOCK).get().defaultBlockState());
            if (r.nextBoolean()) set(level, p.above(), ModBlocks.GOOP_BLOCK.get().defaultBlockState());
        }
    }

    private static void path(WorldGenLevel level, BlockPos from, BlockPos to) {
        int steps = Math.max(Math.abs(to.getX() - from.getX()), Math.abs(to.getZ() - from.getZ()));
        for (int i = 2; i < steps - 2; i++) {
            int x = from.getX() + (to.getX() - from.getX()) * i / steps, z = from.getZ() + (to.getZ() - from.getZ()) * i / steps;
            BlockPos p = surface(level, new BlockPos(x, 0, z)).below();
            if (level.getBlockState(p).is(Blocks.LIGHT_GRAY_CONCRETE_POWDER) || level.getBlockState(p).is(Blocks.GRAY_CONCRETE_POWDER)) {
                set(level, p, Blocks.GRAVEL.defaultBlockState());
            }
        }
    }

    /** The first free block above the ground at x, z. */
    private static BlockPos surface(WorldGenLevel level, BlockPos p) {
        return new BlockPos(p.getX(), HomeLandmarks.height(level, false, p.getX(), p.getZ()), p.getZ());
    }

    /** Sets a ground block and fills any gap under it, so nothing floats. */
    private static void ground(WorldGenLevel level, BlockPos p, BlockState s) {
        set(level, p, s);
        for (int d = 1; d <= 6; d++) {
            BlockPos q = p.below(d);
            if (level.getBlockState(q).isSolid()) break;
            set(level, q, Blocks.TUFF.defaultBlockState());
        }
    }

    private static void set(WorldGenLevel level, BlockPos p, BlockState s) {
        level.setBlock(p, s, 2);
    }
}
