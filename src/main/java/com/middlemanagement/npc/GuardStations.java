package com.middlemanagement.npc;

import com.middlemanagement.worldgen.TowerLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Fixed posts for tower guards, filled in order as a tower takes on more guards. Each guard keeps its post for good,
 * walks back to it after every fight, and stands there facing the same way.
 */
public final class GuardStations {
    /** A post relative to the tower origin; {@code floors} = how many floors must be built before it's used. */
    public record Station(BlockPos local, Direction facing, int floors) {}

    public static final List<Station> STATIONS;

    static {
        int f2 = TowerLayout.FLOOR_HEIGHT + 1;
        List<Station> s = new ArrayList<>();
        s.add(new Station(new BlockPos(18, 1, TowerLayout.SIZE + 1), Direction.SOUTH, 0));   // front steps, under the lanterns
        s.add(new Station(new BlockPos(22, 1, TowerLayout.SIZE + 1), Direction.SOUTH, 0));
        s.add(new Station(new BlockPos(18, 1, TowerLayout.SECURITY_Z - 1), Direction.SOUTH, 0)); // behind the security glass
        s.add(new Station(new BlockPos(22, 1, TowerLayout.SECURITY_Z - 1), Direction.SOUTH, 0));
        s.add(new Station(new BlockPos(44, 1, 22), Direction.EAST, 0));                       // dockyard hangar
        s.add(new Station(new BlockPos(9, 1, 22), Direction.EAST, 0));                        // cafeteria
        s.add(new Station(new BlockPos(50, f2, 20), Direction.EAST, 2));                     // landing deck
        s.add(new Station(new BlockPos(7, 1, -2), Direction.NORTH, 0));                       // foot of the fire escape
        for (int floor = 2; floor <= TowerLayout.MAX_FLOORS; floor++) {                       // one by each floor's core
            s.add(new Station(new BlockPos(25, (floor - 1) * TowerLayout.FLOOR_HEIGHT + 1, 24), Direction.WEST, floor));
        }
        STATIONS = List.copyOf(s);
    }

    private GuardStations() {}

    /** Where a post really is in this tower: the spot itself or the nearest place to stand within 3 blocks. */
    @Nullable
    public static BlockPos resolve(ServerLevel level, BlockPos origin, Station station) {
        BlockPos want = origin.offset(station.local());
        for (int dy : new int[]{0, 1, -1}) {
            for (int r = 0; r <= 3; r++) {
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                        BlockPos p = want.offset(dx, dy, dz);
                        if (standable(level, p)) return p;
                    }
                }
            }
        }
        return null;
    }

    static boolean standable(ServerLevel level, BlockPos p) {
        if (!level.isLoaded(p)) return false;
        BlockPos below = p.below();
        return level.getBlockState(p).getCollisionShape(level, p).isEmpty()
                && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()
                && level.getFluidState(p).isEmpty()
                && level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
    }
}
