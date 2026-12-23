package com.middlemanagement.worldgen;

import com.middlemanagement.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.EndRodBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * The office tower's blueprint, written as code instead of saved structure files. Given a floor number and a spot
 * inside the 41 x 41 footprint, it says which block goes there. Both world generation and the "new floor" builder
 * use it, so a floor built later looks exactly like one generated with the world.
 *
 * Coordinates are relative to the tower's origin: its north-west corner at the lobby floor's height.
 * x runs east, z runs south; the front door is in the middle of the south wall.
 *
 * The site is bigger than the tower itself: a fire escape hangs off the north wall, the dockyard (a hangar with a
 * landing deck on its roof) is attached to the east wall, and an entrance canopy sits in front of the door.
 *
 * Floor 1 is split by a glass security line. South of it is the public lobby (reception with the hiring terminal,
 * the Transit and Desk pads, a fountain, seating). North of it, behind a clearance-1 keycard door, are the
 * cafeteria with its Goop dispensers and the first desks. Upper floors get a meeting room, a kitchenette and a
 * reading lounge.
 *
 * Each floor is 5 blocks tall: floor slab, 3 blocks of room, drop ceiling. The roof sits where the next floor's
 * slab would go, so adding a floor simply builds over it.
 */
public final class TowerLayout {
    public static final int SIZE = 41;
    public static final int FLOOR_HEIGHT = 5;
    public static final int START_FLOORS = 5;
    public static final int MAX_FLOORS = 12;
    /** How deep the foundation may reach down to find solid ground. */
    public static final int FOUNDATION_DEPTH = 16;

    // The whole site, tower plus attachments, relative to the origin.
    public static final int SITE_MIN_X = 0;
    public static final int SITE_MAX_X = SIZE - 1 + 18;
    public static final int SITE_MIN_Z = -3;
    public static final int SITE_MAX_Z = SIZE + 2;

    /** Where the hiring terminal sits in the lobby, relative to the origin. */
    public static final BlockPos TERMINAL = new BlockPos(20, 2, 31);
    /** The lobby pad that sends you to your desk. Each upper floor has one at {@link #FLOOR_DESK_PAD} that sends you back. */
    public static final BlockPos DESK_PAD = new BlockPos(17, 1, 36);
    public static final BlockPos FLOOR_DESK_PAD = new BlockPos(23, 1, 23);
    /** Front of the building, under the canopy: where visitors without a keycard are shown out. */
    public static final BlockPos FRONT_STEPS = new BlockPos(20, 1, SIZE + 1);
    /** Landing pads on the dockyard deck (deck surface is floor 2's slab). */
    public static final List<BlockPos> LANDING_PADS = List.of(
            new BlockPos(46, FLOOR_HEIGHT + 1, 15), new BlockPos(46, FLOOR_HEIGHT + 1, 25), new BlockPos(54, FLOOR_HEIGHT + 1, 20));

    private static final int CORE_MIN = 18;
    private static final int CORE_MAX = 22;
    private static final int[] DESK_X = {3, 7, 11, 15, 23, 27, 31, 35};
    private static final int[] DESK_Z = {3, 7, 11, 25, 29, 33};

    /** The glass security line across the lobby. Everything south of it on floor 1 is public. */
    public static final int SECURITY_Z = 29;
    // Cafeteria, secure side of floor 1.
    private static final int CAFE_MAX_X = 16;
    private static final int CAFE_MIN_Z = 15;
    private static final int[] DISPENSER_X = {4, 8, 12};
    // Dockyard annex east of the tower.
    private static final int DOCK_MIN_X = SIZE;
    private static final int DOCK_MAX_X = SITE_MAX_X;
    private static final int DOCK_MIN_Z = 10;
    private static final int DOCK_MAX_Z = 30;
    private static final int DOCK_DOOR_Z = 21;
    // Fire escape on the north wall.
    private static final int ESC_MIN_X = 3;
    private static final int ESC_MAX_X = 9;
    private static final int ESC_LADDER_X = 5;
    private static final int ESC_DOOR_X = 6;
    // Entrance canopy.
    private static final int CANOPY_MIN_X = 16;
    private static final int CANOPY_MAX_X = 24;

    private TowerLayout() {}

    public static int floorBaseY(int floor) {
        return (floor - 1) * FLOOR_HEIGHT;
    }

    /** Relative positions of the desk computers on a floor. */
    public static List<BlockPos> desks(int floor) {
        List<BlockPos> out = new ArrayList<>();
        int y = floorBaseY(floor) + 2;
        for (int ux : DESK_X) {
            for (int uz : DESK_Z) {
                if (hasDeskUnit(floor, ux, uz)) {
                    out.add(new BlockPos(ux + 1, y, uz + 1));
                }
            }
        }
        return out;
    }

