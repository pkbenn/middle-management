package com.middlemanagement.department;

import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.worldgen.TowerLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;
import org.jetbrains.annotations.Nullable;

import java.util.function.BiConsumer;

/**
 * The R&amp;D Annex (round 18): a three-story lab west of the tower, 17 x 17, in the tower's white-and-glass style,
 * joined to the tower's floor 3 by a glass sky bridge. All positions are relative to the tower origin, like
 * {@link TowerLayout}; floors are the tower's 5 blocks tall, so the annex's top floor lines up with tower floor 3.
 *
 * <ul>
 *   <li>Floor 1: specimen tanks (goop behind glass) along the north wall, a sample bench, and the ground entrance on the
 *   south wall behind a Level 4 keycard door.</li>
 *   <li>Floor 2: lab benches, a containment cell, and a short prototype test range with targets.</li>
 *   <li>Floor 3: Dr. Pike's lab, and the sky bridge door to the tower.</li>
 * </ul>
 * A ladder and an elevator pad in the north-west corner join the floors.
 */
public final class AnnexLayout {
    public static final int MIN_X = -22, MAX_X = -6, MIN_Z = 12, MAX_Z = 28;
    public static final int FLOORS = 3;
    /** The sky bridge: from the annex's east wall to the tower's west wall, on floor 3. */
    public static final int BRIDGE_FLOOR = 3;
    public static final int BRIDGE_MIN_X = MAX_X + 1, BRIDGE_MAX_X = -1, BRIDGE_MIN_Z = 18, BRIDGE_MAX_Z = 22, BRIDGE_DOOR_Z = 20;
    /** Keycard clearance for the annex's doors. */
    public static final int CLEARANCE = 4;
    /** The ground entrance, on the south wall. */
    public static final int ENTRANCE_X = -14;
    /** How far the path runs out from the ground entrance. */
    static final int PATH = 3;
    /** Where Dr. Pike stands once the annex is open: his lab on floor 3, facing the bridge. */
    public static final BlockPos PIKE_POST = new BlockPos(-12, TowerLayout.floorBaseY(3) + 1, 20);
    public static final float PIKE_YAW = -90.0F;     // facing east
    // The ladder shaft and the elevator pads, in the north-west corner.
    static final int LADDER_X = MIN_X + 1, SHAFT_Z = MIN_Z + 1, ELEVATOR_X = MIN_X + 2;
    /** Height above the annex floor 1 slab that gets cleared (roof plus a little headroom). */
    public static final int TOP = FLOORS * TowerLayout.FLOOR_HEIGHT + 2;

    private AnnexLayout() {}

    public static boolean inAnnex(int x, int z) {
        return x >= MIN_X && x <= MAX_X && z >= MIN_Z && z <= MAX_Z;
    }

    public static boolean inBridge(int x, int z) {
        return x >= BRIDGE_MIN_X && x <= BRIDGE_MAX_X && z >= BRIDGE_MIN_Z && z <= BRIDGE_MAX_Z;
    }

    public static BlockPos centre() {
        return new BlockPos((MIN_X + MAX_X) / 2, 0, (MIN_Z + MAX_Z) / 2);
    }

    /** Calls {@code out} for every annex block, bottom layer first, then the bridge, then the tower's new doorway. */
    public static void forEachBlock(BiConsumer<BlockPos, BlockState> out) {
        for (int y = 0; y <= TOP; y++) {
            for (int x = MIN_X; x <= MAX_X; x++) {
                for (int z = MIN_Z; z <= MAX_Z; z++) {
                    out.accept(new BlockPos(x, y, z), annexBlock(x, y, z));
                }
            }
        }
        int base = TowerLayout.floorBaseY(BRIDGE_FLOOR);
        for (int dy = -1; dy <= TowerLayout.FLOOR_HEIGHT; dy++) {
            for (int x = BRIDGE_MIN_X; x <= BRIDGE_MAX_X; x++) {
                for (int z = BRIDGE_MIN_Z; z <= BRIDGE_MAX_Z; z++) {
                    BlockState s = bridgeBlock(x, dy, z);
                    if (s != null) out.accept(new BlockPos(x, base + dy, z), s);
                }
            }
        }
        // A short path out from the ground entrance, so the door isn't facing a bank of dirt.
        for (int y = 0; y <= 3; y++) {
            for (int x = ENTRANCE_X - 1; x <= ENTRANCE_X + 1; x++) {
                for (int z = MAX_Z + 1; z <= MAX_Z + PATH; z++) {
                    out.accept(new BlockPos(x, y, z), y == 0 ? Blocks.SMOOTH_STONE.defaultBlockState() : Blocks.AIR.defaultBlockState());
                }
            }
        }
        // The doorway in the tower's west wall, last, so it opens once there's a bridge to walk onto.
        out.accept(new BlockPos(0, base + 1, BRIDGE_DOOR_Z), ironDoor(Direction.EAST, true));
        out.accept(new BlockPos(0, base + 2, BRIDGE_DOOR_Z), ironDoor(Direction.EAST, false));
        out.accept(new BlockPos(0, base + 2, BRIDGE_DOOR_Z + 1), reader(Direction.EAST));
        out.accept(new BlockPos(0, base + 2, BRIDGE_DOOR_Z - 1), reader(Direction.WEST));
    }

