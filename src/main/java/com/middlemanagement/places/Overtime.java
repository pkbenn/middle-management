package com.middlemanagement.places;

import com.middlemanagement.registry.ModBlocks;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import org.jetbrains.annotations.Nullable;

/**
 * The Unpaid Overtime's layout. Everything here is a pure function of the block position, so every world has the same
 * rooms in the same places, and the generator, the biome map, the exit finder and the tests all agree.
 *
 * <p>The ground floor is at {@link #FLOOR}; you stand at FLOOR + 1. Zones are {@link #ZONE}-block squares; rooms are
 * {@link #CELL}-block cells whose walls sit on the lines where x or z is a multiple of 8.
 */
public final class Overtime {
    public static final int FLOOR = 40, CELL = 8, ZONE = 96, TOP = 60, HEIGHT = 128;
    /** About one room in this many has an exit standing in it: one every 90 blocks or so. */
    public static final int EXIT_ODDS = 110;
    /** About one room in this many has something left behind in it. */
    public static final int LOOT_ODDS = 16;
    /** About one room in this many is a break room: lights always on, a vending machine, rations, a terminal. */
    public static final int BREAK_ODDS = 30;
    /** One 24-block block in this many (of the indoor kinds) holds the old lab. */
    public static final int LAB_ODDS = 40, LAB = 24;

    /** The ten zones, in the order the biome list names them. */
    public enum Zone {
        OPEN_PLAN(22, 4, true), CUBICLES(10, 4, true), POOL_ROOMS(9, 7, true), PASTURE(9, 0, false), PARKING(9, 4, true),
        FLOODED(8, 4, true), RECORDS(8, 7, true), STAIRWELLS(9, 4, true), HOUSING(8, 0, false), OVERGROWTH(8, 5, true);

        final int weight, height;
        public final boolean indoor;

        Zone(int weight, int height, boolean indoor) {
            this.weight = weight;
            this.height = height;
            this.indoor = indoor;
        }
    }

    private static final Zone[] ZONES = Zone.values();
    private static final int TOTAL = Arrays.stream(ZONES).mapToInt(z -> z.weight).sum();

    private Overtime() {}

    // ---- hashing ----------------------------------------------------------------------------------------------------

    static long hash(long a, long b, long salt) {
        long h = a * 0x9E3779B97F4A7C15L ^ b * 0xC2B2AE3D27D4EB4FL ^ (salt + 1) * 0x165667B19E3779F9L;
        h ^= h >>> 31;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 27;
        h *= 0x94D049BB133111EBL;
        return h ^ (h >>> 31);
    }

    static int roll(long a, long b, long salt, int n) {
        return (int) Long.remainderUnsigned(hash(a, b, salt), n);
    }

    public static Zone zone(int x, int z) {
        int r = roll(Math.floorDiv(x, ZONE), Math.floorDiv(z, ZONE), 11, TOTAL);
        for (Zone zone : ZONES) {
            if ((r -= zone.weight) < 0) return zone;
        }
        return Zone.OPEN_PLAN;
    }

    // ---- exits and loot ----------------------------------------------------------------------------------------------

    public static boolean exitCell(int gx, int gz) {
        return roll(gx, gz, 7, EXIT_ODDS) == 0 && !inLab(gx, gz);
    }

    /** Whether room (gx, gz) is a break room. */
    public static boolean breakRoom(int gx, int gz) {
        if (exitCell(gx, gz) || inLab(gx, gz) || roll(gx, gz, 15, BREAK_ODDS) != 0) return false;
        Zone zone = zone(gx * CELL, gz * CELL);
        return zone.indoor && zone != Zone.STAIRWELLS && zone != Zone.FLOODED;
    }

    /** Whether the 24-block block (bx, bz) is the old lab. */
    public static boolean lab(int bx, int bz) {
        if (roll(bx, bz, 90, LAB_ODDS) != 0) return false;
        Zone zone = zone(bx * LAB, bz * LAB);
        return zone.indoor && zone != Zone.STAIRWELLS && zone != Zone.FLOODED;
    }

