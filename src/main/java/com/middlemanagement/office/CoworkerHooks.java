package com.middlemanagement.office;

import com.middlemanagement.worldgen.TowerData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

/** Where incidents meet the coworkers. */
final class CoworkerHooks {
    private CoworkerHooks() {}

    @Nullable
    static IncidentService.Recipient packageRecipient(ServerLevel level, TowerData.Tower tower, RandomSource random) {
        return CoworkerService.packageRecipient(level, tower, random);
    }

    static void delivered(ServerPlayer from, LivingEntity to) {
        if (to instanceof CoworkerEntity coworker) CoworkerService.delivered(from, coworker);
    }
}