    /** The positions the crew needs clear of player builds before it starts (the annex, the bridge, the front path). */
    public static void forEachChecked(java.util.function.Consumer<BlockPos> out) {
        for (int y = 0; y <= 3; y++) {
            for (int x = ENTRANCE_X - 1; x <= ENTRANCE_X + 1; x++) {
                for (int z = MAX_Z + 1; z <= MAX_Z + PATH; z++) out.accept(new BlockPos(x, y, z));
            }
        }
        for (int y = 0; y <= TOP; y++) {
            for (int x = MIN_X; x <= MAX_X; x++) {
                for (int z = MIN_Z; z <= MAX_Z; z++) out.accept(new BlockPos(x, y, z));
            }
        }
        int base = TowerLayout.floorBaseY(BRIDGE_FLOOR);
        for (int dy = -1; dy <= TowerLayout.FLOOR_HEIGHT; dy++) {
            for (int x = BRIDGE_MIN_X; x <= BRIDGE_MAX_X; x++) {
                for (int z = BRIDGE_MIN_Z; z <= BRIDGE_MAX_Z; z++) out.accept(new BlockPos(x, base + dy, z));
            }
        }
    }

    // ---------------------------------------------------------------- the annex

    static BlockState annexBlock(int x, int y, int z) {
        int floor = y / TowerLayout.FLOOR_HEIGHT + 1;
        int dy = y % TowerLayout.FLOOR_HEIGHT;
        if (floor > FLOORS) return roof(x, y - FLOORS * TowerLayout.FLOOR_HEIGHT, z);
        boolean wall = x == MIN_X || x == MAX_X || z == MIN_Z || z == MAX_Z;
        if (wall) return outerWall(floor, x, dy, z);
        if (dy == 0) {
            if (x == ELEVATOR_X && z == SHAFT_Z) return ModBlocks.ELEVATOR.get().defaultBlockState();
            if (floor > 1 && x == LADDER_X && z == SHAFT_Z) return ladder();
            return floor == 1 ? ((x + z) % 2 == 0 ? Blocks.WHITE_CONCRETE : Blocks.LIGHT_GRAY_CONCRETE).defaultBlockState()
                    : Blocks.SMOOTH_STONE.defaultBlockState();
        }
        if (dy == 4) {
            if (x == LADDER_X && z == SHAFT_Z && floor < FLOORS) return ladder();
            boolean light = Math.floorMod(x, 4) == 0 && Math.floorMod(z, 4) == 0;
            return light ? Blocks.SEA_LANTERN.defaultBlockState() : Blocks.WHITE_CONCRETE.defaultBlockState();
        }
        if (x == LADDER_X && z == SHAFT_Z) return ladder();
        BlockState inside = switch (floor) {
            case 1 -> floorOne(x, dy, z);
            case 2 -> floorTwo(x, dy, z);
            default -> floorThree(x, dy, z);
        };
        return inside != null ? inside : Blocks.AIR.defaultBlockState();
    }

    private static BlockState outerWall(int floor, int x, int dy, int z) {
        boolean corner = (x == MIN_X || x == MAX_X) && (z == MIN_Z || z == MAX_Z);
        int along = (x == MIN_X || x == MAX_X) ? z : x;
        boolean pillar = corner || Math.floorMod(along, 4) == 0;
        // Ground entrance on the south wall, behind a keycard door.
        if (floor == 1 && z == MAX_Z) {
            if (x == ENTRANCE_X && (dy == 1 || dy == 2)) return ironDoor(Direction.NORTH, dy == 1);
            if (x == ENTRANCE_X + 1 && dy == 2) return reader(Direction.SOUTH);
            if (x == ENTRANCE_X - 1 && dy == 2) return reader(Direction.NORTH);
        }
        // The bridge door on floor 3's east wall.
        if (floor == BRIDGE_FLOOR && x == MAX_X) {
            if (z == BRIDGE_DOOR_Z && (dy == 1 || dy == 2)) return ironDoor(Direction.WEST, dy == 1);
            if (z == BRIDGE_DOOR_Z - 1 && dy == 2) return reader(Direction.WEST);
            if (z == BRIDGE_DOOR_Z + 1 && dy == 2) return reader(Direction.EAST);
            if (z >= BRIDGE_DOOR_Z - 2 && z <= BRIDGE_DOOR_Z + 2 && dy >= 1 && dy <= 3) return Blocks.WHITE_CONCRETE.defaultBlockState();
        }
        if (dy == 0) return Blocks.WHITE_CONCRETE.defaultBlockState();
        if (pillar) return Blocks.WHITE_CONCRETE.defaultBlockState();
        if (dy == 2 || dy == 3) return Blocks.GLASS.defaultBlockState();
        // A lab-green stripe instead of the tower's blue, so the annex reads as its own wing.
        if (dy == 4) return Blocks.CYAN_TERRACOTTA.defaultBlockState();
        return Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
    }

