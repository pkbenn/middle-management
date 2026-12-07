package com.middlemanagement.npc;

import com.middlemanagement.OfficeConfig;
import com.middlemanagement.department.BarracksService;
import com.middlemanagement.outreach.TerritoryData;
import com.middlemanagement.worldgen.TowerData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Where field employees go after dark (0.6.0, the person's ask: no running around aimlessly half the night). From dusk
 * they head for the nearest company property within {@link #RANGE} blocks: a tower, where they sleep in the Company
 * Barracks if it's open and has a free bunk, or else stay near the front steps; or a partner village or Access Terminal
 * claim, where they stay near the bell or terminal. With no company property near, they go home (vanish) as soon as
 * nobody's watching. At dawn they get up and go back to work.
 */
public final class EmployeeNights {
    private EmployeeNights() {}

    /** Day ticks: about 6:30 PM, when it starts getting dark, to 5:30 AM. */
    public static final int DUSK = 12500, DAWN = 23500;
    /** How far they'll go for company property, and how close they stay to it once there. */
    public static final int RANGE = 160, LINGER = 10;
    /** Where people wait outside a tower: just past the entrance canopy, relative to the origin. */
    public static final BlockPos FRONT_STEPS = new BlockPos(20, 0, 46);

    public static boolean night(Level level) {
        long t = Math.floorMod(level.getDayTime(), 24000L);
        return t >= DUSK && t < DAWN;
    }

    /** A place to spend the night: somewhere to stay near, and the tower if it has a barracks to sleep in. */
    public record Rest(BlockPos centre, @Nullable TowerData.Tower tower) {
        public boolean barracks() {
            return tower != null && BarracksService.done(tower);
        }
    }

    /** The nearest company property within {@link #RANGE} blocks of {@code from}, or null. */
    @Nullable
    public static Rest nearest(ServerLevel level, BlockPos from) {
        Rest best = null;
        double bestD = (double) RANGE * RANGE;
        for (TowerData.Tower t : TowerData.get(level).towers().values()) {
            BlockPos c = OfficeConfig.barracks() && BarracksService.done(t) ? BarracksService.inside(t) : t.origin.offset(FRONT_STEPS);
            double d = c.distSqr(from);
            if (d < bestD) {
                bestD = d;
                best = new Rest(c, t);
            }
        }
        TerritoryData territory = TerritoryData.get(level.getServer());
        for (TerritoryData.Village v : territory.villages) {
            if (v.liberated || !v.dim.equals(level.dimension())) continue;
            double d = v.bell.distSqr(from);
            if (d < bestD) {
                bestD = d;
                best = new Rest(v.bell, null);
            }
        }
        for (TerritoryData.Claim c : territory.claims) {
            if (!c.dim.equals(level.dimension())) continue;
            double d = c.pos.distSqr(from);
            if (d < bestD) {
                bestD = d;
                best = new Rest(c.pos, null);
            }
        }
        return best;
    }
}
