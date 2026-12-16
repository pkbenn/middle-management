package com.middlemanagement.npc;

import com.middlemanagement.OfficeConfig;
import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerLevels;
import com.middlemanagement.registry.ModEntities;
import com.middlemanagement.worldgen.TowerData;
import com.middlemanagement.worldgen.TowerLayout;
import com.middlemanagement.worldgen.TowerService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.List;

/**
 * Keeps each tower staffed with guards (more as its employees rise), stops hostile mobs spawning near it, and sends
 * guards after anyone who hurts an employee there.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class GuardService {
    private static final int CHECK_EVERY_TICKS = 200;
    private static final int PLAYER_NEARBY = 96;

    private GuardService() {}

    /**
     * Whether a guard's shot (bolt or laser) may hit {@code target}: never guards, villagers or iron golems, and never
     * an employee the guard protects.
     */
    public static boolean boltMayHit(GuardEntity guard, Entity target) {
        if (target instanceof GuardEntity) return false;
        if (target instanceof com.middlemanagement.vehicle.SpeederEntity) return false;   // their own ornithopter, any company vehicle
        if (target instanceof net.minecraft.world.entity.npc.AbstractVillager || target instanceof net.minecraft.world.entity.animal.IronGolem) return false;
        if (target instanceof Player player && guard.protects(player)) return false;
        return true;
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % CHECK_EVERY_TICKS != 0) return;
        int radius = OfficeConfig.guardRadius();
        for (ServerLevel level : event.getServer().getAllLevels()) {
            staff(level, radius);
        }
    }

    /** Spawns a guard standing at {@code at}, on duty around {@code post}. */
    public static GuardEntity spawnPostGuard(ServerLevel level, BlockPos at, BlockPos post, int radius, @org.jetbrains.annotations.Nullable java.util.UUID client) {
        GuardEntity guard = ModEntities.GUARD.get().create(level);
        if (guard == null) return null;
        guard.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.random.nextFloat() * 360F, 0);
        guard.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null);
        guard.assignPost(post, radius, client);
        level.addFreshEntity(guard);
        return guard;
    }

    /** Guards on duty at a post (a village bell or a Guard Post block). */
    public static List<GuardEntity> postGuards(ServerLevel level, BlockPos post, int radius) {
        return level.getEntitiesOfClass(GuardEntity.class, new AABB(post).inflate(radius + 32), g -> post.equals(g.post()));
    }

    private static void staff(ServerLevel level, int radius) {
        for (TowerData.Tower tower : TowerService.towers(level)) {
            BlockPos center = tower.center();
            if (!level.isLoaded(center) || level.getNearestPlayer(center.getX(), center.getY(), center.getZ(), PLAYER_NEARBY, false) == null) {
                continue;
            }
            int wanted = CareerLevels.guardsFor(tower.highestLevel());
            List<GuardEntity> guards = level.getEntitiesOfClass(GuardEntity.class, new AABB(center).inflate(radius + 16),
                    g -> tower.origin.equals(g.towerOrigin()));
            for (int i = guards.size(); i < wanted && i < guards.size() + 2; i++) {
                spawnGuard(level, tower, radius);
            }
            assignStations(level, tower, guards);
        }
    }

    /** Every tower guard without a post gets the first free one this tower has built. */
    static void assignStations(ServerLevel level, TowerData.Tower tower, List<GuardEntity> guards) {
        java.util.Set<Integer> taken = new java.util.HashSet<>();
        for (GuardEntity g : guards) if (g.stationIndex() >= 0) taken.add(g.stationIndex());
        for (GuardEntity g : guards) {
            if (g.stationIndex() >= 0) continue;
            for (int i = 0; i < GuardStations.STATIONS.size(); i++) {
                GuardStations.Station s = GuardStations.STATIONS.get(i);
                if (taken.contains(i) || tower.builtFloors < s.floors()) continue;
                BlockPos at = GuardStations.resolve(level, tower.origin, s);
                if (at == null) continue;
                g.assignStation(i, at, s.facing().toYRot());
                taken.add(i);
                break;
            }
        }
    }

    private static void spawnGuard(ServerLevel level, TowerData.Tower tower, int radius) {
        GuardEntity guard = ModEntities.GUARD.get().create(level);
        if (guard == null) return;
        // In the lobby, between the reception desk and the front door.
        BlockPos pos = tower.origin.offset(19 + level.random.nextInt(3), 1, TowerLayout.TERMINAL.getZ() + 2 + level.random.nextInt(4));
        guard.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.random.nextFloat() * 360F, 0);
        guard.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.EVENT, null);
        guard.assignTower(tower, radius);
        level.addFreshEntity(guard);
    }

    @SubscribeEvent
    static void onSpawn(FinalizeSpawnEvent event) {
        if (!(event.getEntity() instanceof Enemy)) return;
        MobSpawnType type = event.getSpawnType();
        if (type != MobSpawnType.NATURAL && type != MobSpawnType.PATROL && type != MobSpawnType.REINFORCEMENT) return;
        ServerLevel level = event.getLevel().getLevel();
        BlockPos pos = BlockPos.containing(event.getX(), event.getY(), event.getZ());
        if (TowerService.nearestTower(level, pos, OfficeConfig.guardRadius()).isPresent()
                || com.middlemanagement.outreach.TerritoryData.get(level.getServer()).villageAt(level.dimension(), pos) != null) {
            event.setSpawnCancelled(true);
        }
    }

    @SubscribeEvent
    static void onEmployeeHurt(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer victim)) return;
        Entity source = event.getSource().getEntity();
        if (!(source instanceof LivingEntity attacker) || attacker == victim || attacker instanceof GuardEntity) return;
        ServerLevel level = victim.serverLevel();
        // Contract guards defend whoever pays them, from anything.
        for (GuardEntity guard : level.getEntitiesOfClass(GuardEntity.class, victim.getBoundingBox().inflate(32),
                g -> victim.getUUID().equals(g.client()))) {
            guard.setTarget(attacker);
        }
        TowerService.nearestTower(level, victim.blockPosition(), OfficeConfig.guardRadius()).ifPresent(tower -> {
            if (!TowerService.isEmployee(victim)) return;
            // Employees may scrap with each other; a wanted Union member who attacks one gets the guards' attention.
            if (attacker instanceof Player p && (!OfficeConfig.guardsVsPlayers()
                    || (TowerService.isEmployee(p) && !com.middlemanagement.union.UnionService.isWanted(p)))) {
                return;
            }
            for (GuardEntity guard : level.getEntitiesOfClass(GuardEntity.class, victim.getBoundingBox().inflate(32),
                    g -> tower.origin.equals(g.towerOrigin()))) {
                guard.setTarget(attacker);
            }
        });
    }
}