    /** Where to stand to sit at a tower desk: on its chair, one block south and one down. */
    public static BlockPos chairFor(BlockPos desk) {
        return desk.offset(0, -1, 1);
    }

    private static boolean hasDeskUnit(int floor, int ux, int uz) {
        if (floor == 1) {
            if (uz >= SECURITY_Z) return false;           // public lobby
            return !(uz == 25 && ux <= 15);               // cafeteria
        }
        return !((ux == 31 || ux == 35) && (uz == 3 || uz == 7)); // meeting room
    }

    /**
     * Whether a spot needs a keycard: inside the tower's walls, on a built floor, and not the public part of the
     * lobby. {@code dy} is relative to the origin.
     */
    public static boolean isSecure(int x, int dy, int z, int builtFloors) {
        if (x < 1 || z < 1 || x > SIZE - 2 || z > SIZE - 2) return false;
        if (dy < 0 || dy >= builtFloors * FLOOR_HEIGHT) return false;
        return dy >= FLOOR_HEIGHT || z < SECURITY_Z;
    }

    private static boolean inCore(int x, int z) {
        return x >= CORE_MIN && x <= CORE_MAX && z >= CORE_MIN && z <= CORE_MAX;
    }

    public static boolean inFootprint(int x, int z) {
        return x >= 0 && z >= 0 && x < SIZE && z < SIZE;
    }

    private static boolean onOuterWall(int x, int z) {
        return x == 0 || z == 0 || x == SIZE - 1 || z == SIZE - 1;
    }

    private static boolean inDock(int x, int z) {
        return x >= DOCK_MIN_X && x <= DOCK_MAX_X && z >= DOCK_MIN_Z && z <= DOCK_MAX_Z;
    }

    private static boolean inEscape(int x, int z) {
        return x >= ESC_MIN_X && x <= ESC_MAX_X && z >= SITE_MIN_Z && z < 0;
    }

    private static boolean inCanopy(int x, int z) {
        return x >= CANOPY_MIN_X && x <= CANOPY_MAX_X && z >= SIZE && z <= SITE_MAX_Z;
    }

    /** Columns that get a stone-brick foundation poured under them. */
    public static boolean hasFoundation(int x, int z) {
        return inFootprint(x, z) || inDock(x, z) || inEscape(x, z) || inCanopy(x, z);
    }

    /**
     * The block for relative (x, dy, z) of the site on {@code floor}, dy 0..4, or null where the site leaves the
     * world alone (outside the tower and its attachments).
     */
    @Nullable
    public static BlockState siteBlock(int floor, int x, int dy, int z) {
        if (inFootprint(x, z)) return floorBlock(floor, x, dy, z);
        if (inEscape(x, z)) return fireEscape(floor, x, dy, z);
        if (inDock(x, z)) {
            if (floor == 1) return hangar(x, dy, z);
            if (floor == 2) return deck(x, dy, z);
            return null;
        }
        if (inCanopy(x, z) && floor == 1) return canopy(x, dy, z);
        return null;
    }

    /** The roof layer above {@code topFloor} at site position (x, dy, z), dy 0..2, or null to leave the world alone. */
    @Nullable
    public static BlockState siteRoofBlock(int x, int dy, int z) {
        if (inFootprint(x, z)) return roofBlock(x, dy, z);
        if (inEscape(x, z)) {
            // The fire escape's ladder comes up to a roof landing with a gap in the parapet.
            if (x == ESC_LADDER_X && z == -1 && dy <= 1) return ladder(Direction.NORTH);
            if (dy == 0) return Blocks.SMOOTH_STONE.defaultBlockState();
            if (dy == 1) return escapeRailing(x, z);
            return Blocks.AIR.defaultBlockState();
        }
        return null;
    }

    /** The block for relative (x, dy, z) on {@code floor}, dy 0..4, inside the 41 x 41 tower. Never null. */
    public static BlockState floorBlock(int floor, int x, int dy, int z) {
        if (onOuterWall(x, z)) {
            return outerWall(floor, x, dy, z);
        }
        if (inCore(x, z)) {
            return core(floor, x, dy, z);
        }
        if (dy == 0) {
            return floorSurface(floor, x, z);
        }
        if (dy == 4) {
            boolean light = x % 6 == 2 && z % 6 == 2;
            return light ? Blocks.SEA_LANTERN.defaultBlockState() : Blocks.WHITE_CONCRETE.defaultBlockState();
        }
        BlockState furniture = furniture(floor, x, dy, z);
        if (furniture != null) {
            return furniture;
        }
        if (dy == 1 && floor > 1) {
            return carpet(floor, x, z);
        }
        return Blocks.AIR.defaultBlockState();
    }

