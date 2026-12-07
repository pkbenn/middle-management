package com.middlemanagement.npc;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.OfficeConfig;
import com.middlemanagement.registry.ModEntities;
import com.middlemanagement.worldgen.TowerData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Puts company employees out in the world. Once a minute, each player within {@code employees.radius} blocks
 * (default 1,000) of an office tower in their dimension has a {@code employees.spawnChance} chance of one turning up
 * 24 to 48 blocks away, on open ground and never inside a tower's grounds. Never more than {@link #MAX_NEARBY}
 * near anyone. Only towers count as company buildings: claims, villages and satellite offices don't.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class EmployeeSpawner {
    public static final int INTERVAL = 1200;
    public static final int MAX_NEARBY = 2;

    private EmployeeSpawner() {}

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (!OfficeConfig.employeesEnabled() || server.getTickCount() % INTERVAL != 0) return;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.isSpectator()) continue;
            ServerLevel level = player.serverLevel();
            if (!level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) continue;
            if (EmployeeNights.night(level)) continue;     // nobody starts an assignment after dark
            if (player.getRandom().nextDouble() >= OfficeConfig.employeeChance()) continue;
            trySpawnNear(level, player.blockPosition(), player.getRandom());
        }
    }

    /** The closest tower within the radius (horizontal distance to its centre), or null. */
    @Nullable
    public static TowerData.Tower branchNear(ServerLevel level, BlockPos pos) {
        long r = OfficeConfig.employeeRadius();
        double best = (double) r * r;
        TowerData.Tower found = null;
        for (TowerData.Tower t : TowerData.get(level).towers().values()) {
            BlockPos c = t.center();
            double dx = c.getX() - pos.getX();
            double dz = c.getZ() - pos.getZ();
            double d = dx * dx + dz * dz;
            if (d <= best) {
                best = d;
                found = t;
            }
        }
        return found;
    }

    /** Tries a few spots around {@code around} and puts an employee on the first good one. */
    @Nullable
    public static EmployeeEntity trySpawnNear(ServerLevel level, BlockPos around, RandomSource random) {
        if (level.dimensionType().hasCeiling()) return null;
        if (branchNear(level, around) == null) return null;
        int nearby = level.getEntitiesOfClass(EmployeeEntity.class, new net.minecraft.world.phys.AABB(around).inflate(96)).size();
        if (nearby >= MAX_NEARBY) return null;
        for (int attempt = 0; attempt < 12; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2;
            int dist = 24 + random.nextInt(25);
            int x = around.getX() + (int) Math.round(Math.cos(angle) * dist);
            int z = around.getZ() + (int) Math.round(Math.sin(angle) * dist);
            EmployeeEntity e = spawnAt(level, x, z, random);
            if (e != null) return e;
        }
        return null;
    }

    /** Puts an employee on the surface at x, z if it's open ground within a branch's radius, else null. */
    @Nullable
    public static EmployeeEntity spawnAt(ServerLevel level, int x, int z, RandomSource random) {
        BlockPos probe = new BlockPos(x, level.getSeaLevel(), z);
        if (!level.isLoaded(probe)) return null;
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        BlockPos pos = new BlockPos(x, y, z);
        TowerData.Tower branch = branchNear(level, pos);
        if (branch == null || TowerData.get(level).containing(pos) != null) return null;
        BlockState below = level.getBlockState(pos.below());
        if (y <= level.getMinBuildHeight() || !below.isFaceSturdy(level, pos.below(), Direction.UP)
                || !level.getFluidState(pos.below()).isEmpty() || !level.getFluidState(pos).isEmpty()) return null;
        if (!level.noCollision(ModEntities.EMPLOYEE.get().getSpawnAABB(x + 0.5, y, z + 0.5))) return null;
        EmployeeEntity e = ModEntities.EMPLOYEE.get().create(level);
        if (e == null) return null;
        e.moveTo(x + 0.5, y, z + 0.5, random.nextFloat() * 360.0F, 0.0F);
        e.hire(branch.center(), random);
        level.addFreshEntity(e);
        return e;
    }
}
