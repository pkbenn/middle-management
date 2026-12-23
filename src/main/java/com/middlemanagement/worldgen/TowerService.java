package com.middlemanagement.worldgen;

import com.middlemanagement.OfficeConfig;
import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.terminal.DeskComputerBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Runs the towers: finds the tower behind a hiring terminal, hands out desks on the floor that matches your level,
 * and builds new floors (a few dozen blocks a tick) when someone is promoted past the top floor.
 *
 * Release 1 builds floors directly. Release 3 swaps this for NPC construction crews.
 * Towers generate in the Overworld and the End, and each dimension keeps its own list. A hired player is an employee
 * at every branch: using another tower's terminal moves their desk there and keeps all their progress.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class TowerService {
    /** Block lists for floors being built, kept in memory and rebuilt from the blueprint after a restart. */
    private static final Map<BlockPos, List<Map.Entry<BlockPos, BlockState>>> BUILD_LISTS = new HashMap<>();

    private TowerService() {}

    /** The dimension of the player's current tower (the overworld if they have none yet). */
    public static ServerLevel towerLevel(ServerPlayer player, CareerData data) {
        ServerLevel level = player.server.getLevel(data.towerDim);
        return level != null ? level : player.server.overworld();
    }

    /** The tower the player works at, or null. */
    @Nullable
    public static TowerData.Tower homeTower(ServerPlayer player) {
        return towerOf(player, CareerService.get(player));
    }

    @Nullable
    public static TowerData.Tower towerOf(ServerPlayer player, CareerData data) {
        if (data.tower == null) return null;
        return TowerData.get(towerLevel(player, data)).at(data.tower);
    }

    /** Recognises a generated tower from the position of its lobby terminal. */
    @Nullable
    private static BlockPos originFromTerminal(ServerLevel level, BlockPos terminal) {
        BlockPos origin = terminal.subtract(TowerLayout.TERMINAL);
        boolean looksRight = level.getBlockState(origin).is(Blocks.WHITE_CONCRETE)
                && level.getBlockState(origin.offset(TowerLayout.SIZE - 1, 0, TowerLayout.SIZE - 1)).is(Blocks.WHITE_CONCRETE)
                && level.getBlockState(origin.offset(20, 0, 20)).is(Blocks.SMOOTH_STONE);
        return looksRight ? origin : null;
    }

    // ---------------------------------------------------------------- hiring and desks

    public static void onHired(ServerPlayer player, CareerData data, BlockPos terminalPos) {
        ServerLevel level = player.serverLevel();
        BlockPos origin = originFromTerminal(level, terminalPos);
        if (origin == null) {
            // A terminal placed by hand, outside any tower. The new hire can claim any free desk computer.
            player.sendSystemMessage(Component.translatable("middlemanagement.msg.no_tower_desk").withStyle(ChatFormatting.GRAY));
            return;
        }
        TowerData towers = TowerData.get(level);
        TowerData.Tower tower = towers.at(origin);
        if (tower == null) {
            tower = towers.register(origin, TowerLayout.START_FLOORS);
        }
        joinTower(player, data, level, towers, tower);
    }

    /**
     * An employee used the terminal of a tower that isn't their current one: transfer them. Level, credits and
     * tasks come along; only the desk moves. Returns false if the terminal isn't part of a tower or is already theirs.
     */
    public static boolean transfer(ServerPlayer player, CareerData data, BlockPos terminalPos) {
        ServerLevel level = player.serverLevel();
        BlockPos origin = originFromTerminal(level, terminalPos);
        if (origin == null) return false;
        if (origin.equals(data.tower) && level.dimension().equals(data.towerDim)) return false;
        TowerData towers = TowerData.get(level);
        TowerData.Tower tower = towers.at(origin);
        if (tower == null) {
            tower = towers.register(origin, TowerLayout.START_FLOORS);
        }
        releaseDesk(player, data);
        joinTower(player, data, level, towers, tower);
        player.sendSystemMessage(Component.translatable("middlemanagement.msg.transferred").withStyle(ChatFormatting.AQUA));
        return true;
    }

    private static void joinTower(ServerPlayer player, CareerData data, ServerLevel level, TowerData towers, TowerData.Tower tower) {
        data.tower = tower.origin;
        data.towerDim = level.dimension();
        tower.employeeLevels.put(player.getUUID(), data.level);
        if (data.level > tower.targetFloors && data.level <= TowerLayout.MAX_FLOORS) {
            tower.targetFloors = data.level;
        }
        towers.setDirty();
        moveToRightFloor(player, data, tower);
    }

    public static void onPromoted(ServerPlayer player, CareerData data) {
        TowerData.Tower tower = towerOf(player, data);
        if (tower == null) return;
        TowerData towers = TowerData.get(towerLevel(player, data));
        tower.employeeLevels.put(player.getUUID(), data.level);
        if (data.level > tower.targetFloors && data.level <= TowerLayout.MAX_FLOORS) {
            tower.targetFloors = data.level;
            player.sendSystemMessage(Component.translatable("middlemanagement.msg.floor_construction", data.level)
                    .withStyle(ChatFormatting.AQUA));
        }
        towers.setDirty();
        moveToRightFloor(player, data, tower);
    }

    private static int floorOf(TowerData.Tower tower, BlockPos desk) {
        return (desk.getY() - tower.origin.getY() - 2) / TowerLayout.FLOOR_HEIGHT + 1;
    }

    /** Puts the player at a free desk on the floor matching their level (or the highest built floor). */
    static void moveToRightFloor(ServerPlayer player, CareerData data, TowerData.Tower tower) {
        int wanted = Math.max(1, Math.min(data.level, tower.builtFloors));
        if (data.desk != null && tower.contains(data.desk) && floorOf(tower, data.desk) == wanted
                && player.getUUID().equals(tower.deskOwners.get(data.desk))) {
            return;
        }
        ServerLevel level = towerLevel(player, data);
        for (BlockPos rel : TowerLayout.desks(wanted)) {
            BlockPos pos = tower.origin.offset(rel);
            if (tower.deskOwners.containsKey(pos)) continue;
            if (isDesk(level.getBlockState(pos)) && level.getBlockEntity(pos) == null) {
                // A desk placed during world generation without its block entity: place it again to create one.
                BlockState deskState = level.getBlockState(pos);
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                level.setBlock(pos, deskState, Block.UPDATE_ALL);
            }
            if (!(level.getBlockEntity(pos) instanceof DeskComputerBlockEntity desk) || desk.hasOwner()) continue;
            releaseDesk(player, data);
            desk.setOwner(player);
            tower.deskOwners.put(pos, player.getUUID());
            data.desk = pos;
            TowerData.get(level).setDirty();
            player.sendSystemMessage(Component.translatable("middlemanagement.msg.desk_assigned", wanted,
                    pos.getX(), pos.getY(), pos.getZ()).withStyle(ChatFormatting.GREEN));
            return;
        }
        player.sendSystemMessage(Component.translatable("middlemanagement.msg.no_free_desk", wanted).withStyle(ChatFormatting.GRAY));
    }

    /** A free desk computer that isn't reserved by a tower can be claimed by an employee without a desk. */
    public static boolean tryClaimDesk(ServerPlayer player, CareerData data, BlockPos pos) {
        ServerLevel level = player.serverLevel();
        if (data.desk != null && towerLevel(player, data).getBlockEntity(data.desk) instanceof DeskComputerBlockEntity old
                && old.isOwner(player)) {
            return false;
        }
        if (!(level.getBlockEntity(pos) instanceof DeskComputerBlockEntity desk) || desk.hasOwner()) return false;
        desk.setOwner(player);
        data.desk = pos.immutable();
        data.towerDim = level.dimension();
        TowerData towers = TowerData.get(level);
        TowerData.Tower tower = towers.containing(pos);
        if (tower != null) {
            data.tower = tower.origin;
            tower.deskOwners.put(data.desk, player.getUUID());
            tower.employeeLevels.put(player.getUUID(), data.level);
            towers.setDirty();
        }
        return true;
    }

    public static void releaseDesk(ServerPlayer player, CareerData data) {
        if (data.desk == null) return;
        ServerLevel level = towerLevel(player, data);
        if (level.getBlockEntity(data.desk) instanceof DeskComputerBlockEntity desk && desk.isOwner(player)) {
            desk.setOwner(null);
        }
        TowerData towers = TowerData.get(level);
        for (TowerData.Tower t : towers.towers().values()) {
            if (t.deskOwners.remove(data.desk) != null) towers.setDirty();
        }
        data.desk = null;
    }

    /**
     * Renovation and wellness tasks count inside any company tower in the player's dimension (anywhere, if the player
     * was hired outside a tower and none is known here).
     */
    public static boolean insidePlayersTower(ServerPlayer player, BlockPos pos) {
        CareerData data = CareerService.get(player);
        TowerData towers = TowerData.get(player.serverLevel());
        if (towers.containing(pos) != null) return true;
        return towerOf(player, data) == null && towers.towers().isEmpty();
    }

    // ---------------------------------------------------------------- building

    /** /middlemanagement tower place: queue a fresh 5-floor tower just north of {@code standingAt}. */
    public static void placeTowerNow(ServerLevel level, BlockPos standingAt) {
        BlockPos origin = standingAt.offset(-TowerLayout.SIZE / 2, 0, -TowerLayout.SITE_MAX_Z - 2);
        TerrainBlend.apply(level, origin, null, false);
        TowerData towers = TowerData.get(level);
        TowerData.Tower tower = towers.register(origin, 0);
        tower.targetFloors = TowerLayout.START_FLOORS;
        tower.initialBuild = true;
        towers.setDirty();
    }

    /** Builds a whole tower at once, no construction crew (screenshot runs and tests). */
    public static TowerData.Tower buildNow(ServerLevel level, BlockPos origin, int floors) {
        pourFoundation(level, origin);
        for (int floor = 1; floor <= floors; floor++) {
            TowerLayout.forEachFloorBlock(floor, (rel, state) -> level.setBlock(origin.offset(rel), state, Block.UPDATE_CLIENTS));
        }
        TowerLayout.forEachRoofBlock(floors, (rel, state) -> level.setBlock(origin.offset(rel), state, Block.UPDATE_CLIENTS));
        for (int floor = 1; floor <= floors; floor++) EmployeeNotes.fill(level, origin, floor, null);
        TowerData towers = TowerData.get(level);
        TowerData.Tower tower = towers.register(origin, floors);
        towers.setDirty();
        return tower;
    }

    /** Towers found in chunks as they load, waiting to be put on file (chunk loading may happen off the main thread). */
    private static final java.util.Queue<Map.Entry<net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level>, BlockPos>> DISCOVERED =
            new java.util.concurrent.ConcurrentLinkedQueue<>();

    /**
     * A generated tower goes on file the moment its chunk loads, not when someone first gets hired there, so ships
     * fly to it, the Territory Terminal lists it and its grounds count as company territory from the start.
     */
    @SubscribeEvent
    static void onChunkLoad(net.neoforged.neoforge.event.level.ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        for (net.minecraft.world.level.levelgen.structure.StructureStart start : event.getChunk().getAllStarts().values()) {
            if (!start.isValid() || !(start.getStructure() instanceof OfficeTowerStructure)) continue;
            for (net.minecraft.world.level.levelgen.structure.StructurePiece piece : start.getPieces()) {
                if (piece instanceof OfficeTowerPiece tower) DISCOVERED.add(Map.entry(level.dimension(), tower.origin()));
            }
        }
    }

    private static void fileDiscovered(MinecraftServer server) {
        Map.Entry<net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level>, BlockPos> found;
        while ((found = DISCOVERED.poll()) != null) {
            ServerLevel level = server.getLevel(found.getKey());
            if (level == null) continue;
            TowerData towers = TowerData.get(level);
            if (towers.towers().containsKey(found.getValue())) continue;
            towers.register(found.getValue(), TowerLayout.START_FLOORS);
        }
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (!DISCOVERED.isEmpty()) fileDiscovered(server);
        int budget = OfficeConfig.floorBlocksPerTick();
        for (ServerLevel level : server.getAllLevels()) {
            TowerData towers = TowerData.get(level);
            for (TowerData.Tower tower : towers.towers().values()) {
                if (tower.builtFloors >= tower.targetFloors) continue;
                budget = buildSome(server, level, towers, tower, budget);
                if (budget <= 0) return;
            }
        }
    }

    private static int buildSome(MinecraftServer server, ServerLevel level, TowerData towers, TowerData.Tower tower, int budget) {
        int floor = tower.builtFloors + 1;
        if (tower.buildCursor < 0) {
            tower.buildCursor = 0;
            if (floor == 1) {
                pourFoundation(level, tower.origin);
            }
        }
        List<Map.Entry<BlockPos, BlockState>> blocks = BUILD_LISTS.computeIfAbsent(tower.origin, o -> blockList(o, floor));
        int i = tower.buildCursor;
        while (i < blocks.size() && budget > 0) {
            Map.Entry<BlockPos, BlockState> e = blocks.get(i++);
            level.setBlock(e.getKey(), e.getValue(), Block.UPDATE_CLIENTS);
            budget--;
        }
        tower.buildCursor = i;
        if (i >= blocks.size()) {
            BUILD_LISTS.remove(tower.origin);
            EmployeeNotes.fill(level, tower.origin, floor, null);
            tower.builtFloors = floor;
            // The new floor replaced the old roof, so its armor goes on again from there up.
            tower.armoredLayers = Math.min(tower.armoredLayers, TowerLayout.floorBaseY(floor));
            tower.buildCursor = -1;
            if (tower.builtFloors >= tower.targetFloors) {
                tower.initialBuild = false;
            }
            onFloorFinished(server, level, tower, floor);
        }
        towers.setDirty();
        return budget;
    }

    private static List<Map.Entry<BlockPos, BlockState>> blockList(BlockPos origin, int floor) {
        List<Map.Entry<BlockPos, BlockState>> list = new ArrayList<>();
        TowerLayout.forEachFloorBlock(floor, (rel, state) -> list.add(Map.entry(origin.offset(rel), state)));
        TowerLayout.forEachRoofBlock(floor, (rel, state) -> list.add(Map.entry(origin.offset(rel), state)));
        return list;
    }

    private static void pourFoundation(ServerLevel level, BlockPos origin) {
        for (int x = TowerLayout.SITE_MIN_X; x <= TowerLayout.SITE_MAX_X; x++) {
            for (int z = TowerLayout.SITE_MIN_Z; z <= TowerLayout.SITE_MAX_Z; z++) {
                if (!TowerLayout.hasFoundation(x, z)) continue;
                for (int d = 1; d <= TowerLayout.FOUNDATION_DEPTH; d++) {
                    BlockPos pos = origin.offset(x, -d, z);
                    BlockState current = level.getBlockState(pos);
                    if (!current.canBeReplaced() && current.isSolid()) break;
                    level.setBlock(pos, Blocks.STONE_BRICKS.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    private static void onFloorFinished(MinecraftServer server, ServerLevel level, TowerData.Tower tower, int floor) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            CareerData data = CareerService.get(player);
            if (!tower.origin.equals(data.tower) || !level.dimension().equals(data.towerDim)) continue;
            if (floor > TowerLayout.START_FLOORS) {
                player.sendSystemMessage(Component.translatable("middlemanagement.msg.floor_open", floor).withStyle(ChatFormatting.AQUA));
            }
            moveToRightFloor(player, data, tower);
            CareerService.sync(player);
        }
    }

    // ---------------------------------------------------------------- queries for other systems

    /** Facts about the player's tower for the desk screen. */
    public static net.minecraft.nbt.CompoundTag towerInfo(ServerPlayer player) {
        CareerData data = CareerService.get(player);
        TowerData.Tower tower = towerOf(player, data);
        if (tower == null) return new net.minecraft.nbt.CompoundTag();
        net.minecraft.nbt.CompoundTag info = com.middlemanagement.fortify.FortificationService.clientInfo(tower);
        info.put("team", com.middlemanagement.company.TeamGoals.clientInfo(player, data, tower));
        return info;
    }

    /** Level 6 project hand-in, from the player's own desk. */
    public static void contributeToProject(ServerPlayer player) {
        CareerData data = CareerService.get(player);
        TowerData.Tower tower = towerOf(player, data);
        if (tower == null) return;
        com.middlemanagement.fortify.FortificationService.contribute(player, towerLevel(player, data), tower);
        CareerService.sync(player);
    }

    public static List<TowerData.Tower> towers(ServerLevel level) {
        return new ArrayList<>(TowerData.get(level).towers().values());
    }

    public static Optional<TowerData.Tower> nearestTower(ServerLevel level, BlockPos pos, int radius) {
        TowerData.Tower best = null;
        double bestDist = (double) radius * radius;
        for (TowerData.Tower t : towers(level)) {
            double d = t.center().distSqr(pos);
            if (d <= bestDist) {
                best = t;
                bestDist = d;
            }
        }
        return Optional.ofNullable(best);
    }

    /** Every hired player is an employee at every branch. */
    public static boolean isEmployee(net.minecraft.world.entity.player.Player player) {
        return player instanceof ServerPlayer sp && CareerService.get(sp).hired;
    }

    static boolean isDesk(BlockState state) {
        return state.is(ModBlocks.DESK_COMPUTER.get());
    }
}
