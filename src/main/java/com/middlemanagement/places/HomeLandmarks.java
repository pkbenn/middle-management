package com.middlemanagement.places;

import com.middlemanagement.registry.ModBlocks;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.RedstoneTorchBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Home's three fixed landmarks, one of each per world, placed from the world seed so they never move:
 * <ul>
 * <li>the Founder's cabin, out west, where it snows and nowhere else does, with the portal he came out of;</li>
 * <li>the front line, a trench that runs north to south forever, where the war was lost;</li>
 * <li>the Breach, out east past the front: the crater where the goop first came up.</li>
 * </ul>
 * This feature runs once in every chunk (origin = the chunk's corner) and builds only that chunk's share, so the long
 * trench and the wide crater can be any size.
 */
public class HomeLandmarks extends Feature<NoneFeatureConfiguration> {
    public static final int CABIN_MIN = 600, CABIN_SPREAD = 300;
    public static final int FRONT_X = 850, TRENCH = 1, POST_EVERY = 64;
    public static final int BREACH_X = 1450, BREACH_SPREAD = 200, BREACH_R = 44, BREACH_DEPTH = 26, RIM = 6;
    /** How much of the Breach's floor (as a share of its radius) is the Mother Pool. */
    public static final double POOL = 0.3;

    public HomeLandmarks(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    // ---- where things are -----------------------------------------------------------------------------------------

    private static long mix(long seed, long salt) {
        long h = seed * 0x9E3779B97F4A7C15L + salt;
        h ^= h >>> 31;
        h *= 0xBF58476D1CE4E5B9L;
        return h ^ (h >>> 29);
    }

    /** The cabin's door step, west of the world's middle (y is ignored). */
    public static BlockPos cabin(long seed) {
        long h = mix(seed, 11);
        return new BlockPos(-(CABIN_MIN + (int) Math.floorMod(h, CABIN_SPREAD)), 0, (int) Math.floorMod(h >>> 20, 600) - 300);
    }

    /** The middle of the Breach, east past the front. */
    public static BlockPos breach(long seed) {
        long h = mix(seed, 23);
        return new BlockPos(BREACH_X + (int) Math.floorMod(h, BREACH_SPREAD), 0, (int) Math.floorMod(h >>> 20, 600) - 300);
    }

    /** Where the trench runs at this z: a slow, wandering north-south line. */
    public static double frontX(long seed, int z) {
        double phase = Math.floorMod(mix(seed, 37), 1000) / 1000.0 * Math.PI * 2;
        return FRONT_X + 40 * Math.sin(z / 90.0 + phase) + 14 * Math.sin(z / 31.0 + phase * 2);
    }

    /** How far x is east (+) or west (-) of the trench at z. */
    public static double fromFront(long seed, int x, int z) {
        return x - frontX(seed, z);
    }

    // ---- building ---------------------------------------------------------------------------------------------------

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        long seed = level.getSeed();
        BlockPos o = ctx.origin();
        int cx = o.getX() & ~15, cz = o.getZ() & ~15;
        boolean any = false;
        BlockPos cabin = cabin(seed);
        if ((cabin.getX() & ~15) == cx && (cabin.getZ() & ~15) == cz) {
            buildCabin(level, surface(level, cabin.getX(), cabin.getZ()), RandomSource.create(mix(seed, 41)));
            any = true;
        }
        BlockPos breach = breach(seed);
        if (Math.abs(cx + 8 - breach.getX()) < BREACH_R + RIM + 12 && Math.abs(cz + 8 - breach.getZ()) < BREACH_R + RIM + 12) {
            carveBreach(level, cx, cz, breach, seed);
            any = true;
        }
        double near = fromFront(seed, cx + 8, cz + 8);
        if (near > -24 && near < 24) {
            front(level, cx, cz, seed);
            any = true;
        }
        return any;
    }

    // ---- the Founder's cabin ----------------------------------------------------------------------------------------

    /** Builds the cabin with its front step at {@code at} (on the ground). Everything stays within 12 blocks. */
    public static void buildCabin(WorldGenLevel level, BlockPos at, RandomSource r) {
        // Snow: the only snow on Home, as if he brought it with him.
        for (int dx = -12; dx <= 12; dx++) {
            for (int dz = -12; dz <= 12; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > 12 - r.nextInt(3)) continue;
                BlockPos top = surface(level, at.getX() + dx, at.getZ() + dz);
                set(level, top.below(), Blocks.SNOW_BLOCK.defaultBlockState());
                if (level.getBlockState(top).isAir()) {
                    set(level, top, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 1 + r.nextInt(d < 8 ? 3 : 2)));
                }
            }
        }
        // The cabin: 7 x 7, spruce logs at the corners, planks between, door to the south.
        BlockState log = Blocks.SPRUCE_LOG.defaultBlockState(), plank = Blocks.SPRUCE_PLANKS.defaultBlockState();
        BlockPos base = at.offset(-3, 0, -7);   // north-west corner, floor level
        for (int x = 0; x < 7; x++) {
            for (int z = 0; z < 7; z++) {
                footing(level, base.offset(x, -1, z), Blocks.COBBLED_DEEPSLATE.defaultBlockState());
                boolean edge = x == 0 || z == 0 || x == 6 || z == 6, corner = (x == 0 || x == 6) && (z == 0 || z == 6);
                for (int h = 0; h < 4; h++) {
                    BlockState s = Blocks.AIR.defaultBlockState();
                    if (edge) s = corner ? log : (h == 1 && (x == 3 || z == 3) ? Blocks.GLASS_PANE.defaultBlockState() : plank);
                    set(level, base.offset(x, h, z), s);
                }
            }
        }
        for (int x = -1; x <= 7; x++) {      // a steep roof, snow on top
            for (int z = -1; z <= 7; z++) {
                int rise = Math.min(Math.min(x + 1, 7 - x), 3);
                set(level, base.offset(x, 4 + rise, z), Blocks.SPRUCE_PLANKS.defaultBlockState());
                set(level, base.offset(x, 5 + rise, z), Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 2));
                for (int h = 4; h < 4 + rise; h++) {
                    if (x <= 0 || x >= 6 || z < 0 || z > 6) continue;
                    if (z == 0 || z == 6) set(level, base.offset(x, h, z), plank);
                }
            }
        }
        BlockPos door = base.offset(3, 0, 6);
        set(level, door, Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        set(level, door.above(), Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        // Inside: a white bed, a chest of his notes, a bookshelf, one red torch.
        BlockPos foot = base.offset(1, 0, 2);
        set(level, foot, Blocks.WHITE_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.FOOT));
        set(level, foot.north(), Blocks.WHITE_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.HEAD));
        BlockPos chest = base.offset(5, 0, 1);
        set(level, chest, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.WEST));
        RandomizableContainer.setBlockEntityLootTable(level, r, chest, Places.HOME_CABIN);
        set(level, base.offset(5, 0, 3), Blocks.BOOKSHELF.defaultBlockState());
        set(level, base.offset(5, 1, 3), Blocks.REDSTONE_TORCH.defaultBlockState());
        sign(level, base.offset(1, 1, 5), Direction.NORTH, "Home is where", "you left it.", "", "- B.");
        // The sign out front.
        BlockPos post = at.offset(2, 0, 1);
        set(level, post, Blocks.SPRUCE_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, 0));
        writeSign(level, post, "THE FOUNDER", "Private", "residence", "Keep out");
        // The portal he came out of, out east of the cabin: complete, dark, the obsidian weeping.
        BlockPos p = at.offset(7, 0, -5);
        for (int i = 0; i < 4; i++) {
            for (int j = 0; j < 5; j++) {
                boolean frame = i == 0 || i == 3 || j == 0 || j == 4;
                footing(level, p.offset(i, -1, 0), Blocks.OBSIDIAN.defaultBlockState());
                set(level, p.offset(i, j, 0), frame ? (r.nextInt(3) == 0 ? Blocks.CRYING_OBSIDIAN : Blocks.OBSIDIAN).defaultBlockState()
                        : Blocks.AIR.defaultBlockState());
            }
        }
        for (int i = -1; i <= 4; i++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos g = surface(level, p.getX() + i, p.getZ() + dz).below();
                if (r.nextInt(3) > 0 && !level.getBlockState(g).is(Blocks.OBSIDIAN)) set(level, g, Blocks.NETHERRACK.defaultBlockState());
            }
        }
        // And the shrine everyone has heard about: gold, netherrack, a fire that hasn't gone out, red torches.
        BlockPos s = surface(level, at.getX() - 7, at.getZ() - 3);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) set(level, s.offset(dx, -1, dz), Blocks.GOLD_BLOCK.defaultBlockState());
        }
        set(level, s, Blocks.NETHERRACK.defaultBlockState());
        set(level, s.above(), Blocks.FIRE.defaultBlockState());
        for (Direction d : Direction.Plane.HORIZONTAL) {
            set(level, s.relative(d), Blocks.REDSTONE_TORCH.defaultBlockState().setValue(RedstoneTorchBlock.LIT, true));
        }
    }

    // ---- the front line ---------------------------------------------------------------------------------------------

    /** This chunk's piece of the front: trench, a barricade on the west lip, craters and wire to the east. */
    private static void front(WorldGenLevel level, int cx, int cz, long seed) {
        BlockState alloy = ModBlocks.COMPANY_ALLOY_BLOCK.get().defaultBlockState();
        for (int x = cx; x < cx + 16; x++) {
            for (int z = cz; z < cz + 16; z++) {
                double s = fromFront(seed, x, z);
                if (s < -6 || s > 18) continue;
                int top = HomeLandmarks.height(level, true, x, z);
                if (!level.getFluidState(new BlockPos(x, top, z)).isEmpty() || top <= level.getSeaLevel()) continue;
                long h = mix(seed ^ x * 341873128712L, z * 132897987541L);
                if (Math.abs(s) <= TRENCH + 0.5) {
                    for (int d = 0; d < 3; d++) set(level, new BlockPos(x, top - 1 - d, z), Blocks.AIR.defaultBlockState());
                    set(level, new BlockPos(x, top - 4, z), Math.floorMod(h, 5) == 0 ? Blocks.MUD.defaultBlockState() : Blocks.COARSE_DIRT.defaultBlockState());
                    if (Math.floorMod(z, 6) == 0 && Math.floorMod(h >> 8, 2) == 0) {           // duckboards
                        set(level, new BlockPos(x, top - 3, z), Blocks.SPRUCE_TRAPDOOR.defaultBlockState());
                    }
                } else if (s < -TRENCH - 0.5 && s >= -3.5) {
                    // The parapet: alloy panels, some blown out, sandbags (packed mud) between.
                    int k = Math.floorMod(h >> 4, 10);
                    if (k < 3) continue;
                    set(level, new BlockPos(x, top, z), k < 7 ? alloy : Blocks.PACKED_MUD.defaultBlockState());
                    if (k < 5) set(level, new BlockPos(x, top + 1, z), alloy);
                } else if (s > 3) {
                    int k = Math.floorMod(h >> 12, 200);
                    if (k == 0) {                                                                   // a shell crater
                        for (int dx = -2; dx <= 2; dx++) {
                            for (int dz = -2; dz <= 2; dz++) {
                                if (dx * dx + dz * dz > 5 || ((x + dx) & ~15) != cx || ((z + dz) & ~15) != cz) continue;
                                int t = HomeLandmarks.height(level, true, x + dx, z + dz);
                                set(level, new BlockPos(x + dx, t - 1, z + dz), Blocks.AIR.defaultBlockState());
                                set(level, new BlockPos(x + dx, t - 2, z + dz), Blocks.GRAVEL.defaultBlockState());
                            }
                        }
                    } else if (k < 7) {
                        set(level, new BlockPos(x, top, z), Blocks.COBWEB.defaultBlockState());              // what's left of the wire
                    } else if (k < 9) {
                        set(level, new BlockPos(x, top, z), Blocks.IRON_BARS.defaultBlockState());
                    }
                }
            }
        }
        // A guard post every so often, just behind the line.
        for (int z = cz; z < cz + 16; z++) {
            if (Math.floorMod(z, POST_EVERY) != POST_EVERY / 2) continue;
            int x = (int) Math.floor(frontX(seed, z)) - 7;
            if ((x & ~15) != cx || x - 2 < cx || x + 2 > cx + 15) continue;
            BlockPos floor = new BlockPos(x, HomeLandmarks.height(level, true, x, z), z);
            if (!level.getFluidState(floor).isEmpty() || floor.getY() <= level.getSeaLevel()) continue;
            post(level, floor, RandomSource.create(mix(seed, x * 31L + z)));
        }
    }

    /** A small alloy bunker with a slit facing east, a chest, and a lantern that's still lit. */
    public static void post(WorldGenLevel level, BlockPos floor, RandomSource r) {
        BlockState alloy = ModBlocks.COMPANY_ALLOY_BLOCK.get().defaultBlockState();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                footing(level, floor.offset(dx, -1, dz), Blocks.TUFF.defaultBlockState());
                boolean edge = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                for (int h = 0; h < 3; h++) {
                    BlockState s = edge ? alloy : Blocks.AIR.defaultBlockState();
                    if (edge && dx == 2 && h == 1 && Math.abs(dz) <= 1) s = Blocks.IRON_BARS.defaultBlockState();   // the slit
                    if (edge && dx == -2 && dz == 0 && h < 2) s = Blocks.AIR.defaultBlockState();                   // the way in
                    if (edge && r.nextInt(7) == 0 && h > 0) s = Blocks.AIR.defaultBlockState();                     // shell damage
                    set(level, floor.offset(dx, h, dz), s);
                }
                set(level, floor.offset(dx, 3, dz), r.nextInt(5) == 0 ? Blocks.AIR.defaultBlockState() : alloy);
            }
        }
        BlockPos chest = floor.offset(1, 0, 1);
        set(level, chest, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.WEST));
        RandomizableContainer.setBlockEntityLootTable(level, r, chest, Places.HOME_FRONT);
        set(level, floor.offset(1, 0, -1), Blocks.LANTERN.defaultBlockState());
    }

    // ---- the Breach -------------------------------------------------------------------------------------------------

    private static void carveBreach(WorldGenLevel level, int cx, int cz, BlockPos c, long seed) {
        int rimY = level.getSeaLevel() + 18;
        for (int x = cx; x < cx + 16; x++) {
            for (int z = cz; z < cz + 16; z++) {
                double d = Math.sqrt((double) (x - c.getX()) * (x - c.getX()) + (double) (z - c.getZ()) * (z - c.getZ()));
                d += 2.5 * Math.sin(Math.atan2(z - c.getZ(), x - c.getX()) * 7 + seed % 13);   // a ragged edge
                if (d > BREACH_R + RIM) continue;
                int top = HomeLandmarks.height(level, true, x, z);
                if (d > BREACH_R) {   // the lip: thrown-up earth and husk
                    int lip = (int) Math.round(3 * Math.sin((BREACH_R + RIM - d) / RIM * Math.PI));
                    for (int h = 0; h < lip; h++) set(level, new BlockPos(x, top + h, z), h == lip - 1 ? ModBlocks.GOOP_HUSK.get().defaultBlockState() : Blocks.TUFF.defaultBlockState());
                    continue;
                }
                double t = d / BREACH_R;
                // A bowl that eases out of the land around it: flat at the bottom, meeting the ground at the rim.
                double s = Math.max(0, (t - POOL) / (1 - POOL));
                int floor = (int) Math.round(rimY - BREACH_DEPTH + (top - 1 - (rimY - BREACH_DEPTH)) * s * s * (3 - 2 * s));
                for (int y = floor + 1; y <= Math.max(top, floor) + 2; y++) set(level, new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
                for (int y = top; y < floor; y++) set(level, new BlockPos(x, y, z), Blocks.TUFF.defaultBlockState());
                set(level, new BlockPos(x, floor, z), t < 0.6 ? ModBlocks.GOOP_GRASS.get().defaultBlockState() : ModBlocks.GOOP_HUSK.get().defaultBlockState());
                for (int y = floor - 1; y > floor - 5; y--) set(level, new BlockPos(x, y, z), Blocks.TUFF.defaultBlockState());
                if (t < POOL) {       // the Mother Pool, where the goop first came through and still wells up
                    int depth = 1 + (int) Math.round(2 * (1 - t / POOL));
                    for (int y = 0; y < depth; y++) set(level, new BlockPos(x, floor - y, z), ModBlocks.LIQUID_ENRICHED_GOOP.get().defaultBlockState());
                    set(level, new BlockPos(x, floor - depth, z), ModBlocks.GOOP_HUSK.get().defaultBlockState());
                }
            }
        }
        if ((c.getX() & ~15) == cx && (c.getZ() & ~15) == cz) heart(level, c, rimY, seed);
    }

    /** The bottom of the Breach: a huge dead portal standing in the goop, and a chest at its foot. */
    private static void heart(WorldGenLevel level, BlockPos c, int rimY, long seed) {
        // Not from the heightmap: while features run, the worldgen heightmaps don't see the bowl just dug out.
        int pool = rimY - BREACH_DEPTH, floor = pool - 2;
        RandomSource r = RandomSource.create(mix(seed, 53));
        int w = 7, h = 11;
        for (int i = 0; i < w; i++) {
            for (int j = 0; j < h; j++) {
                boolean frame = i == 0 || i == w - 1 || j == 0 || j == h - 1;
                if (!frame) continue;
                if (j > 6 && r.nextInt(3) == 0) continue;            // broken at the top
                set(level, new BlockPos(c.getX() - 3 + i, floor + j, c.getZ()), (r.nextInt(2) == 0 ? Blocks.CRYING_OBSIDIAN : Blocks.OBSIDIAN).defaultBlockState());
            }
        }
        for (int i = 1; i < w - 1; i++) {                          // goop hanging in the frame like a curtain
            for (int j = 1; j < 4; j++) set(level, new BlockPos(c.getX() - 3 + i, floor + j, c.getZ()), ModBlocks.GOOP_BLOCK.get().defaultBlockState());
        }
        BlockPos chest = new BlockPos(c.getX(), pool + 1, c.getZ() + 2);
        set(level, chest.below(), Blocks.OBSIDIAN.defaultBlockState());
        set(level, chest, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH));
        RandomizableContainer.setBlockEntityLootTable(level, r, chest, Places.HOME_BREACH);
        for (int n = 0; n < 4; n++) {        // living goop wallowing in the pool
            net.minecraft.world.entity.Mob m = com.middlemanagement.registry.ModEntities.LIVING_GOOP.get().create(level.getLevel());
            if (m == null) continue;
            double a = n * Math.PI / 2 + 0.4;
            BlockPos at = new BlockPos(c.getX() + (int) Math.round(Math.cos(a) * 6), rimY - BREACH_DEPTH + 1, c.getZ() + (int) Math.round(Math.sin(a) * 6));
            if (!level.getBlockState(at.above()).isAir()) continue;   // that part of the bowl isn't dug out yet
            m.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, r.nextFloat() * 360, 0);
            m.setPersistenceRequired();
            level.addFreshEntity(m);
        }
    }

    /** Whether {@code p} is in or by the Breach, where nothing else should be built (it would end up hanging in the air). */
    public static boolean nearBreach(long seed, BlockPos p) {
        BlockPos b = breach(seed);
        return Math.abs(p.getX() - b.getX()) < BREACH_R + RIM + 30 && Math.abs(p.getZ() - b.getZ()) < BREACH_R + RIM + 30;
    }

    // ---- helpers ----------------------------------------------------------------------------------------------------

    /**
     * Ground height that works both while the world generates (the _WG heightmaps) and on a finished world, where
     * only the plain ones exist (tests and screenshots build there).
     */
    public static int height(WorldGenLevel level, boolean floor, int x, int z) {
        boolean live = level instanceof net.minecraft.server.level.ServerLevel;
        Heightmap.Types type = floor ? (live ? Heightmap.Types.OCEAN_FLOOR : Heightmap.Types.OCEAN_FLOOR_WG)
                : (live ? Heightmap.Types.WORLD_SURFACE : Heightmap.Types.WORLD_SURFACE_WG);
        return level.getHeight(type, x, z);
    }

    static BlockPos surface(WorldGenLevel level, int x, int z) {
        return new BlockPos(x, HomeLandmarks.height(level, false, x, z), z);
    }

    private static void footing(WorldGenLevel level, BlockPos p, BlockState s) {
        set(level, p, s);
        for (int d = 1; d <= 8; d++) {
            BlockPos q = p.below(d);
            if (level.getBlockState(q).isSolid()) break;
            set(level, q, Blocks.TUFF.defaultBlockState());
        }
    }

    private static void sign(WorldGenLevel level, BlockPos p, Direction facing, String... lines) {
        set(level, p, Blocks.SPRUCE_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, facing));
        writeSign(level, p, lines);
    }

    /** Writes a sign through its saved data: setText would push a block update, and there's no world to push to yet. */
    private static void writeSign(WorldGenLevel level, BlockPos p, String... lines) {
        if (!(level.getBlockEntity(p) instanceof SignBlockEntity sign)) return;
        net.minecraft.nbt.ListTag msgs = new net.minecraft.nbt.ListTag();
        for (int i = 0; i < 4; i++) {
            String line = i < lines.length ? lines[i] : "";
            msgs.add(net.minecraft.nbt.StringTag.valueOf(Component.Serializer.toJson(Component.literal(line), level.registryAccess())));
        }
        net.minecraft.nbt.CompoundTag front = new net.minecraft.nbt.CompoundTag();
        front.put("messages", msgs);
        net.minecraft.nbt.CompoundTag tag = sign.saveWithoutMetadata(level.registryAccess());
        tag.put("front_text", front);
        sign.loadWithComponents(tag, level.registryAccess());
    }

    private static void set(WorldGenLevel level, BlockPos p, BlockState s) {
        level.setBlock(p, s, 2);
    }

    static int clampY(WorldGenLevel level, int y) {
        return Mth.clamp(y, level.getMinBuildHeight() + 1, level.getMaxBuildHeight() - 2);
    }
}