    private static BlockState floorSurface(int floor, int x, int z) {
        if (floor > 1) return Blocks.SMOOTH_STONE.defaultBlockState();
        if (z > SECURITY_Z) {
            // Public lobby: quartz, with a darker runner from the front door to reception.
            if (x >= 19 && x <= 21 && z > TERMINAL.getZ()) return Blocks.POLISHED_ANDESITE.defaultBlockState();
            return Blocks.SMOOTH_QUARTZ.defaultBlockState();
        }
        if (inCafeteria(x, z)) {
            return (x + z) % 2 == 0 ? Blocks.WHITE_CONCRETE.defaultBlockState() : Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
        }
        return Blocks.POLISHED_ANDESITE.defaultBlockState();
    }

    private static BlockState outerWall(int floor, int x, int dy, int z) {
        boolean corner = (x == 0 || x == SIZE - 1) && (z == 0 || z == SIZE - 1);
        int along = (x == 0 || x == SIZE - 1) ? z : x;
        boolean pillar = corner || along % 5 == 0;
        // Front door: 3 wide, 3 tall, middle of the south wall, lobby only.
        if (floor == 1 && z == SIZE - 1 && x >= 19 && x <= 21 && dy >= 1 && dy <= 3) {
            return Blocks.AIR.defaultBlockState();
        }
        // Dockyard doors: the hangar on floor 1, the landing deck on floor 2. Both need a card.
        if ((floor == 1 || floor == 2) && x == SIZE - 1) {
            if (z == DOCK_DOOR_Z && (dy == 1 || dy == 2)) return ironDoor(Direction.WEST, dy == 1);
            if (z == DOCK_DOOR_Z + 1 && dy == 2) return reader(Direction.EAST, 1);
        }
        // Fire exit: an iron door with a button on the inside only, so it opens outward and never inward.
        if (z == 0 && x == ESC_DOOR_X) {
            if (dy == 1 || dy == 2) return ironDoor(Direction.SOUTH, dy == 1);
            if (dy == 3) return Blocks.RED_STAINED_GLASS.defaultBlockState();
        }
        // A scanner on the fire escape side, so a keycard (this floor's clearance) lets you back in from outside.
        if (z == 0 && x == ESC_DOOR_X + 1 && dy == 2) return reader(Direction.NORTH, Math.max(1, Math.min(12, floor)));
        if (pillar) {
            return Blocks.WHITE_CONCRETE.defaultBlockState();
        }
        if (dy == 2 || dy == 3) {
            return Blocks.GLASS.defaultBlockState();
        }
        // The company's colors run round the building above the lobby windows.
        if (floor == 1 && dy == 4) {
            return Blocks.LIGHT_BLUE_CONCRETE.defaultBlockState();
        }
        return Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
    }

    /** The middle 5 x 5: a stairwell with a ladder running the full height of the tower. */
    private static BlockState core(int floor, int x, int dy, int z) {
        boolean wall = x == CORE_MIN || x == CORE_MAX || z == CORE_MIN || z == CORE_MAX;
        if (wall) {
            // Doorway on the south side: an iron door with a keycard reader beside it. Each floor's reader asks for
            // clearance equal to the floor, so employees can reach their own floor and the ones below it.
            if (z == CORE_MAX && x == 20 && (dy == 1 || dy == 2)) {
                return ironDoor(Direction.NORTH, dy == 1);
            }
            if (z == CORE_MAX && x == 21 && dy == 2) {
                return reader(Direction.SOUTH, Math.max(1, Math.min(12, floor)));
            }
            // A band of company blue at eye level on the elevator lobby walls.
            if (dy == 3) return Blocks.LIGHT_BLUE_CONCRETE.defaultBlockState();
            return Blocks.SMOOTH_STONE.defaultBlockState();
        }
        // An elevator pad in the shaft's south-east corner of every floor (jump to go up, sneak to go down).
        if (dy == 0 && x == 21 && z == 21) {
            return ModBlocks.ELEVATOR.get().defaultBlockState();
        }
        // Inside the shaft. The lobby has a solid floor; higher floors have a hole for the ladder.
        if (dy == 0 && floor == 1) {
            return Blocks.SMOOTH_STONE.defaultBlockState();
        }
        if (x == 20 && z == CORE_MIN + 1) {
            return ladder(Direction.SOUTH);
        }
        return Blocks.AIR.defaultBlockState();
    }

