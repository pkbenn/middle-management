package com.middlemanagement.town;

import com.middlemanagement.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Round 20: the buildings the company's crews put up in villages, drawn in code so they work in any village from any
 * mod. Each is a fixed list of block placements worked out from where it stands, which way its front faces and which
 * wood it uses, so a half-finished building picks up exactly where it stopped after a restart.
 *
 * <p>Local coordinates: x runs along the front (0 at one corner), z runs back from the front, y = 0 is the first block
 * above the ground. "Fill" placements only go into air or plants, to prop a building up where the ground dips.
 */
public final class Builds {
    private Builds() {}

    /** One block to place. {@code fill} ones only replace air, plants and the like. */
    public record Place(BlockPos pos, BlockState state, boolean fill) {}

    /** Where a building goes: its front-left corner at floor height, and the way its front faces. */
    public record Site(BlockPos origin, Direction facing) {}

    /** A building kind's footprint (width along the front, depth) and how much room it needs above the floor. */
    public record Size(int w, int d, int h) {}

    public static final String STALL = "stall", MARKET = "market", HALL = "hall", HOUSE = "house", LAMP = "lamp", GARDEN = "garden", WELL = "well",
            WATCHTOWER = "watchtower";

    /** What the crews build after the market, in order, round and round. Houses bring beds (so more villagers) and jobs. */
    public static final List<String> GROWTH = List.of(HOUSE, LAMP, HOUSE, GARDEN, WATCHTOWER, HOUSE, WELL, HOUSE, LAMP, HOUSE, GARDEN);

    public static Size size(String kind) {
        return switch (kind) {
            case STALL -> new Size(3, 3, 3);
            case MARKET -> new Size(13, 11, 4);
            case HALL -> new Size(9, 7, 4);
            case HOUSE -> new Size(7, 7, 7);
            case GARDEN -> new Size(7, 7, 2);
            case WELL -> new Size(5, 5, 4);
            case WATCHTOWER -> new Size(5, 5, 12);
            default -> new Size(3, 3, 4);   // lamp
        };
    }

    // ------------------------------------------------------------------ palette

    /** Wood for a village, from its biome's name, so it fits most villages from most mods. */
    public static String palette(ServerLevel level, BlockPos bell) {
        Holder<Biome> biome = level.getBiome(bell);
        String name = biome.unwrapKey().map(k -> k.location().getPath()).orElse("");
        if (name.contains("desert") || name.contains("badlands") || name.contains("dune")) return "sandstone";
        if (name.contains("savanna") || name.contains("shrubland")) return "acacia";
        if (name.contains("jungle") || name.contains("rainforest")) return "jungle";
        if (name.contains("cherry")) return "cherry";
        if (name.contains("dark_forest")) return "dark_oak";
        if (name.contains("birch")) return "birch";
        if (name.contains("taiga") || name.contains("snow") || name.contains("frozen") || name.contains("grove")
                || name.contains("ice") || name.contains("tundra") || name.contains("spruce")) return "spruce";
        return "oak";
    }

