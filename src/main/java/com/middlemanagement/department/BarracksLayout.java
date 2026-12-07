package com.middlemanagement.department;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * The Company Barracks (0.6.0, the person's ask): a one-story bunkhouse north-west of the tower where field employees
 * sleep. It sits west of the tower (x &lt; 0) and north of the R&amp;D Annex, clear of the annex's footprint, front path
 * and bridge, so neither building ever blocks the other. Coordinates are relative to the tower origin, like
 * {@link AnnexLayout}: y 0 is the lobby floor's height.
 *
 * <pre>
 *   z -1  ###############    north wall
 *   z  0  #B.B.B.B......#    bed heads (barrels between)
 *   z  1  #b b b b      #    bed feet
 *   z 2-5 #   aisle      D   door on the east wall, z 3
 *   z  6  #b b b b      #
 *   z  7  #B.B.B.B......#
 *   z  8  ###############    south wall
 *         x -20       x -8
 * </pre>
 */
public final class BarracksLayout {
    private BarracksLayout() {}

    public static final int MIN_X = -20, MAX_X = -8, MIN_Z = -1, MAX_Z = 8;
    /** Floor slab at 0, three blocks of room, the roof at 4 and a parapet at 5. */
    public static final int TOP = 5;
    public static final int DOOR_Z = 3;
    /** Bed columns; each has a bed along the north wall and one along the south wall. */
    static final int[] BED_X = {-18, -16, -14, -12};
    /** Where someone arriving stands inside, just in from the door. */
    public static final BlockPos INSIDE = new BlockPos(MAX_X - 2, 1, DOOR_Z);

    public static boolean inBarracks(int x, int z) {
        return x >= MIN_X && x <= MAX_X && z >= MIN_Z && z <= MAX_Z;
    }

    /** The head half of every bunk, relative to the tower origin. */
    public static List<BlockPos> beds() {
        List<BlockPos> out = new ArrayList<>();
        for (int x : BED_X) {
            out.add(new BlockPos(x, 1, MIN_Z + 1));
            out.add(new BlockPos(x, 1, MAX_Z - 1));
        }
        return out;
    }

    /** Calls {@code out} for every block, bottom layer first, then the front step. */
    public static void forEachBlock(BiConsumer<BlockPos, BlockState> out) {
        for (int y = 0; y <= TOP; y++) {
            for (int x = MIN_X; x <= MAX_X; x++) {
                for (int z = MIN_Z; z <= MAX_Z; z++) {
                    out.accept(new BlockPos(x, y, z), block(x, y, z));
                }
            }
        }
        out.accept(new BlockPos(MAX_X + 1, 0, DOOR_Z), Blocks.SMOOTH_STONE.defaultBlockState());
        out.accept(new BlockPos(MAX_X + 1, 1, DOOR_Z), Blocks.AIR.defaultBlockState());
        out.accept(new BlockPos(MAX_X + 1, 2, DOOR_Z), Blocks.AIR.defaultBlockState());
    }

    /** The positions that have to be clear of player builds before the crew starts. */
    public static void forEachChecked(Consumer<BlockPos> out) {
        for (int y = 0; y <= TOP; y++) {
            for (int x = MIN_X; x <= MAX_X; x++) {
                for (int z = MIN_Z; z <= MAX_Z; z++) out.accept(new BlockPos(x, y, z));
            }
        }
        for (int y = 0; y <= 2; y++) out.accept(new BlockPos(MAX_X + 1, y, DOOR_Z));
    }

    static BlockState block(int x, int y, int z) {
        boolean wall = x == MIN_X || x == MAX_X || z == MIN_Z || z == MAX_Z;
        if (y == 0) return wall ? Blocks.WHITE_CONCRETE.defaultBlockState() : Blocks.SMOOTH_STONE.defaultBlockState();
        if (y == TOP) {
            if (!wall) return Blocks.AIR.defaultBlockState();
            return (x + z) % 4 == 0 ? Blocks.WHITE_CONCRETE.defaultBlockState() : Blocks.SMOOTH_QUARTZ.defaultBlockState();
        }
        if (y == 4) {
            if (wall) return Blocks.BLUE_TERRACOTTA.defaultBlockState();          // the tower's blue stripe
            boolean light = (z == DOOR_Z || z == DOOR_Z + 1) && (x == -18 || x == -14 || x == -10);
            return light ? Blocks.SEA_LANTERN.defaultBlockState() : Blocks.SMOOTH_STONE.defaultBlockState();
        }
        if (wall) return wallBlock(x, y, z);
        return inside(x, y, z);
    }

    private static BlockState wallBlock(int x, int y, int z) {
        if (x == MAX_X && z == DOOR_Z && (y == 1 || y == 2)) {
            return Blocks.BIRCH_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.WEST)
                    .setValue(DoorBlock.HINGE, DoorHingeSide.LEFT)
                    .setValue(DoorBlock.HALF, y == 1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER);
        }
        boolean corner = (x == MIN_X || x == MAX_X) && (z == MIN_Z || z == MAX_Z);
        int along = (x == MIN_X || x == MAX_X) ? z : x;
        boolean pillar = corner || Math.floorMod(along, 4) == 0;
        if (pillar) return Blocks.WHITE_CONCRETE.defaultBlockState();
        if (y == 2) return Blocks.GLASS.defaultBlockState();
        return Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
    }

    private static BlockState inside(int x, int y, int z) {
        if (y != 1) return Blocks.AIR.defaultBlockState();
        for (int bx : BED_X) {
            if (x == bx) {
                if (z == MIN_Z + 1) return bed(Direction.NORTH, BedPart.HEAD);
                if (z == MIN_Z + 2) return bed(Direction.NORTH, BedPart.FOOT);
                if (z == MAX_Z - 1) return bed(Direction.SOUTH, BedPart.HEAD);
                if (z == MAX_Z - 2) return bed(Direction.SOUTH, BedPart.FOOT);
            }
            // A locker by each pillow.
            if (x == bx + 1 && (z == MIN_Z + 1 || z == MAX_Z - 1)) return Blocks.BARREL.defaultBlockState();
        }
        // A coffee corner by the door.
        if (x == MAX_X - 1 && z == MIN_Z + 1) return Blocks.BREWING_STAND.defaultBlockState();
        if (x == MAX_X - 1 && z == MAX_Z - 1) return Blocks.POTTED_FERN.defaultBlockState();
        return Blocks.AIR.defaultBlockState();
    }

    private static BlockState bed(Direction facing, BedPart part) {
        return Blocks.LIGHT_GRAY_BED.defaultBlockState().setValue(BedBlock.FACING, facing).setValue(BedBlock.PART, part);
    }

    public static BlockPos centre() {
        return new BlockPos((MIN_X + MAX_X) / 2, 0, (MIN_Z + MAX_Z) / 2);
    }
}