    private static BlockState roof(int x, int dy, int z) {
        if (dy == 0) return Blocks.SMOOTH_STONE.defaultBlockState();
        boolean edge = x == MIN_X || x == MAX_X || z == MIN_Z || z == MAX_Z;
        if (dy == 1 && edge) return (x + z) % 4 == 0 ? Blocks.WHITE_CONCRETE.defaultBlockState() : Blocks.SMOOTH_QUARTZ.defaultBlockState();
        // A vent stack over the specimen tanks.
        if ((dy == 1 || dy == 2) && z == MIN_Z + 3 && x >= -17 && x <= -15) return Blocks.IRON_BLOCK.defaultBlockState();
        return Blocks.AIR.defaultBlockState();
    }

    /** Specimen tanks along the north wall, a sample bench in the middle, a lobby by the entrance. */
    @Nullable
    private static BlockState floorOne(int x, int dy, int z) {
        // Tanks: goop behind blue glass, in alcoves along the north wall.
        if (z == MIN_Z + 1 || z == MIN_Z + 2) {
            boolean tankX = x == -19 || x == -16 || x == -13 || x == -10;
            boolean frameX = x == -18 || x == -17 || x == -15 || x == -14 || x == -12 || x == -11 || x == -9;
            if (tankX) {
                if (dy == 1) return Blocks.POLISHED_DEEPSLATE.defaultBlockState();
                if (z == MIN_Z + 1) return ModBlocks.GOOP_BLOCK.get().defaultBlockState();
                return Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState();
            }
            if (frameX && z == MIN_Z + 1) return dy == 3 ? Blocks.SEA_LANTERN.defaultBlockState() : Blocks.IRON_BLOCK.defaultBlockState();
            return null;
        }
        // Sample bench: a long counter with brewing stands and a cauldron.
        if (z == 19 && x >= -18 && x <= -10 && dy == 1) {
            if (x == -17 || x == -13) return Blocks.BREWING_STAND.defaultBlockState();
            if (x == -11) return Blocks.CAULDRON.defaultBlockState();
            return Blocks.SMOOTH_QUARTZ.defaultBlockState();
        }
        if (z == 20 && x >= -18 && x <= -10 && dy == 1 && (x == -16 || x == -12)) return stool(Direction.SOUTH);
        // Lobby: two plants and a bench by the door.
        if (dy == 1 && z == MAX_Z - 1 && (x == MIN_X + 1 || x == MAX_X - 1)) return Blocks.POTTED_FERN.defaultBlockState();
        if (dy == 1 && x == MAX_X - 1 && z >= 23 && z <= 25) return stool(Direction.EAST);
        return null;
    }