    private static Block block(String id, Block fallback) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.withDefaultNamespace(id)).orElse(fallback);
    }

    private static String wood(String palette) {
        return palette.equals("sandstone") ? "birch" : palette;
    }

    static Block planks(String p) {
        return p.equals("sandstone") ? Blocks.SMOOTH_SANDSTONE : block(p + "_planks", Blocks.OAK_PLANKS);
    }

    static Block log(String p) {
        return p.equals("sandstone") ? Blocks.CUT_SANDSTONE : block(p + "_log", Blocks.OAK_LOG);
    }

    static Block stairs(String p) {
        return p.equals("sandstone") ? Blocks.SANDSTONE_STAIRS : block(p + "_stairs", Blocks.OAK_STAIRS);
    }

    static Block slab(String p) {
        return p.equals("sandstone") ? Blocks.SANDSTONE_SLAB : block(p + "_slab", Blocks.OAK_SLAB);
    }

    static Block door(String p) {
        return block(wood(p) + "_door", Blocks.OAK_DOOR);
    }

    static Block fence(String p) {
        return block(wood(p) + "_fence", Blocks.OAK_FENCE);
    }

    static Block base(String p) {
        return p.equals("sandstone") ? Blocks.SANDSTONE : Blocks.COBBLESTONE;
    }

    // ------------------------------------------------------------------ sites

    /**
     * A spot for a {@code kind} near the bell: ground no more than a block up or down across the footprint, solid, dry,
     * no village path under it, and nothing but air or plants in the space it needs (plus a one-block gap all round).
     * The front faces the bell. Null if nowhere fit in this many tries.
     */
    @Nullable
    public static Site findSite(ServerLevel level, BlockPos bell, String kind, int minR, int maxR, RandomSource random, int tries) {
        Size s = size(kind);
        for (int i = 0; i < tries; i++) {
            double a = random.nextDouble() * Math.PI * 2;
            int r = minR + random.nextInt(Math.max(1, maxR - minR + 1));
            int cx = bell.getX() + (int) Math.round(Math.cos(a) * r);
            int cz = bell.getZ() + (int) Math.round(Math.sin(a) * r);
            Direction facing = Math.abs(bell.getX() - cx) >= Math.abs(bell.getZ() - cz)
                    ? (bell.getX() > cx ? Direction.EAST : Direction.WEST)
                    : (bell.getZ() > cz ? Direction.SOUTH : Direction.NORTH);
            Direction right = facing.getClockWise(), back = facing.getOpposite();
            // Center the footprint on (cx, cz).
            BlockPos corner = new BlockPos(cx, 0, cz).relative(right, -(s.w() / 2)).relative(back, -(s.d() / 2));
            Site site = check(level, bell, corner, facing, s);
            if (site != null) return site;
        }
        return null;
    }

    @Nullable
    static Site check(ServerLevel level, BlockPos bell, BlockPos corner, Direction facing, Size s) {
        Direction right = facing.getClockWise(), back = facing.getOpposite();
        int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        for (int x = -1; x <= s.w(); x++) {
            for (int z = -1; z <= s.d(); z++) {
                BlockPos col = corner.relative(right, x).relative(back, z);
                if (!level.isLoaded(col)) return null;
                int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, col.getX(), col.getZ());
                boolean inside = x >= 0 && x < s.w() && z >= 0 && z < s.d();
                BlockPos ground = new BlockPos(col.getX(), h - 1, col.getZ());
                BlockState g = level.getBlockState(ground);
                if (inside) {
                    if (!g.isFaceSturdy(level, ground, Direction.UP) || !level.getFluidState(ground).isEmpty()) return null;
                    if (g.is(Blocks.DIRT_PATH) || g.is(Blocks.FARMLAND) || g.is(Blocks.BELL) || g.is(ModBlocks.GOOP_GRASS.get())) return null;
                    lo = Math.min(lo, h);
                    hi = Math.max(hi, h);
                    if (hi - lo > 1) return null;
                }
                if (Math.abs(h - bell.getY()) > 6) return null;
            }
        }
        int y0 = hi;
        for (int x = -1; x <= s.w(); x++) {
            for (int z = -1; z <= s.d(); z++) {
                BlockPos col = corner.relative(right, x).relative(back, z);
                for (int y = 0; y < s.h(); y++) {
                    BlockPos p = new BlockPos(col.getX(), y0 + y, col.getZ());
                    BlockState st = level.getBlockState(p);
                    if (!st.canBeReplaced() || !level.getFluidState(p).isEmpty()) return null;
                }
            }
        }
        return new Site(new BlockPos(corner.getX(), y0, corner.getZ()), facing);
    }

    // ------------------------------------------------------------------ plans

    /** Every block {@code kind} places, in the order the crew puts them down. */
    public static List<Place> plan(String kind, BlockPos origin, Direction facing, String palette, long seed) {
        Plan p = new Plan(origin, facing, palette);
        switch (kind) {
            case STALL -> stall(p, seed);
            case MARKET -> square(p, seed);
            case HALL -> market(p);
            case HOUSE -> house(p, seed);
            case GARDEN -> garden(p, seed);
            case WELL -> well(p);
            case WATCHTOWER -> watchtower(p);
            default -> lamp(p);
        }
        return p.out;
    }

    /** Collects placements in local coordinates. */
    static final class Plan {
        final BlockPos origin;
        final Direction front, back, right, left;
        final String pal;
        final List<Place> out = new ArrayList<>();

        Plan(BlockPos origin, Direction facing, String pal) {
            this.origin = origin;
            this.front = facing;
            this.back = facing.getOpposite();
            this.right = facing.getClockWise();
            this.left = facing.getCounterClockWise();
            this.pal = pal;
        }

        BlockPos at(int x, int y, int z) {
            return origin.relative(right, x).relative(back, z).above(y);
        }

        void set(int x, int y, int z, BlockState s) {
            out.add(new Place(at(x, y, z), s, false));
        }

        void set(int x, int y, int z, Block b) {
            set(x, y, z, b.defaultBlockState());
        }

        void fill(int x, int y, int z, Block b) {
            out.add(new Place(at(x, y, z), b.defaultBlockState(), true));
        }

        void air(int x, int y, int z) {
            set(x, y, z, Blocks.AIR);
        }

        /** Props up every column of a w x d footprint {@code depth} blocks down, deepest first, where the ground dips. */
        void foundation(int w, int d, int depth, Block b) {
            for (int y = -depth; y < 0; y++) {
                for (int x = 0; x < w; x++) for (int z = 0; z < d; z++) fill(x, y, z, b);
            }
        }

        BlockState facingState(Block b, Direction d) {
            BlockState s = b.defaultBlockState();
            if (s.hasProperty(HorizontalDirectionalBlock.FACING)) return s.setValue(HorizontalDirectionalBlock.FACING, d);
            // Other mods' machines often have their own "facing" property.
            for (var prop : s.getProperties()) {
                if (prop.getName().equals("facing") && prop instanceof net.minecraft.world.level.block.state.properties.DirectionProperty dp
                        && dp.getPossibleValues().contains(d)) {
                    return s.setValue(dp, d);
                }
            }
            return s;
        }
    }

    private static final Block[] AWNINGS = {Blocks.RED_WOOL, Blocks.YELLOW_WOOL, Blocks.LIME_WOOL, Blocks.ORANGE_WOOL,
            Blocks.LIGHT_BLUE_WOOL, Blocks.MAGENTA_WOOL, Blocks.GREEN_WOOL, Blocks.BLUE_WOOL};

    /** A market stall: a counter (the stallkeeper's job site) under a striped awning on four posts. */
    static void stall(Plan p, long seed) {
        Block stripe = AWNINGS[(int) Math.floorMod(seed, (long) AWNINGS.length)];
        Block fence = fence(p.pal);
        p.foundation(3, 3, 1, Blocks.COBBLESTONE);
        for (int y = 0; y <= 2; y++) for (int x = 0; x < 3; x++) for (int z = 0; z < 3; z++) p.air(x, y, z);
        for (int x : new int[]{0, 2}) {
            for (int z : new int[]{0, 2}) {
                p.set(x, 0, z, fence);
                p.set(x, 1, z, fence);
            }
        }
        p.set(1, 0, 0, p.facingState(ModBlocks.MARKET_COUNTER.get(), p.front));
        p.set(0, 0, 1, p.facingState(ModBlocks.NOTICE_BOARD.get(), p.left));    // round 21: the village's requests
        Block chamber = MarketProfessions.chamber();
        if (chamber != null) p.set(2, 0, 1, p.facingState(chamber, p.front));   // the Mekanism Trader's corner
        for (int x = 0; x < 3; x++) {
            for (int z = 0; z < 3; z++) p.set(x, 2, z, (x + z) % 2 == 0 ? stripe : Blocks.WHITE_WOOL);
        }
    }

    /** Where villagers for the market square appear: just inside its entrance. */
    public static BlockPos squareEntrance(BlockPos origin, Direction facing) {
        return origin.relative(facing.getClockWise(), 6).relative(facing.getOpposite(), 1);
    }

    private static BlockState barrelUp() {
        return Blocks.BARREL.defaultBlockState().setValue(net.minecraft.world.level.block.BarrelBlock.FACING, Direction.UP);
    }

    private static BlockState topSlab(Block slab) {
        BlockState s = slab.defaultBlockState();
        return s.hasProperty(net.minecraft.world.level.block.SlabBlock.TYPE)
                ? s.setValue(net.minecraft.world.level.block.SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP) : s;
    }

    private static BlockState upright(Block log) {
        BlockState s = log.defaultBlockState();
        return s.hasProperty(RotatedPillarBlock.AXIS) ? s.setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y) : s;
    }

    /**
     * Round 21 (the person: "make sure the market is a cool place"): the partner market is a cobbled square, 13 by 11.
     * Three covered stalls along the back, each with its own colour, counter, goods and job site against the back
     * wall, so the trader works from behind the counter and you shop from the square; a smaller stall on the left
     * (the Mekanism Trader's, where there's a chamber), the notice board and benches on the right, lamp posts at the
     * entrance, and a fountain with benches in the middle.
     *
     * <p>Local x 0..12 along the front, z 0..10 back from it, the entrance in the middle of the front (z = 0).
     */
    static void square(Plan p, long seed) {
        int w = 13, d = 11;
        java.util.Random rng = new java.util.Random(seed);
        for (int x = 0; x < w; x++) for (int z = 0; z < d; z++) p.fill(x, -2, z, Blocks.COBBLESTONE);
        for (int x = 0; x < w; x++) {
            for (int z = 0; z < d; z++) {
                int r = rng.nextInt(20);
                Block cob = r < 9 ? Blocks.STONE_BRICKS : r < 14 ? Blocks.POLISHED_ANDESITE : r < 17 ? Blocks.COBBLESTONE
                        : r < 19 ? Blocks.MOSSY_STONE_BRICKS : Blocks.CRACKED_STONE_BRICKS;
                p.set(x, -1, z, cob);
            }
        }
        for (int y = 0; y <= 3; y++) for (int x = 0; x < w; x++) for (int z = 0; z < d; z++) p.air(x, y, z);
        Block log = log(p.pal), planks = planks(p.pal), fence = fence(p.pal), slab = slab(p.pal);
        BlockState hanging = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);

        // The three back stalls: Stallkeeper (red), Grocer (yellow), Broker (blue).
        Block[] stripes = {Blocks.RED_WOOL, Blocks.YELLOW_WOOL, Blocks.BLUE_WOOL};
        Block[] jobs = {ModBlocks.MARKET_COUNTER.get(), ModBlocks.PRODUCE_STAND.get(), ModBlocks.LEDGER_DESK.get()};
        BlockState[] shelf = {Blocks.BARREL.defaultBlockState().setValue(net.minecraft.world.level.block.BarrelBlock.FACING, p.front),
                Blocks.HAY_BLOCK.defaultBlockState(), Blocks.BOOKSHELF.defaultBlockState()};
        BlockState[][] goods = {
                {Blocks.POTTED_CACTUS.defaultBlockState(), Blocks.DECORATED_POT.defaultBlockState()},
                {Blocks.MELON.defaultBlockState(), Blocks.CARVED_PUMPKIN.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, p.front)},
                {Blocks.LANTERN.defaultBlockState(), Blocks.CHISELED_BOOKSHELF.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, p.front)}};
        for (int i = 0; i < 3; i++) {
            int a = 1 + i * 4;
            for (int y = 0; y <= 2; y++) {
                p.set(a, y, 10, upright(log));
                p.set(a + 2, y, 10, upright(log));
            }
            p.set(a + 1, 0, 10, p.facingState(jobs[i], p.front));
            p.set(a + 1, 1, 10, shelf[i]);
            p.set(a + 1, 2, 10, planks);
            // The counter: the trader stands behind it, at z = 9, and gets in from the gaps either side.
            p.set(a, 0, 8, topSlab(slab));
            p.set(a + 1, 0, 8, topSlab(slab));
            p.set(a + 2, 0, 8, topSlab(slab));
            p.set(a, 1, 8, fence);
            p.set(a, 2, 8, fence);
            p.set(a + 2, 1, 8, fence);
            p.set(a + 2, 2, 8, fence);
            p.set(a + 1, 1, 8, goods[i][0]);
            p.set(a + 2, 0, 9, goods[i][1]);
            for (int x = a; x <= a + 2; x++) {
                for (int z = 7; z <= 10; z++) p.set(x, 3, z, (x - a) % 2 == 0 ? stripes[i] : Blocks.WHITE_WOOL);
            }
            p.set(a + 1, 2, 9, hanging);
        }
        // Between and beside the stalls: crates and potted azaleas against the back.
        for (int x : new int[]{0, 4, 8, 12}) {
            p.set(x, 0, 10, barrelUp());
            p.set(x, 1, 10, x == 0 || x == 12 ? Blocks.POTTED_FLOWERING_AZALEA.defaultBlockState() : Blocks.POTTED_FERN.defaultBlockState());
        }

        // Left: the small stall (the Mekanism Trader's chamber where there is one, a produce corner where there isn't).
        for (int y = 0; y <= 2; y++) {
            p.set(0, y, 3, upright(log));
            p.set(0, y, 6, upright(log));
        }
        p.set(1, 0, 3, topSlab(slab));
        p.set(1, 1, 3, fence);
        p.set(1, 2, 3, fence);
        p.set(1, 0, 6, topSlab(slab));
        p.set(1, 1, 6, fence);
        p.set(1, 2, 6, fence);
        Block chamber = MarketProfessions.chamber();
        p.set(0, 0, 4, barrelUp());
        p.set(0, 0, 5, chamber != null ? p.facingState(chamber, p.right) : Blocks.HAY_BLOCK.defaultBlockState());
        p.set(0, 1, 4, Blocks.POTTED_RED_TULIP.defaultBlockState());
        for (int x = 0; x <= 2; x++) {
            for (int z = 3; z <= 6; z++) p.set(x, 3, z, (z % 2 == 0) ? Blocks.LIME_WOOL : Blocks.WHITE_WOOL);
        }
        p.set(1, 2, 4, hanging);

        // Right: the notice board between two benches, under a lamp.
        p.set(12, 0, 4, p.facingState(ModBlocks.NOTICE_BOARD.get(), p.left));
        p.set(12, 0, 3, slab(p.pal).defaultBlockState());
        p.set(12, 0, 5, stairs(p.pal).defaultBlockState().setValue(StairBlock.FACING, p.right));
        p.set(12, 0, 6, stairs(p.pal).defaultBlockState().setValue(StairBlock.FACING, p.right));
        p.set(12, 0, 2, Blocks.STONE_BRICK_WALL);
        p.set(12, 1, 2, fence);
        p.set(12, 2, 2, fence);
        p.set(12, 3, 2, Blocks.LANTERN);

        // Lamp posts either side of the entrance.
        for (int x : new int[]{0, 12}) {
            p.set(x, 0, 0, Blocks.STONE_BRICK_WALL);
            p.set(x, 1, 0, fence);
            p.set(x, 2, 0, fence);
            p.set(x, 3, 0, Blocks.LANTERN);
        }

        // The fountain: a stone rim round a pool with a lamp column in the middle, flowers on the corners.
        for (int x = 4; x <= 8; x++) {
            for (int z = 2; z <= 6; z++) {
                boolean rim = x == 4 || x == 8 || z == 2 || z == 6;
                boolean corner = (x == 4 || x == 8) && (z == 2 || z == 6);
                p.set(x, -2, z, Blocks.STONE_BRICKS);
                if (rim) {
                    p.set(x, -1, z, Blocks.STONE_BRICKS);
                    p.set(x, 0, z, corner ? Blocks.STONE_BRICKS.defaultBlockState() : Blocks.STONE_BRICK_SLAB.defaultBlockState());
                } else if (x == 6 && z == 4) {
                    p.set(x, -1, z, Blocks.CHISELED_STONE_BRICKS);
                } else {
                    p.set(x, -1, z, Blocks.WATER);
                }
            }
        }
        p.set(6, 0, 4, Blocks.STONE_BRICK_WALL);
        p.set(6, 1, 4, Blocks.STONE_BRICK_WALL);
        p.set(6, 2, 4, Blocks.LANTERN);
        Block[] flowers = {Blocks.POTTED_POPPY, Blocks.POTTED_DANDELION, Blocks.POTTED_BLUE_ORCHID, Blocks.POTTED_ALLIUM};
        int f = 0;
        for (int x : new int[]{4, 8}) for (int z : new int[]{2, 6}) p.set(x, 1, z, flowers[f++]);
        // Benches facing the fountain.
        for (int z : new int[]{3, 5}) {
            p.set(3, 0, z, stairs(p.pal).defaultBlockState().setValue(StairBlock.FACING, p.left));
            p.set(9, 0, z, stairs(p.pal).defaultBlockState().setValue(StairBlock.FACING, p.right));
        }
    }

    /** The full market: an open hall with a striped company roof and a counter, produce stand and ledger desk. */
    static void market(Plan p) {
        int w = 9, d = 7;
        for (int x = 0; x < w; x++) for (int z = 0; z < d; z++) p.fill(x, -2, z, Blocks.COBBLESTONE);
        for (int x = 0; x < w; x++) for (int z = 0; z < d; z++) p.set(x, -1, z, (x + z) % 2 == 0 ? Blocks.POLISHED_ANDESITE : Blocks.SMOOTH_STONE);
        for (int y = 0; y <= 3; y++) for (int x = 0; x < w; x++) for (int z = 0; z < d; z++) p.air(x, y, z);
        Block log = log(p.pal);
        for (int x : new int[]{0, 4, 8}) {
            for (int z : new int[]{0, 6}) {
                for (int y = 0; y <= 2; y++) p.set(x, y, z, log.defaultBlockState());
            }
        }
        for (int x = 0; x < w; x++) {
            for (int z = 0; z < d; z++) p.set(x, 3, z, x % 2 == 0 ? Blocks.LIGHT_BLUE_WOOL : Blocks.WHITE_WOOL);
        }
        p.set(2, 0, 5, p.facingState(ModBlocks.MARKET_COUNTER.get(), p.front));
        p.set(4, 0, 5, p.facingState(ModBlocks.PRODUCE_STAND.get(), p.front));
        p.set(6, 0, 5, p.facingState(ModBlocks.LEDGER_DESK.get(), p.front));
        p.set(1, 0, 5, Blocks.BARREL.defaultBlockState().setValue(net.minecraft.world.level.block.BarrelBlock.FACING, Direction.UP));
        p.set(7, 0, 5, Blocks.BARREL.defaultBlockState().setValue(net.minecraft.world.level.block.BarrelBlock.FACING, Direction.UP));
        p.set(3, 0, 5, Blocks.COMPOSTER);
        Block chamber = MarketProfessions.chamber();
        p.set(5, 0, 5, chamber != null ? p.facingState(chamber, p.front) : Blocks.CRAFTING_TABLE.defaultBlockState());
        for (int x : new int[]{2, 6}) p.set(x, 2, 3, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
    }

    /** Job sites the crews furnish houses with, round and round: the company's three and the vanilla ones. */
    static final List<java.util.function.Supplier<Block>> JOBS = List.of(
            () -> ModBlocks.PRODUCE_STAND.get(), () -> Blocks.COMPOSTER, () -> Blocks.LECTERN, () -> ModBlocks.LEDGER_DESK.get(),
            () -> Blocks.SMOKER, () -> Blocks.CARTOGRAPHY_TABLE, () -> ModBlocks.MARKET_COUNTER.get(), () -> Blocks.FLETCHING_TABLE,
            () -> Blocks.LOOM, () -> Blocks.BLAST_FURNACE, () -> Blocks.BREWING_STAND, () -> Blocks.STONECUTTER);

    /** A 7 by 7 cottage: stone footing, timber corners, windows, a door to the front, a pyramid roof, a bed and a job. */
    static void house(Plan p, long seed) {
        int n = 7;
        Block base = base(p.pal), planks = planks(p.pal), log = log(p.pal), stairs = stairs(p.pal), slab = slab(p.pal);
        p.foundation(n, n, 2, base);
        for (int y = 1; y <= 6; y++) for (int x = 0; x < n; x++) for (int z = 0; z < n; z++) p.air(x, y, z);
        for (int x = 0; x < n; x++) {
            for (int z = 0; z < n; z++) {
                boolean edge = x == 0 || z == 0 || x == n - 1 || z == n - 1;
                p.set(x, 0, z, edge ? base : planks);
            }
        }
        for (int y = 1; y <= 3; y++) {
            for (int x = 0; x < n; x++) {
                for (int z = 0; z < n; z++) {
                    boolean edge = x == 0 || z == 0 || x == n - 1 || z == n - 1;
                    if (!edge) continue;
                    boolean corner = (x == 0 || x == n - 1) && (z == 0 || z == n - 1);
                    if (corner) {
                        p.set(x, y, z, log.defaultBlockState().hasProperty(RotatedPillarBlock.AXIS)
                                ? log.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y) : log.defaultBlockState());
                        continue;
                    }
                    if (z == 0 && x == 3 && y <= 2) continue;   // the door
                    boolean window = y == 2 && ((z == 0 || z == n - 1) ? (x == 1 || x == 5) : (z == 2 || z == 4));
                    p.set(x, y, z, window ? Blocks.GLASS_PANE : planks);
                }
            }
        }
        Block door = door(p.pal);
        p.set(3, 1, 0, door.defaultBlockState().setValue(DoorBlock.FACING, p.back).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        p.set(3, 2, 0, door.defaultBlockState().setValue(DoorBlock.FACING, p.back).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        // Pyramid roof: three rings of stairs climbing toward the middle, a slab on top.
        for (int ring = 0; ring < 3; ring++) {
            int y = 4 + ring, a = ring, b = n - 1 - ring;
            for (int x = a; x <= b; x++) {
                for (int z = a; z <= b; z++) {
                    boolean edge = x == a || z == a || x == b || z == b;
                    if (!edge) {
                        p.set(x, y, z, planks);
                        continue;
                    }
                    Direction up = z == a ? p.back : z == b ? p.front : x == a ? p.right : p.left;
                    p.set(x, y, z, stairs.defaultBlockState().setValue(StairBlock.FACING, up));
                }
            }
        }
        p.set(3, 7, 3, slab);
        // Furniture.
        String bedName = new String[]{"white_bed", "light_blue_bed", "red_bed", "yellow_bed", "lime_bed", "brown_bed"}[(int) Math.floorMod(seed, 6L)];
        Block bed = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.withDefaultNamespace(bedName)).orElse(Blocks.WHITE_BED);
        p.set(1, 1, 4, bed.defaultBlockState().setValue(BedBlock.FACING, p.back).setValue(BedBlock.PART, BedPart.FOOT));
        p.set(1, 1, 5, bed.defaultBlockState().setValue(BedBlock.FACING, p.back).setValue(BedBlock.PART, BedPart.HEAD));
        Block job = JOBS.get((int) Math.floorMod(seed / 7, (long) JOBS.size())).get();
        p.set(5, 1, 5, p.facingState(job, p.front));
        p.set(3, 3, 3, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
    }

    /** A lamp post on a little stone footing. */
    static void lamp(Plan p) {
        p.fill(1, -1, 1, Blocks.COBBLESTONE);
        p.set(1, 0, 1, Blocks.STONE_BRICK_WALL);
        p.set(1, 1, 1, fence(p.pal));
        p.set(1, 2, 1, fence(p.pal));
        p.set(1, 3, 1, Blocks.LANTERN);
    }

    /** A 7 by 7 vegetable patch with water in the middle and a composter, framed in logs. */
    static void garden(Plan p, long seed) {
        int n = 7;
        Block log = log(p.pal);
        p.foundation(n, n, 1, Blocks.DIRT);
        for (int x = 0; x < n; x++) for (int z = 0; z < n; z++) p.air(x, 0, z);
        Block[] crops = {Blocks.WHEAT, Blocks.CARROTS, Blocks.POTATOES, Blocks.BEETROOTS};
        for (int x = 0; x < n; x++) {
            for (int z = 0; z < n; z++) {
                boolean edge = x == 0 || z == 0 || x == n - 1 || z == n - 1;
                if (edge) {
                    BlockState s = log.defaultBlockState();
                    if (s.hasProperty(RotatedPillarBlock.AXIS)) {
                        s = s.setValue(RotatedPillarBlock.AXIS, (z == 0 || z == n - 1) ? p.right.getAxis() : p.back.getAxis());
                    }
                    p.set(x, -1, z, s);
                } else if (x == 3 && z == 3) {
                    p.set(x, -1, z, Blocks.WATER);
                } else {
                    p.set(x, -1, z, Blocks.FARMLAND.defaultBlockState().setValue(net.minecraft.world.level.block.FarmBlock.MOISTURE, 7));
                    Block crop = crops[(int) Math.floorMod(seed + x, (long) crops.length)];
                    p.set(x, 0, z, ((CropBlock) crop).getStateForAge((int) Math.floorMod(seed + x * 3L + z, 4L)));
                }
            }
        }
        p.set(0, 0, 0, Blocks.COMPOSTER);
    }

    /** A covered well: a stone rim round a pool of water, posts at the corners and a slab roof. */
    static void well(Plan p) {
        int n = 5;
        Block fence = fence(p.pal), slab = slab(p.pal);
        p.foundation(n, n, 1, Blocks.COBBLESTONE);
        for (int y = 0; y <= 3; y++) for (int x = 0; x < n; x++) for (int z = 0; z < n; z++) p.air(x, y, z);
        for (int x = 0; x < n; x++) {
            for (int z = 0; z < n; z++) {
                boolean inner = x >= 1 && x <= 3 && z >= 1 && z <= 3;
                p.set(x, -2, z, Blocks.STONE_BRICKS);
                p.set(x, -1, z, inner ? Blocks.WATER : Blocks.STONE_BRICKS);
                if (!inner) p.set(x, 0, z, Blocks.STONE_BRICK_WALL);
            }
        }
        for (int x : new int[]{0, 4}) {
            for (int z : new int[]{0, 4}) {
                p.set(x, 1, z, fence);
                p.set(x, 2, z, fence);
            }
        }
        for (int x = 0; x < n; x++) for (int z = 0; z < n; z++) p.set(x, 3, z, slab);
    }

    /**
     * A watchtower, so a growing village looks guarded: log corners on a stone foot, a ladder up the inside, a railed
     * lookout at the top under a roof, and a lantern.
     */
    static void watchtower(Plan p) {
        int n = 5;
        Block log = log(p.pal), planks = planks(p.pal), fence = fence(p.pal), slab = slab(p.pal);
        p.foundation(n, n, 2, Blocks.COBBLESTONE);
        for (int y = 0; y <= 11; y++) for (int x = 0; x < n; x++) for (int z = 0; z < n; z++) p.air(x, y, z);
        for (int x = 0; x < n; x++) for (int z = 0; z < n; z++) {
            boolean edge = x == 0 || z == 0 || x == n - 1 || z == n - 1;
            if (edge) p.set(x, 0, z, Blocks.STONE_BRICKS);
        }
        for (int x : new int[]{0, 4}) for (int z : new int[]{0, 4}) for (int y = 1; y <= 10; y++) p.set(x, y, z, log);
        p.air(2, 0, 0);
        p.air(2, 1, 0);   // the doorway
        // Ladder up the back wall to the lookout.
        for (int y = 1; y <= 8; y++) p.set(2, y, 4, planks);
        for (int y = 0; y <= 8; y++) p.set(2, y, 3, p.facingState(Blocks.LADDER, p.front));
        for (int x = 0; x < n; x++) for (int z = 0; z < n; z++) {
            if (!(x == 2 && z == 3)) p.set(x, 8, z, planks);   // floor, with the hatch where the ladder comes up
            boolean edge = x == 0 || z == 0 || x == n - 1 || z == n - 1;
            boolean corner = (x == 0 || x == 4) && (z == 0 || z == 4);
            if (edge && !corner) p.set(x, 9, z, fence);
            p.set(x, 11, z, slab);
        }
        p.set(2, 10, 2, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
    }
}