    @Nullable
    private static BlockState furniture(int floor, int x, int dy, int z) {
        // Desk units: 3 x 3, partition behind and at the sides, computer on a desk, chair in front.
        for (int ux : DESK_X) {
            if (x < ux || x > ux + 2) continue;
            for (int uz : DESK_Z) {
                if (z < uz || z > uz + 2 || !hasDeskUnit(floor, ux, uz)) continue;
                int lx = x - ux;
                int lz = z - uz;
                if (lz == 0 || ((lx == 0 || lx == 2) && lz == 1)) {
                    return dy <= 2 ? Blocks.LIGHT_GRAY_WOOL.defaultBlockState() : null;
                }
                if (lx == 1 && lz == 1) {
                    if (dy == 1) return Blocks.STRIPPED_BIRCH_WOOD.defaultBlockState();
                    if (dy == 2) return ModBlocks.DESK_COMPUTER.get().defaultBlockState()
                            .setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH);
                    return null;
                }
                if (lx == 1 && lz == 2 && dy == 1) {
                    return chair(Direction.SOUTH);
                }
                return null;
            }
        }
        // The fire exit's push button, on the pillar beside the door.
        if (z == 1 && x == ESC_DOOR_X - 1 && dy == 2) {
            return Blocks.STONE_BUTTON.defaultBlockState().setValue(ButtonBlock.FACE, AttachFace.WALL)
                    .setValue(ButtonBlock.FACING, Direction.SOUTH);
        }
        if (floor == 1) {
            if (z >= SECURITY_Z) return lobby(x, dy, z);
            if (inCafeteria(x, z)) return cafeteria(x, dy, z);
        } else {
            BlockState amenity = upperFloorAmenity(floor, x, dy, z);
            if (amenity != null) return amenity;
        }
        // Water coolers in the middle band, and some plants.
        if (dy == 1 && z == 20) {
            if (x == 5 || x == 35) return Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3);
            if (x == 2 || x == SIZE - 3) return Blocks.POTTED_FERN.defaultBlockState();
        }
        return null;
    }

    // ---------------------------------------------------------------- floor 1

    /** The public half of the lobby, and the security line itself. */
    @Nullable
    private static BlockState lobby(int x, int dy, int z) {
        if (z == SECURITY_Z) {
            // Security door with a clearance-1 reader: every employee's card opens it, visitors stay out front.
            if (x == 20 && dy <= 2) return ironDoor(Direction.NORTH, dy == 1);
            if (x == 21 && dy == 2) return reader(Direction.SOUTH, 1);
            if (x % 5 == 0) return Blocks.WHITE_CONCRETE.defaultBlockState();
            return Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState();
        }
        // Reception desk with the hiring terminal on it.
        if (z == TERMINAL.getZ() && x >= 17 && x <= 23) {
            if (dy == 1) return Blocks.SMOOTH_QUARTZ.defaultBlockState();
            if (dy == 2 && x == TERMINAL.getX()) return ModBlocks.HIRING_TERMINAL.get().defaultBlockState()
                    .setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH);
            if (dy == 2 && x == 22) return ModBlocks.TERRITORY_TERMINAL.get().defaultBlockState()
                    .setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH);
            if (dy == 2 && (x == 17 || x == 23)) return Blocks.POTTED_AZALEA.defaultBlockState();
            return null;
        }
        // The Staff Directory, on the security glass beside reception.
        if (dy == com.middlemanagement.office.CoworkerService.BOARD.getY() && x == com.middlemanagement.office.CoworkerService.BOARD.getX()
                && z == com.middlemanagement.office.CoworkerService.BOARD.getZ()) {
            return ModBlocks.STAFF_DIRECTORY.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH);
        }
        if (dy == 1) {
            if (x == com.middlemanagement.machine.TransitPadBlock.LOBBY_PAD.getX()
                    && z == com.middlemanagement.machine.TransitPadBlock.LOBBY_PAD.getZ()) {
                return ModBlocks.TRANSIT_PAD.get().defaultBlockState();
            }
            if (x == DESK_PAD.getX() && z == DESK_PAD.getZ()) return ModBlocks.DESK_PAD.get().defaultBlockState();
            // Filing cabinets on the west and east walls.
            if (z == 30 && (x == 1 || x == SIZE - 2)) {
                return ModBlocks.FILING_CABINET.get().defaultBlockState()
                        .setValue(HorizontalDirectionalBlock.FACING, x == 1 ? Direction.EAST : Direction.WEST);
            }
            // Plants along the glass and in the corners.
            if (z == 30 && (x == 3 || x == 13 || x == 27 || x == 37)) return Blocks.POTTED_FERN.defaultBlockState();
            if (z == 38 && (x == 2 || x == SIZE - 3)) return Blocks.POTTED_FERN.defaultBlockState();
        }
        // West: a fountain with benches facing it.
        BlockState fountain = fountain(x - 8, dy, z - 35);
        if (fountain != null) return fountain;
        if (dy == 1 && x == 4 && z >= 34 && z <= 36) return chair(Direction.WEST);
        // East: a waiting area, two rows of seats facing each other over low tables.
        if (dy == 1 && z >= 34 && z <= 36) {
            if (x == 31) return chair(Direction.WEST);
            if (x == 33 || x == 34) return tableTop(Blocks.SPRUCE_SLAB);
            if (x == 36) return chair(Direction.EAST);
        }
        return null;
    }

    @Nullable
    private static BlockState fountain(int fx, int dy, int fz) {
        int r = Math.max(Math.abs(fx), Math.abs(fz));
        if (r > 2 || dy > 3) return null;
        if (fx == 0 && fz == 0) {
            if (dy <= 2) return Blocks.QUARTZ_PILLAR.defaultBlockState();
            return Blocks.LANTERN.defaultBlockState();
        }
        if (dy != 1) return null;
        return r == 2 ? Blocks.POLISHED_DIORITE.defaultBlockState() : Blocks.WATER.defaultBlockState();
    }

    private static boolean inCafeteria(int x, int z) {
        return x >= 1 && x <= CAFE_MAX_X && z >= CAFE_MIN_Z && z < SECURITY_Z;
    }

    /** Floor 1's cafeteria: a serving counter with the Goop dispensers, and tables. */
    @Nullable
    private static BlockState cafeteria(int x, int dy, int z) {
        if (z == CAFE_MIN_Z) {
            // Back wall, with the company stripe and a menu board.
            if (dy == 3) return Blocks.LIGHT_BLUE_CONCRETE.defaultBlockState();
            if (dy == 2 && x >= 6 && x <= 10) return Blocks.BLACK_CONCRETE.defaultBlockState();
            return Blocks.WHITE_CONCRETE.defaultBlockState();
        }
        if (x == CAFE_MAX_X) {
            // Glass partition along the corridor, with a wide opening.
            if (z == 22 || z == 23) return null;
            return Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState();
        }
        if (z == CAFE_MIN_Z + 1 && x >= 2 && x <= 14 && dy == 1) {
            for (int dx : DISPENSER_X) {
                if (x == dx) return ModBlocks.GOOP_DISPENSER.get().defaultBlockState()
                        .setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH);
            }
            if (x == 14) return Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3);
            if (x == 2) return ModBlocks.VENDING_MACHINE.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH);
            return Blocks.SMOOTH_QUARTZ.defaultBlockState();
        }
        if (dy != 1) return null;
        // Two rows of tables, three seats a side.
        for (int tz : new int[] {20, 25}) {
            boolean tableX = (x >= 4 && x <= 6) || (x >= 10 && x <= 12);
            if (!tableX) continue;
            if (z == tz) return tableTop(Blocks.DARK_OAK_SLAB);
            if (z == tz - 1) return chair(Direction.NORTH);
            if (z == tz + 1) return chair(Direction.SOUTH);
        }
        if ((x == 2 || x == 14) && z == 28) return Blocks.POTTED_FERN.defaultBlockState();
        BlockState note = EmployeeNotes.lecternAt(1, x, z);
        if (note != null) return note;
        return null;
    }

    // ---------------------------------------------------------------- floors 2+

    @Nullable
    private static BlockState upperFloorAmenity(int floor, int x, int dy, int z) {
        if (dy == 1 && x == FLOOR_DESK_PAD.getX() && z == FLOOR_DESK_PAD.getZ()) return ModBlocks.DESK_PAD.get().defaultBlockState();
        // Meeting room in the north-east corner: glass walls, a long table, a screen.
        if (x >= 30 && z <= 10) {
            if (x == 30 || z == 10) {
                if (x == 30 && z == 10) return Blocks.WHITE_CONCRETE.defaultBlockState();
                if (x == 30 && (z == 5 || z == 6) && dy <= 2) return Blocks.AIR.defaultBlockState();
                return Blocks.LIGHT_GRAY_STAINED_GLASS.defaultBlockState();
            }
            if (z == 1 && x >= 33 && x <= 36 && (dy == 2 || dy == 3)) return Blocks.BLACK_CONCRETE.defaultBlockState();
            if (dy == 1) {
                if (x >= 33 && x <= 36 && z >= 4 && z <= 6) return tableTop(Blocks.DARK_OAK_SLAB);
                if (x >= 33 && x <= 36 && z == 3) return chair(Direction.NORTH);
                if (x >= 33 && x <= 36 && z == 7) return chair(Direction.SOUTH);
                if (z >= 4 && z <= 6 && x == 32) return chair(Direction.WEST);
                if (z >= 4 && z <= 6 && x == 37) return chair(Direction.EAST);
                if (x == 38 && z == 9) return Blocks.POTTED_AZALEA.defaultBlockState();
                BlockState note = EmployeeNotes.lecternAt(floor, x, z);
                if (note != null) return note;
                return Blocks.GRAY_CARPET.defaultBlockState();
            }
            return Blocks.AIR.defaultBlockState();
        }
        // Kitchenette on the east wall: counter, sink, "microwave", fridge, cupboards.
        if (x == SIZE - 2 && z >= 15 && z <= 23) {
            if (z == 23) return dy <= 2 ? Blocks.IRON_BLOCK.defaultBlockState() : null;
            if (dy == 1) {
                if (z == 17) return Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3);
                if (z == 19) return Blocks.SMOKER.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.WEST);
                if (z == 21) return ModBlocks.VENDING_MACHINE.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.WEST);
                return Blocks.SMOOTH_QUARTZ.defaultBlockState();
            }
            if (dy == 3) return Blocks.SPRUCE_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.FACING, Direction.WEST)
                    .setValue(TrapDoorBlock.OPEN, true).setValue(TrapDoorBlock.HALF, Half.TOP);
            return null;
        }
        // Reading lounge on the west wall: shelves, two sofas, coffee tables, and a lectern with a note someone left.
        if (dy == 1) {
            BlockState note = EmployeeNotes.lecternAt(floor, x, z);
            if (note != null) return note;
            if (x == 2 && z == 20) return Blocks.AIR.defaultBlockState(); // room to stand at the lectern
        }
        if (x == 1 && z >= 15 && z <= 24 && z != 20 && dy <= 2) return ModBlocks.COMPANY_BOOKSHELF.get().defaultBlockState();
        if (dy == 1 && x == 2 && ((z >= 16 && z <= 18) || (z >= 22 && z <= 24))) return chair(Direction.WEST);
        if (dy == 1 && x == 4 && (z == 17 || z == 23)) return tableTop(Blocks.SPRUCE_SLAB);
        return null;
    }

    private static BlockState carpet(int floor, int x, int z) {
        if (floor >= 12) return Blocks.RED_CARPET.defaultBlockState();
        if (floor >= 9) return Blocks.BLUE_CARPET.defaultBlockState();
        if (floor >= 7) return Blocks.LIGHT_GRAY_CARPET.defaultBlockState();
        // Office yellow-beige, slightly the wrong color, with a gray walkway round the core.
        if (x >= CORE_MIN - 2 && x <= CORE_MAX + 2 && z >= CORE_MIN - 2 && z <= CORE_MAX + 2) {
            return Blocks.LIGHT_GRAY_CARPET.defaultBlockState();
        }
        return Blocks.YELLOW_CARPET.defaultBlockState();
    }

    // ---------------------------------------------------------------- attachments

    /** Fire escape: a landing on every floor, railings, and one ladder down the outside of the north wall. */
    private static BlockState fireEscape(int floor, int x, int dy, int z) {
        boolean ladderColumn = x == ESC_LADDER_X && z == -1;
        if (floor == 1) {
            // Ground level: a solid landing, the ladder starts above it.
            if (dy == 0) return Blocks.POLISHED_ANDESITE.defaultBlockState();
            if (ladderColumn) return ladder(Direction.NORTH);
            return Blocks.AIR.defaultBlockState();
        }
        if (ladderColumn) return ladder(Direction.NORTH);
        if (dy == 0) return Blocks.SMOOTH_STONE_SLAB.defaultBlockState();
        if (dy == 1) return escapeRailing(x, z);
        return Blocks.AIR.defaultBlockState();
    }

    private static BlockState escapeRailing(int x, int z) {
        boolean northEdge = z == SITE_MIN_Z;
        boolean sideEdge = x == ESC_MIN_X || x == ESC_MAX_X;
        if (!northEdge && !sideEdge) return Blocks.AIR.defaultBlockState();
        return bars(sideEdge && !(northEdge), northEdge && !sideEdge, northEdge && sideEdge, x == ESC_MIN_X);
    }

    /** Ground floor of the dockyard: a hangar open to the east, with bays marked out and cargo stacked by the walls. */
    private static BlockState hangar(int x, int dy, int z) {
        boolean sideWall = z == DOCK_MIN_Z || z == DOCK_MAX_Z;
        boolean endWall = x == DOCK_MAX_X;
        boolean pillar = (sideWall && x % 5 == 0) || (endWall && z % 5 == 0) || (sideWall && endWall);
        if (dy == 0) {
            if (!sideWall && !endWall && (z == 15 || z == 25 || x == 49)) return Blocks.YELLOW_CONCRETE.defaultBlockState();
            return Blocks.GRAY_CONCRETE.defaultBlockState();
        }
        if (dy == 4) {
            if (!sideWall && !endWall && x % 6 == 2 && z % 6 == 2) return Blocks.SEA_LANTERN.defaultBlockState();
            return pillar ? Blocks.WHITE_CONCRETE.defaultBlockState() : Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
        }
        if (pillar) return Blocks.WHITE_CONCRETE.defaultBlockState();
        if (sideWall) return dy == 3 ? Blocks.LIGHT_BLUE_CONCRETE.defaultBlockState() : Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
        if (endWall) return Blocks.AIR.defaultBlockState(); // the hangar mouth
        // Cargo against the side walls.
        boolean cargo = (x >= 42 && x <= 45) && (z == DOCK_MIN_Z + 1 || z == DOCK_MAX_Z - 1);
        if (cargo && dy <= (x % 2 == 0 ? 2 : 1)) return Blocks.BARREL.defaultBlockState();
        if (dy == 3 && (x == 47 || x == 53) && (z == 13 || z == 27)) return Blocks.CHAIN.defaultBlockState();
        return Blocks.AIR.defaultBlockState();
    }

    /** The hangar's roof is the landing deck, level with floor 2, where company ships set down. */
    private static BlockState deck(int x, int dy, int z) {
        boolean edge = z == DOCK_MIN_Z || z == DOCK_MAX_Z || x == DOCK_MAX_X;
        boolean corner = (z == DOCK_MIN_Z || z == DOCK_MAX_Z) && (x == DOCK_MIN_X || x == DOCK_MAX_X);
        if (dy == 0) {
            for (BlockPos pad : LANDING_PADS) {
                int r = Math.max(Math.abs(x - pad.getX()), Math.abs(z - pad.getZ()));
                if (r == 0) return Blocks.SEA_LANTERN.defaultBlockState();
                if (r == 2) return Blocks.YELLOW_CONCRETE.defaultBlockState();
                if (r == 1) return Blocks.BLACK_CONCRETE.defaultBlockState();
            }
            return Blocks.GRAY_CONCRETE.defaultBlockState();
        }
        if (corner) {
            if (dy == 1) return Blocks.SMOOTH_QUARTZ.defaultBlockState();
            if (dy == 2) return Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, Direction.UP);
            return Blocks.AIR.defaultBlockState();
        }
        if (dy == 1 && edge) {
            boolean alongX = z == DOCK_MIN_Z || z == DOCK_MAX_Z;
            return bars(!alongX, alongX, false, false);
        }
        // A few crates waiting to be loaded.
        if (dy == 1 && x == 42 && (z == 12 || z == 28)) return Blocks.BARREL.defaultBlockState();
        return Blocks.AIR.defaultBlockState();
    }

    /** Entrance: a quartz canopy on two pillars, a path to the door, lanterns, and planters. */
    private static BlockState canopy(int x, int dy, int z) {
        boolean pillar = (x == 17 || x == 23) && z == SITE_MAX_Z;
        if (dy == 0) return Blocks.POLISHED_ANDESITE.defaultBlockState();
        if (dy == 4) return Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState();
        if (pillar) return Blocks.QUARTZ_PILLAR.defaultBlockState();
        if (dy == 3 && (x == 18 || x == 22) && z == SIZE + 1) return Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        if (dy == 1 && (x == CANOPY_MIN_X || x == CANOPY_MAX_X) && z == SIZE) return Blocks.POTTED_AZALEA.defaultBlockState();
        return Blocks.AIR.defaultBlockState();
    }

    // ---------------------------------------------------------------- small helpers

    private static BlockState ironDoor(Direction facing, boolean lower) {
        return Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING, facing)
                .setValue(DoorBlock.HALF, lower ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER);
    }

    private static BlockState reader(Direction facing, int clearance) {
        return ModBlocks.KEYCARD_READER.get().defaultBlockState()
                .setValue(HorizontalDirectionalBlock.FACING, facing)
                .setValue(com.middlemanagement.keycard.KeycardReaderBlock.CLEARANCE, clearance);
    }

    private static BlockState ladder(Direction facing) {
        return Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, facing);
    }

    /** A seat: a stair whose back faces {@code back}. */
    private static BlockState chair(Direction back) {
        return Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, back);
    }

    private static BlockState tableTop(net.minecraft.world.level.block.Block slab) {
        return slab.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
    }

    /**
     * Iron bars with their connections set up front (world generation doesn't run neighbour updates, so bars placed
     * bare would stand as lone posts).
     */
    private static BlockState bars(boolean northSouth, boolean eastWest, boolean corner, boolean westSide) {
        BlockState s = Blocks.IRON_BARS.defaultBlockState();
        if (corner) {
            return s.setValue(CrossCollisionBlock.SOUTH, true)
                    .setValue(westSide ? CrossCollisionBlock.EAST : CrossCollisionBlock.WEST, true);
        }
        if (northSouth) s = s.setValue(CrossCollisionBlock.NORTH, true).setValue(CrossCollisionBlock.SOUTH, true);
        if (eastWest) s = s.setValue(CrossCollisionBlock.EAST, true).setValue(CrossCollisionBlock.WEST, true);
        return s;
    }

    /** The roof above the top floor: a solid slab and a low parapet, sitting where the next floor will go. */
    public static BlockState roofBlock(int x, int dy, int z) {
        if (dy == 0) return Blocks.SMOOTH_STONE.defaultBlockState();
        if (dy == 1 && onOuterWall(x, z)) {
            // A gap where the fire escape reaches the roof.
            if (z == 0 && (x == ESC_DOOR_X || x == ESC_DOOR_X + 1)) return Blocks.AIR.defaultBlockState();
            return (x + z) % 5 == 0 ? Blocks.WHITE_CONCRETE.defaultBlockState() : Blocks.SMOOTH_QUARTZ.defaultBlockState();
        }
        // A couple of air-conditioning units.
        if ((dy == 1 || dy == 2) && z >= 8 && z <= 10 && ((x >= 6 && x <= 8) || (x >= 32 && x <= 34))) {
            return Blocks.IRON_BLOCK.defaultBlockState();
        }
        return Blocks.AIR.defaultBlockState();
    }

    /** Calls {@code out} for every block of {@code floor} across the whole site, bottom layer first. Positions are relative. */
    public static void forEachFloorBlock(int floor, BiConsumer<BlockPos, BlockState> out) {
        int base = floorBaseY(floor);
        for (int dy = 0; dy < FLOOR_HEIGHT; dy++) {
            for (int x = SITE_MIN_X; x <= SITE_MAX_X; x++) {
                for (int z = SITE_MIN_Z; z <= SITE_MAX_Z; z++) {
                    BlockState state = siteBlock(floor, x, dy, z);
                    if (state != null) out.accept(new BlockPos(x, base + dy, z), state);
                }
            }
        }
    }

    /** Calls {@code out} for every block of the roof sitting on top of {@code topFloor}. */
    public static void forEachRoofBlock(int topFloor, BiConsumer<BlockPos, BlockState> out) {
        int base = floorBaseY(topFloor + 1);
        for (int dy = 0; dy < 3; dy++) {
            for (int x = SITE_MIN_X; x <= SITE_MAX_X; x++) {
                for (int z = SITE_MIN_Z; z <= SITE_MAX_Z; z++) {
                    BlockState state = siteRoofBlock(x, dy, z);
                    if (state != null) out.accept(new BlockPos(x, base + dy, z), state);
                }
            }
        }
    }

    /** The block the company builds at a spot in the tower's footprint, any layer from the ground to the roof. */
    public static BlockState shellBlock(int x, int y, int z, int floors) {
        int roof = floorBaseY(floors + 1);
        return y >= roof ? roofBlock(x, y - roof, z) : floorBlock(y / FLOOR_HEIGHT + 1, x, y % FLOOR_HEIGHT, z);
    }

    /**
     * What a fortified tower wears at an outside wall spot, or {@code plain} where nothing changes: deepslate ribs,
     * smoked glass, a light in every corner post, and a lit crown with a mast at each corner. Common blocks only, since
     * employees can take them down.
     */
    public static BlockState armored(BlockState plain, int x, int y, int z, int floors) {
        boolean corner = (x == 0 || x == SIZE - 1) && (z == 0 || z == SIZE - 1);
        int dy = y - floorBaseY(floors + 1);
        if (corner && dy == 2) return Blocks.END_ROD.defaultBlockState();
        if (corner && dy < 0 && (y % FLOOR_HEIGHT == 2 || y % FLOOR_HEIGHT == 3)) return Blocks.SEA_LANTERN.defaultBlockState();
        if (dy == 1 && plain.is(Blocks.WHITE_CONCRETE)) return Blocks.SEA_LANTERN.defaultBlockState();
        if (plain.is(Blocks.WHITE_CONCRETE) || plain.is(Blocks.SMOOTH_QUARTZ)) return Blocks.POLISHED_DEEPSLATE.defaultBlockState();
        if (plain.is(Blocks.LIGHT_GRAY_CONCRETE)) return Blocks.GRAY_CONCRETE.defaultBlockState();
        if (plain.is(Blocks.GLASS)) return Blocks.GRAY_STAINED_GLASS.defaultBlockState();
        return plain;
    }

    /** Height of the whole tower with {@code floors} floors, roof included. */
    public static int height(int floors) {
        return floors * FLOOR_HEIGHT + 3;
    }
}