    static boolean inLab(int gx, int gz) {
        return lab(Math.floorDiv(gx, 3), Math.floorDiv(gz, 3));
    }

    /** The nearest lab's south-west... north-west corner within {@code blocks} 24-block blocks of {@code from}, or null. */
    @Nullable
    public static BlockPos nearestLab(BlockPos from, int blocks) {
        int bx0 = Math.floorDiv(from.getX(), LAB), bz0 = Math.floorDiv(from.getZ(), LAB);
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (int dx = -blocks; dx <= blocks; dx++) {
            for (int dz = -blocks; dz <= blocks; dz++) {
                if (!lab(bx0 + dx, bz0 + dz)) continue;
                BlockPos c = new BlockPos((bx0 + dx) * LAB, FLOOR + 1, (bz0 + dz) * LAB);
                double d = c.distSqr(from);
                if (d < bestD) {
                    bestD = d;
                    best = c;
                }
            }
        }
        return best;
    }

    /** The lower half of the exit door standing in room (gx, gz). */
    public static BlockPos exitDoor(int gx, int gz) {
        return new BlockPos(gx * CELL + 4, FLOOR + 1, gz * CELL + 4);
    }

    /** The nearest exit door within {@code cells} rooms, or null. */
    @Nullable
    public static BlockPos nearestExit(BlockPos from, int cells) {
        int gx0 = Math.floorDiv(from.getX(), CELL), gz0 = Math.floorDiv(from.getZ(), CELL);
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (int dx = -cells; dx <= cells; dx++) {
            for (int dz = -cells; dz <= cells; dz++) {
                if (!exitCell(gx0 + dx, gz0 + dz)) continue;
                BlockPos door = exitDoor(gx0 + dx, gz0 + dz);
                double d = door.distSqr(from);
                if (d < bestD) {
                    bestD = d;
                    best = door;
                }
            }
        }
        return best;
    }

    static boolean lootCell(int gx, int gz) {
        return !exitCell(gx, gz) && !inLab(gx, gz) && roll(gx, gz, 13, LOOT_ODDS) == 0;
    }

    // ---- blocks -----------------------------------------------------------------------------------------------------

    static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private static final BlockState BEDROCK = Blocks.BEDROCK.defaultBlockState();
    private static final BlockState SUBFLOOR = Blocks.DEEPSLATE.defaultBlockState();
    private static final BlockState WATER = Blocks.WATER.defaultBlockState();

    private static BlockState wallpaper() { return Places.WALLPAPER.get().defaultBlockState(); }
    private static BlockState carpet() { return Places.DAMP_CARPET.get().defaultBlockState(); }
    private static BlockState tile() { return Places.CEILING_TILE.get().defaultBlockState(); }
    private static BlockState panel() { return Places.FLUORESCENT_PANEL.get().defaultBlockState(); }

    /** What the walls of an exit's frame are made of in this zone. */
    private static BlockState frame(Zone zone) {
        return switch (zone) {
            case POOL_ROOMS -> Blocks.WHITE_CONCRETE.defaultBlockState();
            case PARKING -> Blocks.GRAY_CONCRETE.defaultBlockState();
            case RECORDS -> Blocks.DARK_OAK_PLANKS.defaultBlockState();
            case STAIRWELLS -> Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
            default -> wallpaper();
        };
    }

    /** 0 = a wall with a doorway, 1 = no wall, 2 = a solid wall. Each wall belongs to the room east or south of it. */
    private static int wallKind(Zone zone, int gx, int gz, int axis) {
        int r = roll(gx, gz, 20 + axis, 100);
        int door, open;
        switch (zone) {
            case POOL_ROOMS -> { door = 35; open = 50; }
            case PARKING -> { door = 8; open = 86; }
            case CUBICLES -> { door = 60; open = 30; }
            default -> { door = 45; open = 33; }
        }
        return r < door ? 0 : r < door + open ? 1 : 2;
    }

