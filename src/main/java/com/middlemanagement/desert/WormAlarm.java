package com.middlemanagement.desert;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;

/**
 * Desert villages fear the worm: while a big worm is within {@link #RANGE} blocks, villagers act as if the bell has
 * rung and run indoors, the same as in a raid.
 */
public final class WormAlarm {
    public static final double RANGE = 48;

    private WormAlarm() {}

    /** Call every so often from a worm's tick. Returns how many villagers took cover. */
    public static int sound(Entity worm) {
        if (!(worm.level() instanceof ServerLevel level)) return 0;
        int n = 0;
        for (Villager v : level.getEntitiesOfClass(Villager.class, worm.getBoundingBox().inflate(RANGE))) {
            v.getBrain().setMemory(MemoryModuleType.HEARD_BELL_TIME, level.getGameTime());
            n++;
        }
        return n;
    }
}
