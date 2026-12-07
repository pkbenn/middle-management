package com.middlemanagement.outreach;

import com.middlemanagement.career.TaskTracker;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import org.jetbrains.annotations.Nullable;

/** What counts as "in a village": within 48 blocks of a bell, or inside a generated village. */
public final class Villages {
    public static final int RADIUS = 48;

    private Villages() {}

    public static boolean inVillage(ServerLevel level, BlockPos pos) {
        return bell(level, pos) != null || TaskTracker.inPlace(level, pos, "structure:#minecraft:village");
    }

    /** The closest village bell (meeting point) within 48 blocks, or null. */
    @Nullable
    public static BlockPos bell(ServerLevel level, BlockPos pos) {
        return level.getPoiManager().findClosest(type -> type.is(PoiTypes.MEETING), pos, RADIUS, PoiManager.Occupancy.ANY)
                .orElse(null);
    }
}