    private static boolean lightOn(Zone zone, int gx, int gz) {
        int pct = switch (zone) {
            case PARKING -> 30;
            case OVERGROWTH -> 45;
            case FLOODED -> 55;
            case STAIRWELLS -> 80;
            case RECORDS -> 70;
            default -> 88;
        };
        return roll(gx, gz, 30, 100) < pct;
    }

    /**
     * Fills {@code col} (indexed by y, 0 to {@link #HEIGHT} - 1) with the column at (x, z).
     */
    public static void column(int x, int z, BlockState[] col) {
        Arrays.fill(col, AIR);
        Zone zone = zone(x, z);
        col[0] = BEDROCK;
        for (int y = 1; y < FLOOR; y++) col[y] = SUBFLOOR;
        int lx = Math.floorMod(x, CELL), lz = Math.floorMod(z, CELL), gx = Math.floorDiv(x, CELL), gz = Math.floorDiv(z, CELL);
        if (zone.indoor && lab(Math.floorDiv(x, LAB), Math.floorDiv(z, LAB))) {
            lab(Math.floorMod(x, LAB), Math.floorMod(z, LAB), x, z, col);
            return;
        }
        switch (zone) {
            case PASTURE -> pasture(x, z, col);
            case HOUSING -> housing(x, z, col);
            case STAIRWELLS -> stairwells(lx, lz, gx, gz, col);
            default -> room(zone, x, z, lx, lz, gx, gz, col);
        }
        if (exitCell(gx, gz) && lz >= 3 && lz <= 5 && lx >= 2 && lx <= 6) exit(zone, lx, lz, col);
    }

