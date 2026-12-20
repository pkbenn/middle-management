package com.middlemanagement.transit;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.registry.ModEntities;
import com.middlemanagement.worldgen.TowerData;
import com.middlemanagement.worldgen.TowerLayout;
import com.middlemanagement.worldgen.TowerService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Company ship traffic between towers. Every few seconds, each tower with a player nearby may get a ship flying in
 * from the direction of another branch in the same dimension (a random direction if it's the only one). Ships land on
 * a free dockyard pad, wait, and leave toward another branch. Out in the country, anyone near the line between two
 * branches sees ships passing overhead along it. On by default; admins can switch it off with
 * /middlemanagement transit off. Generated towers join the network as soon as their chunk loads.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class TransitService {
    public static final int CHECK_TICKS = 200;
    public static final int MAX_SHIPS_PER_TOWER = 2;
    private static final int PLAYER_RANGE = 160;

    private TransitService() {}

    public static boolean enabled(MinecraftServer server) {
        return TransitData.get(server).enabled;
    }

    public static void setEnabled(MinecraftServer server, boolean on) {
        TransitData data = TransitData.get(server);
        data.enabled = on;
        data.setDirty();
        // Ships see the switch on their next tick and remove themselves.
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % CHECK_TICKS != 0 || !enabled(server)) return;
        for (ServerLevel level : server.getAllLevels()) {
            List<TowerData.Tower> towers = TowerService.towers(level);
            for (TowerData.Tower tower : towers) {
                if (level.random.nextInt(3) == 0) trySendShip(level, tower, towers);
            }
            if (towers.size() >= 2) {
                for (net.minecraft.server.level.ServerPlayer player : level.players()) {
                    if (!player.isSpectator() && level.random.nextInt(4) == 0) tryFlyover(level, player, towers);
                }
            }
        }
    }

    /** How close to the line between two branches you need to be to see ships passing over. */
    public static final int ROUTE_WIDTH = 160;
    /** Routes longer than this aren't flown (ships would never seem to arrive). */
    private static final int MAX_ROUTE = 6000;

    /**
     * Ships passing overhead between two branches: if {@code player} is out in the country near the line between two
     * towers, a ship crosses the sky along it. Returns the ship, or null.
     */
    public static CargoShipEntity tryFlyover(ServerLevel level, net.minecraft.server.level.ServerPlayer player, List<TowerData.Tower> towers) {
        Vec3 at = player.position();
        TowerData.Tower bestA = null, bestB = null;
        double best = ROUTE_WIDTH;
        for (int i = 0; i < towers.size(); i++) {
            for (int j = i + 1; j < towers.size(); j++) {
                Vec3 a = Vec3.atCenterOf(towers.get(i).origin), b = Vec3.atCenterOf(towers.get(j).origin);
                double len = Math.hypot(b.x - a.x, b.z - a.z);
                if (len < 1 || len > MAX_ROUTE) continue;
                double d = distanceToRoute(at, a, b);
                if (d < best) {
                    best = d;
                    bestA = towers.get(i);
                    bestB = towers.get(j);
                }
            }
        }
        if (bestA == null) return null;
        // Near a tower its own arrivals and departures are the show.
        for (TowerData.Tower t : towers) {
            if (Vec3.atCenterOf(t.origin).distanceToSqr(at) < 200 * 200) return null;
        }
        if (!level.getEntitiesOfClass(CargoShipEntity.class, player.getBoundingBox().inflate(256)).isEmpty()) return null;
        boolean forward = level.random.nextBoolean();
        Vec3 from = Vec3.atCenterOf((forward ? bestA : bestB).origin), to = Vec3.atCenterOf((forward ? bestB : bestA).origin);
        Vec3 heading = new Vec3(to.x - from.x, 0, to.z - from.z).normalize();
        // The point on the route nearest the player, then back along it to where the ship comes from.
        Vec3 onRoute = closestOnRoute(at, from, to);
        double cruiseY = Math.max(player.getY() + 40, Math.max(from.y, to.y) + TowerLayout.height(TowerLayout.START_FLOORS) + CargoShipEntity.CRUISE_CLEARANCE);
        cruiseY = Math.min(cruiseY, level.getMaxBuildHeight() - 8);
        for (int back : new int[] {150, 120, 96, 72}) {
            Vec3 start = new Vec3(onRoute.x - heading.x * back, cruiseY, onRoute.z - heading.z * back);
            if (!level.isPositionEntityTicking(BlockPos.containing(start))) continue;
            CargoShipEntity ship = craft(level);
            if (ship == null) return null;
            float yaw = (float) (Mth.atan2(-heading.x, heading.z) * Mth.RAD_TO_DEG);
            ship.moveTo(start.x, start.y, start.z, yaw, 0);
            ship.flyOver(heading, cruiseY);
            level.addFreshEntity(ship);
            return ship;
        }
        return null;
    }

    static Vec3 closestOnRoute(Vec3 p, Vec3 a, Vec3 b) {
        double dx = b.x - a.x, dz = b.z - a.z;
        double t = ((p.x - a.x) * dx + (p.z - a.z) * dz) / (dx * dx + dz * dz);
        t = Math.max(0, Math.min(1, t));
        return new Vec3(a.x + dx * t, p.y, a.z + dz * t);
    }

    static double distanceToRoute(Vec3 p, Vec3 a, Vec3 b) {
        Vec3 c = closestOnRoute(p, a, b);
        return Math.hypot(p.x - c.x, p.z - c.z);
    }

    /** Sends one ship in to a free pad of {@code tower}, if a player is around to see it. Returns the ship or null. */
    public static CargoShipEntity trySendShip(ServerLevel level, TowerData.Tower tower, List<TowerData.Tower> towers) {
        if (tower.builtFloors < 2) return null;
        BlockPos dock = tower.origin.offset(50, TowerLayout.FLOOR_HEIGHT + 1, 20);
        if (!level.isPositionEntityTicking(dock)) return null;
        if (level.getNearestPlayer(dock.getX(), dock.getY(), dock.getZ(), PLAYER_RANGE, false) == null) return null;
        List<CargoShipEntity> ships = level.getEntitiesOfClass(CargoShipEntity.class, new AABB(dock).inflate(220));
        if (ships.size() >= MAX_SHIPS_PER_TOWER) return null;
        List<BlockPos> pads = new ArrayList<>(TowerLayout.LANDING_PADS);
        Collections.shuffle(pads, new java.util.Random(level.random.nextLong()));
        for (BlockPos rel : pads) {
            BlockPos padPos = tower.origin.offset(rel);
            // Towers generated before the dockyard existed have no deck: no ships for them.
            if (!level.getBlockState(padPos.below()).is(Blocks.SEA_LANTERN)) continue;
            Vec3 pad = Vec3.atBottomCenterOf(padPos);
            boolean taken = ships.stream().anyMatch(s -> s.pad().distanceToSqr(pad) < 1);
            if (taken) continue;
            return spawnArriving(level, tower, towers, pad);
        }
        return null;
    }

    private static CargoShipEntity spawnArriving(ServerLevel level, TowerData.Tower tower, List<TowerData.Tower> towers, Vec3 pad) {
        RandomSource random = level.random;
        Vec3 from = directionToOtherBranch(tower, towers, random, pad);
        Vec3 to = directionToOtherBranch(tower, towers, random, pad);
        double cruiseY = tower.origin.getY() + TowerLayout.height(Math.max(tower.builtFloors, tower.targetFloors))
                + CargoShipEntity.CRUISE_CLEARANCE;
        Vec3 start = null;
        for (int dist : new int[] {112, 88, 64, 48}) {
            Vec3 p = pad.add(from.scale(dist));
            p = new Vec3(p.x, cruiseY, p.z);
            if (level.isPositionEntityTicking(BlockPos.containing(p))) {
                start = p;
                break;
            }
        }
        if (start == null) return null;
        CargoShipEntity ship = craft(level);
        if (ship == null) return null;
        ship.setRoute(pad, to, cruiseY);
        float yaw = (float) (Mth.atan2(from.x, -from.z) * Mth.RAD_TO_DEG); // facing the tower
        ship.moveTo(start.x, start.y, start.z, yaw, 0);
        level.addFreshEntity(ship);
        return ship;
    }

    /** A new company aircraft: a cargo ship, or one time in three an ornithopter flying the same routes. */
    private static CargoShipEntity craft(ServerLevel level) {
        return (level.random.nextInt(3) == 0 ? ModEntities.TRANSIT_ORNITHOPTER : ModEntities.CARGO_SHIP).get().create(level);
    }

    /** A flat unit vector from this tower toward another branch in the dimension, or a random one. */
    private static Vec3 directionToOtherBranch(TowerData.Tower tower, List<TowerData.Tower> towers, RandomSource random, Vec3 pad) {
        List<TowerData.Tower> others = towers.stream().filter(t -> !t.origin.equals(tower.origin)).toList();
        if (!others.isEmpty()) {
            TowerData.Tower other = others.get(random.nextInt(others.size()));
            Vec3 d = new Vec3(other.origin.getX() - tower.origin.getX(), 0, other.origin.getZ() - tower.origin.getZ());
            if (d.lengthSqr() > 1) {
                // A little spread so ships don't all fly the exact same line.
                double a = Math.atan2(d.z, d.x) + (random.nextDouble() - 0.5) * 0.3;
                return new Vec3(Math.cos(a), 0, Math.sin(a));
            }
        }
        // Mostly away from the tower's own footprint (east, north, south), so ships don't fly through it.
        double a = (random.nextDouble() - 0.5) * Math.PI * 1.4;
        return new Vec3(Math.cos(a), 0, Math.sin(a));
    }
}