    /** Lab benches, a containment cell in the north-east corner, and a test range down the south side. */
    @Nullable
    private static BlockState floorTwo(int x, int dy, int z) {
        // Containment cell: a 3 x 3 glass box with iron bars, a goop block inside, a lamp over it.
        if (x >= -11 && x <= -7 && z >= MIN_Z + 1 && z <= MIN_Z + 5) {
            boolean edge = x == -11 || x == -7 || z == MIN_Z + 5;
            if (edge) {
                if (z == MIN_Z + 5 && x == -9 && (dy == 1 || dy == 2)) return Blocks.IRON_BARS.defaultBlockState();
                return dy == 3 ? Blocks.IRON_BLOCK.defaultBlockState() : Blocks.GLASS.defaultBlockState();
            }
            if (x == -9 && z == MIN_Z + 2 && dy == 1) return ModBlocks.GOOP_BLOCK.get().defaultBlockState();
            return null;
        }
        // Benches in two rows.
        for (int bz : new int[] {16, 20}) {
            if (z == bz && x >= -20 && x <= -14 && dy == 1) {
                if (x == -18) return Blocks.BREWING_STAND.defaultBlockState();
                if (x == -15) return Blocks.SMITHING_TABLE.defaultBlockState();
                return Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
            }
            if (z == bz + 1 && (x == -19 || x == -16) && dy == 1) return stool(Direction.NORTH);
        }
        // Test range: a lane along the south wall with a firing line and targets at the west end.
        if (z == MAX_Z - 3 && x >= -19 && x <= -8) {
            if (dy == 1) return x == -8 ? Blocks.SMOOTH_STONE.defaultBlockState()
                    : Blocks.LIGHT_GRAY_STAINED_GLASS_PANE.defaultBlockState();
            return null;
        }
        if (x == MIN_X + 1 && z >= MAX_Z - 2 && z <= MAX_Z - 1 && (dy == 1 || dy == 2)) return Blocks.TARGET.defaultBlockState();
        if (dy == 1 && z >= MAX_Z - 2 && z <= MAX_Z - 1 && x == -8) return Blocks.SMOOTH_QUARTZ.defaultBlockState();
        return null;
    }

    /** Dr. Pike's lab: his post facing the bridge, a desk, shelves, a lectern, and specimens on display. */
    @Nullable
    private static BlockState floorThree(int x, int dy, int z) {
        // His desk, behind where he stands.
        if (x == PIKE_POST.getX() - 2 && z >= 19 && z <= 21 && dy == 1) {
            return z == 20 ? Blocks.LECTERN.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.EAST)
                    : Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
        }
        // Shelves along the west wall, with a gap for the ladder corner.
        if (x == MIN_X + 1 && z >= MIN_Z + 4 && z <= MAX_Z - 2 && dy <= 2) return Blocks.BOOKSHELF.defaultBlockState();
        // Specimens on display along the north wall: goop under glass.
        if (z == MIN_Z + 1 && x >= -18 && x <= -8 && Math.floorMod(x, 3) == 0) {
            if (dy == 1) return Blocks.POLISHED_DEEPSLATE.defaultBlockState();
            if (dy == 2) return ModBlocks.ENRICHED_GOOP_BLOCK.get().defaultBlockState();
            if (dy == 3) return Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState();
        }
        // A meeting corner in the south-east, with a screen.
        if (z == MAX_Z - 1 && x >= -11 && x <= -8 && (dy == 2 || dy == 3)) return Blocks.BLACK_CONCRETE.defaultBlockState();
        if (dy == 1 && z == MAX_Z - 3 && x >= -11 && x <= -8) return Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
        if (dy == 1 && z == MAX_Z - 4 && (x == -10 || x == -9)) return stool(Direction.NORTH);
        if (dy == 1 && (x == MIN_X + 2 && z == MAX_Z - 1)) return Blocks.POTTED_AZALEA.defaultBlockState();
        return null;
    }

    // ---------------------------------------------------------------- the bridge

    @Nullable
    static BlockState bridgeBlock(int x, int dy, int z) {
        boolean side = z == BRIDGE_MIN_Z || z == BRIDGE_MAX_Z;
        if (dy == -1) return Blocks.LIGHT_BLUE_CONCRETE.defaultBlockState();          // the underside
        if (dy == 0) return side ? Blocks.WHITE_CONCRETE.defaultBlockState() : Blocks.SMOOTH_QUARTZ.defaultBlockState();
        if (dy == TowerLayout.FLOOR_HEIGHT - 1) return side ? Blocks.WHITE_CONCRETE.defaultBlockState() : Blocks.GLASS.defaultBlockState();
        if (dy == TowerLayout.FLOOR_HEIGHT) return null;
        if (side) return Blocks.GLASS.defaultBlockState();
        if (dy == 1 && x == (BRIDGE_MIN_X + BRIDGE_MAX_X) / 2 && z != BRIDGE_DOOR_Z) return Blocks.POTTED_FERN.defaultBlockState();
        return Blocks.AIR.defaultBlockState();
    }

    // ---------------------------------------------------------------- small helpers

    private static BlockState ironDoor(Direction facing, boolean lower) {
        return Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING, facing)
                .setValue(DoorBlock.HALF, lower ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER);
    }

    private static BlockState reader(Direction facing) {
        return ModBlocks.KEYCARD_READER.get().defaultBlockState()
                .setValue(HorizontalDirectionalBlock.FACING, facing)
                .setValue(com.middlemanagement.keycard.KeycardReaderBlock.CLEARANCE, CLEARANCE);
    }

    private static BlockState ladder() {
        return Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.EAST);
    }

    private static BlockState stool(Direction back) {
        return Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, back);
    }
}