    /** A door standing in the middle of the room in its own frame, facing south. Rooms round it are cleared. */
    private static void exit(Zone zone, int lx, int lz, BlockState[] col) {
        for (int y = FLOOR + 1; y <= FLOOR + 3; y++) col[y] = AIR;
        if (zone == Zone.FLOODED || zone == Zone.POOL_ROOMS) col[FLOOR] = zone == Zone.FLOODED ? carpet() : Blocks.SMOOTH_QUARTZ.defaultBlockState();
        if (lz != 4 || lx < 3 || lx > 5) return;
        BlockState f = frame(zone);
        col[FLOOR + 3] = f;
        if (lx == 4) {
            BlockState door = Places.EXIT_DOOR.get().defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH);
            col[FLOOR + 1] = door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER);
            col[FLOOR + 2] = door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER);
            col[FLOOR + 4] = col[FLOOR + 4] == AIR ? panel() : col[FLOOR + 4];   // the sign is always lit
        } else {
            col[FLOOR + 1] = f;
            col[FLOOR + 2] = f;
        }
    }

    // ---- indoor rooms ------------------------------------------------------------------------------------------------

    private static void room(Zone zone, int x, int z, int lx, int lz, int gx, int gz, BlockState[] col) {
        BlockState floor, wall, ceiling, light;
        switch (zone) {
            case CUBICLES -> { floor = Blocks.LIGHT_GRAY_WOOL.defaultBlockState(); wall = Blocks.GRAY_WOOL.defaultBlockState(); ceiling = tile(); light = panel(); }
            case POOL_ROOMS -> { floor = Blocks.SMOOTH_QUARTZ.defaultBlockState(); wall = Blocks.WHITE_CONCRETE.defaultBlockState(); ceiling = Blocks.SMOOTH_QUARTZ.defaultBlockState(); light = panel(); }
            case PARKING -> { floor = Blocks.GRAY_CONCRETE.defaultBlockState(); wall = Blocks.GRAY_CONCRETE.defaultBlockState(); ceiling = Blocks.GRAY_CONCRETE.defaultBlockState(); light = panel(); }
            case FLOODED -> { floor = WATER; wall = wallpaper(); ceiling = tile(); light = panel(); }
            case RECORDS -> { floor = Blocks.DARK_OAK_PLANKS.defaultBlockState(); wall = ModBlocks.COMPANY_BOOKSHELF.get().defaultBlockState(); ceiling = Blocks.DARK_OAK_PLANKS.defaultBlockState(); light = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true); }
            case OVERGROWTH -> { floor = carpet(); wall = wallpaper(); ceiling = tile(); light = panel(); }
            default -> { floor = carpet(); wall = wallpaper(); ceiling = tile(); light = panel(); }
        }
        int h = zone.height, ceil = FLOOR + 1 + h;
        col[FLOOR] = floor;
        if (zone == Zone.FLOODED) col[FLOOR - 1] = Blocks.WHITE_TERRACOTTA.defaultBlockState();
        for (int y = ceil; y <= TOP; y++) col[y] = ceiling;

        boolean wallX = lx == 0, wallZ = lz == 0;
        int wallTop = zone == Zone.CUBICLES ? FLOOR + 2 : ceil - 1;
        BlockState pillar = zone == Zone.OVERGROWTH ? ModBlocks.GOOP_HUSK.get().defaultBlockState() : zone == Zone.CUBICLES ? wallpaper() : wall;
        if (wallX && wallZ) {
            for (int y = FLOOR + 1; y < ceil; y++) col[y] = pillar;
            if (zone == Zone.FLOODED) col[FLOOR] = wall;
            return;
        }
        if (wallX || wallZ) {
            int kind = wallKind(zone, gx, gz, wallX ? 1 : 2);
            int along = wallX ? lz : lx;
            boolean gap = kind == 1 || (kind == 0 && (along == 3 || along == 4));
            if (!gap) {
                for (int y = FLOOR + 1; y <= wallTop; y++) {
                    col[y] = zone == Zone.OVERGROWTH && roll(x * 31L + y, z, 40, 4) == 0 ? ModBlocks.GOOP_HUSK.get().defaultBlockState() : wall;
                }
                if (zone == Zone.FLOODED) col[FLOOR] = wall;
            }
            return;
        }
        // Inside a room.
        boolean breakRoom = breakRoom(gx, gz);
        if (breakRoom && lz == 1 && lx >= 2 && lx <= 6) {
            col[FLOOR + 1] = breakRoomMachine(lx, gx, gz);
            return;
        }
        if (lx == 4 && (lz == 3 || lz == 4) && (breakRoom || lightOn(zone, gx, gz))) {
            if (zone == Zone.RECORDS) {
                if (lz == 4) col[ceil - 1] = light;
            } else {
                col[ceil] = light;
            }
        }
        switch (zone) {
            case POOL_ROOMS -> {
                if (roll(gx, gz, 50, 2) == 0 && lx >= 2 && lx <= 6 && lz >= 2 && lz <= 6) {
                    col[FLOOR] = WATER;
                    col[FLOOR - 1] = WATER;
                    col[FLOOR - 2] = Blocks.SMOOTH_QUARTZ.defaultBlockState();
                }
            }
            case PARKING -> {
                if (lx == 4 && lz >= 1 && lz <= 6 && Math.floorMod(gz, 2) == 0) col[FLOOR] = Blocks.YELLOW_CONCRETE.defaultBlockState();
            }
            case CUBICLES -> {
                if (lz == 6 && lx >= 5 && lx <= 6) col[FLOOR + 1] = Blocks.SPRUCE_SLAB.defaultBlockState().setValue(net.minecraft.world.level.block.SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP);
            }
            case RECORDS -> {
                if ((lz == 2 || lz == 6) && lx >= 1 && lx <= 7 && lx != 4) {
                    for (int y = FLOOR + 1; y <= FLOOR + 5; y++) col[y] = wall;
                }
            }
            case OVERGROWTH -> {
                if (roll(x, z, 41, 100) < 35) col[FLOOR + 1] = ModBlocks.GOOP_RESIDUE.get().defaultBlockState();
            }
            default -> {
            }
        }
    }

    /** Along a break room's north wall, facing in: vending, rations, the terminal, sometimes a hiring terminal. */
    private static BlockState breakRoomMachine(int lx, int gx, int gz) {
        net.minecraft.world.level.block.Block b = switch (lx) {
            case 2 -> ModBlocks.VENDING_MACHINE.get();
            case 3 -> ModBlocks.GOOP_DISPENSER.get();
            case 4 -> AfterHours.AFTER_HOURS_TERMINAL.get();
            case 5 -> roll(gx, gz, 16, 3) == 0 ? ModBlocks.HIRING_TERMINAL.get() : ModBlocks.VENDING_MACHINE.get();
            default -> null;
        };
        if (b == null) return Blocks.SMOOTH_STONE_SLAB.defaultBlockState();   // a counter for the coffee
        return b.defaultBlockState().setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, Direction.SOUTH);
    }

    // ---- the old lab --------------------------------------------------------------------------------------------------

    /**
     * The Interstitial Observation Station: a white 24-block lab with a containment chamber in the middle (glass walls,
     * a pool of goop, and the observation window it was watched through), benches round the sides, and a trail of goop
     * out through a broken pane toward the east door. Its chest and signs are added after (they need block entities).
     */
    private static void lab(int px, int pz, int x, int z, BlockState[] col) {
        BlockState white = Blocks.WHITE_CONCRETE.defaultBlockState(), quartz = Blocks.SMOOTH_QUARTZ.defaultBlockState();
        int ceil = FLOOR + 6;
        col[FLOOR] = (px + pz) % 2 == 0 ? white : Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
        for (int y = ceil; y <= TOP; y++) col[y] = quartz;
        if (px % 6 == 3 && pz % 6 == 3 && roll(x, z, 91, 5) != 0) col[ceil] = Blocks.SEA_LANTERN.defaultBlockState();
        boolean edge = px == 0 || pz == 0 || px == LAB - 1 || pz == LAB - 1;
        if (edge) {
            boolean door = (px == 0 || px == LAB - 1) ? (pz == 11 || pz == 12) : (px == 11 || px == 12);
            for (int y = FLOOR + 1; y < ceil; y++) col[y] = door && y <= FLOOR + 2 ? AIR : white;
            if (!door && (px == 0 || px == LAB - 1) && pz % 4 == 2) col[FLOOR + 3] = Blocks.WHITE_STAINED_GLASS.defaultBlockState();
            return;
        }
        int cx = px - 8, cz = pz - 8;                      // the chamber: 8..15 each way
        boolean inChamber = cx >= 0 && cx <= 7 && cz >= 0 && cz <= 7;
        if (inChamber) {
            boolean wall = cx == 0 || cx == 7 || cz == 0 || cz == 7;
            if (wall) {
                for (int y = FLOOR + 1; y <= FLOOR + 4; y++) col[y] = Blocks.WHITE_STAINED_GLASS.defaultBlockState();
                col[FLOOR + 5] = Blocks.IRON_BLOCK.defaultBlockState();
                if (cx == 7 && (cz == 3 || cz == 4)) {        // the broken pane it got out through
                    col[FLOOR + 1] = AIR;
                    col[FLOOR + 2] = AIR;
                }
                return;
            }
            col[FLOOR] = ModBlocks.LIQUID_GOOP.get().defaultBlockState();
            col[FLOOR - 1] = white;
            if (cz == 2 && cx >= 2 && cx <= 5) {               // the observation window: a dead frame, goop still in it
                boolean frame = cx == 2 || cx == 5;
                for (int y = FLOOR + 1; y <= FLOOR + 4; y++) {
                    col[y] = frame || y == FLOOR + 4 ? Blocks.CRYING_OBSIDIAN.defaultBlockState() : ModBlocks.GOOP_BLOCK.get().defaultBlockState();
                }
                col[FLOOR] = Blocks.OBSIDIAN.defaultBlockState();
            }
            return;
        }
        // The trail out: goop residue from the broken pane to the east door.
        if (pz >= 11 && pz <= 12 && px >= 16 && roll(x, z, 92, 3) != 0) col[FLOOR + 1] = ModBlocks.GOOP_RESIDUE.get().defaultBlockState();
        // Benches along the north and south walls: slabs with cauldrons and the odd end rod.
        if ((pz == 2 || pz == LAB - 3) && px >= 2 && px <= LAB - 3 && px != 11 && px != 12) {
            col[FLOOR + 1] = Blocks.SMOOTH_STONE_SLAB.defaultBlockState().setValue(net.minecraft.world.level.block.SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP);
            if (px % 4 == 0) col[FLOOR + 2] = Blocks.CAULDRON.defaultBlockState();
            else if (px % 4 == 2) col[FLOOR + 2] = Blocks.END_ROD.defaultBlockState();
        }
        // Filing along the west wall.
        if (px == 2 && pz >= 5 && pz <= LAB - 6 && pz != 11 && pz != 12) {
            for (int y = FLOOR + 1; y <= FLOOR + 3; y++) col[y] = ModBlocks.COMPANY_BOOKSHELF.get().defaultBlockState();
        }
    }

    /** Where the lab's chest stands, for the lab whose north-west corner is {@code corner}. */
    public static BlockPos labChest(BlockPos corner) {
        return corner.offset(LAB - 4, 0, LAB - 5);
    }

    /** Two-wide concrete corridors with red-orange emergency lights; the rest of every room is solid. */
    private static void stairwells(int lx, int lz, int gx, int gz, BlockState[] col) {
        BlockState wall = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
        int ceil = FLOOR + 1 + Zone.STAIRWELLS.height;
        col[FLOOR] = Blocks.GRAY_CONCRETE.defaultBlockState();
        for (int y = ceil; y <= TOP; y++) col[y] = wall;
        boolean mx = lx >= 3 && lx <= 4, mz = lz >= 3 && lz <= 4;
        boolean open = (mx && mz)
                || (mx && lz < 3 && corridor(gx, gz, 0)) || (mx && lz > 4 && corridor(gx, gz + 1, 0))
                || (mz && lx < 3 && corridor(gx, gz, 1)) || (mz && lx > 4 && corridor(gx + 1, gz, 1));
        if (!open) {
            for (int y = FLOOR + 1; y < ceil; y++) col[y] = wall;
        } else if (((mx && mz) || (lx == 4 && (lz == 0 || lz == 7)) || (lz == 4 && (lx == 0 || lx == 7))) && lightOn(Zone.STAIRWELLS, gx, gz)) {
            col[ceil] = Blocks.SHROOMLIGHT.defaultBlockState();     // the crossing and the corridor ends
        }
    }

    /** Whether the corridor from room (gx, gz) runs north (axis 0) or west (axis 1) into its neighbour. */
    private static boolean corridor(int gx, int gz, int axis) {
        return roll(gx, gz, 60 + axis, 100) < 62;
    }

    // ---- outdoors ---------------------------------------------------------------------------------------------------

    /** A field at dusk: fences on a 24-block grid, hay, a lone oak now and then. */
    private static void pasture(int x, int z, BlockState[] col) {
        col[FLOOR] = Blocks.GRASS_BLOCK.defaultBlockState();
        for (int y = FLOOR - 3; y < FLOOR; y++) col[y] = Blocks.DIRT.defaultBlockState();
        int px = Math.floorMod(x, 24), pz = Math.floorMod(z, 24), cx = Math.floorDiv(x, 24), cz = Math.floorDiv(z, 24);
        boolean fx = px == 0 && !(pz == 11 || pz == 12), fz = pz == 0 && !(px == 11 || px == 12);
        if (fx || fz) {
            col[FLOOR + 1] = Blocks.OAK_FENCE.defaultBlockState()
                    .setValue(FenceBlock.NORTH, fx).setValue(FenceBlock.SOUTH, fx)
                    .setValue(FenceBlock.EAST, fz).setValue(FenceBlock.WEST, fz);
            return;
        }
        if (roll(cx, cz, 70, 4) == 0) {
            int dx = px - 12, dz = pz - 12;
            if (dx == 0 && dz == 0) {
                for (int y = FLOOR + 1; y <= FLOOR + 5; y++) col[y] = Blocks.OAK_LOG.defaultBlockState();
            }
            BlockState leaves = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
            if (Math.abs(dx) <= 2 && Math.abs(dz) <= 2 && !(dx == 0 && dz == 0)) {
                if (Math.abs(dx) + Math.abs(dz) < 4) { col[FLOOR + 4] = leaves; col[FLOOR + 5] = leaves; }
            }
            if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) col[FLOOR + 6] = leaves;
            return;
        }
        if (roll(x, z, 71, 700) == 0) col[FLOOR + 1] = Blocks.HAY_BLOCK.defaultBlockState();
        else if (roll(x, z, 73, 260) == 0) {   // something to eat out here
            col[FLOOR + 1] = Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(net.minecraft.world.level.block.SweetBerryBushBlock.AGE, 3);
        }
        else if (roll(x, z, 72, 9) == 0) col[FLOOR + 1] = Blocks.SHORT_GRASS.defaultBlockState();
    }

    /** Company housing at night: identical bungalows on a grid of empty roads, some windows lit, nobody home. */
    private static void housing(int x, int z, BlockState[] col) {
        int px = Math.floorMod(x, 24), pz = Math.floorMod(z, 24), cx = Math.floorDiv(x, 24), cz = Math.floorDiv(z, 24);
        boolean road = px <= 3 || pz <= 3;
        boolean walk = !road && (px == 4 || px == 23 || pz == 4 || pz == 23);
        col[FLOOR] = road ? Blocks.BLACK_CONCRETE.defaultBlockState() : walk ? Blocks.SMOOTH_STONE.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState();
        for (int y = FLOOR - 3; y < FLOOR; y++) col[y] = Blocks.DIRT.defaultBlockState();
        if (road) {
            if ((px == 1 || px == 2) && pz > 4 && Math.floorMod(z, 6) < 3) col[FLOOR] = Blocks.YELLOW_CONCRETE.defaultBlockState();
            return;
        }
        if (px == 4 && pz == 4) {
            for (int y = FLOOR + 1; y <= FLOOR + 3; y++) col[y] = Blocks.DARK_OAK_FENCE.defaultBlockState();
            col[FLOOR + 4] = Blocks.LANTERN.defaultBlockState();
            return;
        }
        // The house: x 7..17, z 7..15, door in the middle of the north wall.
        if (px < 7 || px > 17 || pz < 7 || pz > 15) return;
        boolean edge = px == 7 || px == 17 || pz == 7 || pz == 15;
        col[FLOOR] = Blocks.OAK_PLANKS.defaultBlockState();
        col[FLOOR + 5] = Blocks.DARK_OAK_PLANKS.defaultBlockState();
        if (edge) {
            for (int y = FLOOR + 1; y <= FLOOR + 4; y++) col[y] = Blocks.WHITE_TERRACOTTA.defaultBlockState();
            boolean corner = (px == 7 || px == 17) && (pz == 7 || pz == 15);
            int along = (px == 7 || px == 17) ? pz : px;
            if (!corner && along % 3 == 1) {
                col[FLOOR + 2] = Blocks.GLASS.defaultBlockState();
                col[FLOOR + 3] = Blocks.GLASS.defaultBlockState();
            }
            if (pz == 7 && px == 12) {
                col[FLOOR + 1] = AIR;
                col[FLOOR + 2] = AIR;
            }
        } else if (px == 12 && pz == 11 && roll(cx, cz, 80, 3) != 0) {
            col[FLOOR + 4] = Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 12);   // someone left a light on
        }
    }

    /** Where a house's barrel goes in housing lot (cx, cz). */
    static BlockPos houseBarrel(int cx, int cz) {
        return new BlockPos(cx * 24 + 16, FLOOR + 1, cz * 24 + 14);
    }

    /** Where room (gx, gz)'s barrel goes. */
    static BlockPos roomBarrel(int gx, int gz) {
        return new BlockPos(gx * CELL + 6, FLOOR + 1, gz * CELL + 6);
    }

    public static int top(Zone zone) {
        return zone.indoor ? TOP : FLOOR + 6;
    }

    static int clampY(int y) {
        return Mth.clamp(y, 0, HEIGHT - 1);
    }
}
