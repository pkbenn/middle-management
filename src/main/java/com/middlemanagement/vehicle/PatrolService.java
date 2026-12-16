package com.middlemanagement.vehicle;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.OfficeConfig;
import com.middlemanagement.npc.GuardEntity;
import com.middlemanagement.npc.GuardService;
import com.middlemanagement.registry.ModEntities;
import com.middlemanagement.worldgen.TowerData;
import com.middlemanagement.worldgen.TowerService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/** Sends ornithopter patrols up over towers that someone is near: now and then, one at a time per tower. */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class PatrolService {
    public static final int CHECK_TICKS = 20 * 60;
    public static final int NEAR = 192;

    private PatrolService() {}

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % CHECK_TICKS != 37 || !OfficeConfig.ornithopterPatrols()) return;
        for (ServerLevel level : event.getServer().getAllLevels()) {
            for (TowerData.Tower tower : TowerService.towers(level)) {
                BlockPos centre = tower.origin.offset(20, 0, 20);
                if (level.random.nextInt(3) != 0) continue;
                if (level.getNearestPlayer(centre.getX(), centre.getY(), centre.getZ(), NEAR, p -> !p.isSpectator()) == null) continue;
                if (!level.getEntitiesOfClass(OrnithopterEntity.class, new AABB(centre).inflate(OrnithopterEntity.ROAM * 2),
                        OrnithopterEntity::isPatrol).isEmpty()) continue;
                launch(level, centre);
            }
        }
    }

    /** Puts a patrol in the air above {@code home} with a crew of four guards aboard. */
    @Nullable
    public static OrnithopterEntity launch(ServerLevel level, BlockPos home) {
        OrnithopterEntity thopter = ModEntities.ORNITHOPTER.get().create(level);
        if (thopter == null) return null;
        int y = Math.max(level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, home.getX(), home.getZ()), home.getY()) + 24;
        thopter.moveTo(home.getX() + 0.5, y, home.getZ() + 0.5, level.random.nextFloat() * 360, 0);
        thopter.startPatrol(home);
        level.addFreshEntity(thopter);
        for (int seat = 0; seat < OrnithopterEntity.CREW; seat++) {
            GuardEntity guard = GuardService.spawnPostGuard(level, thopter.blockPosition(), home, OrnithopterEntity.ROAM, null);
            if (guard == null) {
                thopter.getPassengers().forEach(net.minecraft.world.entity.Entity::discard);
                thopter.discard();
                return null;
            }
            guard.startRiding(thopter, true);
        }
        return thopter;
    }
}
