package com.middlemanagement.ending;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.OfficeConfig;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.registry.ModTags;
import com.middlemanagement.worldgen.TowerData;
import com.middlemanagement.worldgen.TowerService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The ending. Once the first employee reads the last memo, or half the active ones are senior enough, Goop Grass starts creeping out from every office
 * tower, and tower guards start clearing animals off company turf.
 *
 * <p>Two ways the grass grows:
 * <ul>
 *   <li><b>The creep.</b> Each tower has a front that moves outward ({@code takeover.frontBlocksPerMinute}, up to
 *   {@code takeover.reach}). The edge is ragged on purpose, so it reaches out in fingers. Ground only turns where a
 *   player can see it happen: around each online player, a few random surface blocks inside the front turn every
 *   half second. Walk into the front and the grass goes white under you.</li>
 *   <li><b>Deaths.</b> Like sculk: when anything dies within a few blocks of Goop Grass, the grass grows outward from
 *   there, more for bigger things. This works anywhere, takeover or not, so grass a player carries off with Silk Touch
 *   keeps the habit.</li>
 * </ul>
 * Only bare dirt, grass, podzol, mud, moss and sand turn (block tag {@code middlemanagement:goop_replaceable}); crops on
 * farmland, paths, stone and anything built are left alone. Plants on top die.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class TakeoverService {
    private TakeoverService() {}

    /** Where the front starts, from a tower's middle: the tower grounds and a bit of lawn turn first. */
    public static final int START_RADIUS = 44;
    /** Round 17: where it starts around a company village (its bell or Access Terminal). */
    public static final int VILLAGE_START = 12;
    /** Round 17: how far the slow expansion stage reaches from towers and villages, and how fast (a block per ten minutes). */
    public static final int EXPANSION_TOWER_MAX = 96, EXPANSION_VILLAGE_MAX = 48;
    public static final double EXPANSION_BLOCKS_PER_TICK = 1.0 / 12_000;
    /** Round 17 stages: nothing yet, company landscaping (still), slow expansion, the Level 12 takeover. */
    public static final int NONE = 0, LANDSCAPING = 1, EXPANSION = 2, TAKEOVER = 3;
    /** How far around each player the creep looks for ground to turn. */
    static final int SAMPLE_RADIUS = 40;
    static final int SAMPLES = 24;
    static final int CYCLE = 10;
    /** How far a vein of grass can reach ahead of the front, and how far a stubborn patch can hold out behind it. */
    public static final int LEAD = 32;
    public static final int LAG = 18;
    /** Death spread: how far from the body the grass can be, and the most blocks one death can turn. */
    static final int DEATH_REACH = 5;
    static final int MAX_CHARGE = 48;

    // ---------------------------------------------------------------- state

    public static boolean active(MinecraftServer server) {
        return OfficeConfig.takeoverEnabled() && TakeoverData.get(server).active;
    }

    public static boolean active(Level level) {
        return level instanceof ServerLevel server && active(server.getServer());
    }

    /**
     * Which stage the goop is at. Early stages follow the highest level anyone on the server has reached; the takeover
     * itself starts at Level 12 as before. Beating Herobrine, or an admin stopping it, ends every stage.
     */
    public static int stage(TakeoverData data) {
        if (!OfficeConfig.takeoverEnabled() || data.stalemate || data.reverting) return NONE;
        if (data.active) return TAKEOVER;
        if (data.halted || !OfficeConfig.takeoverEarlyStages()) return NONE;
        if (data.peakLevel >= OfficeConfig.takeoverExpansionLevel()) return EXPANSION;
        if (data.peakLevel >= OfficeConfig.takeoverLandscapingLevel()) return LANDSCAPING;
        return NONE;
    }

    public static int stage(MinecraftServer server) {
        return stage(TakeoverData.get(server));
    }

    /** Someone reached {@code level}. Moves the early stages on, and tells employees in company words when it does. */
    public static void notePeak(MinecraftServer server, int level) {
        TakeoverData data = TakeoverData.get(server);
        if (level <= data.peakLevel) return;
        int before = stage(data);
        data.peakLevel = level;
        data.setDirty();
        int after = stage(data);
        if (after <= before || after == TAKEOVER) return;
        String key = after == LANDSCAPING ? "middlemanagement.takeover.landscaping" : "middlemanagement.takeover.expansion";
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (com.middlemanagement.career.CareerService.get(p).hired) {
                p.sendSystemMessage(Component.translatable(key).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            }
        }
    }

    /** A promotion or a login. Game tests set levels all the time, so their server keeps its stage still. */
    public static void notePeak(ServerPlayer player, int level) {
        MinecraftServer server = player.getServer();
        if (server == null || server instanceof net.minecraft.gametest.framework.GameTestServer) return;
        notePeak(server, level);
        if (!TakeoverData.get(server).begun && crewReady(server)) begin(player, "middlemanagement.takeover.begun.crew");
    }

    /**
     * Whether half the active players have reached {@code takeover.crewLevel}, offline ones included. Active means
     * they've played in the last {@code takeover.activeDays} real days, going by when their save was last written.
     * Someone playing alone doesn't count as half a crew: for them it's Level 12.
     */
    public static boolean crewReady(MinecraftServer server) {
        java.util.Map<java.util.UUID, Integer> levels = new java.util.HashMap<>();
        for (ServerLevel level : server.getAllLevels()) {
            for (TowerData.Tower t : TowerService.towers(level)) t.employeeLevels.forEach((id, l) -> levels.merge(id, l, Math::max));
        }
        // Everyone who plays counts, hired or not: someone who never took the job is at Level 0.
        java.util.List<Integer> active = new java.util.ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) active.add(levels.getOrDefault(p.getUUID(), 0));
        long since = System.currentTimeMillis() - OfficeConfig.takeoverActiveDays() * 86_400_000L;
        java.io.File[] saves = server.getWorldPath(net.minecraft.world.level.storage.LevelResource.PLAYER_DATA_DIR).toFile()
                .listFiles((dir, name) -> name.endsWith(".dat"));
        for (java.io.File save : saves == null ? new java.io.File[0] : saves) {
            java.util.UUID id;
            try {
                id = java.util.UUID.fromString(save.getName().substring(0, save.getName().length() - 4));
            } catch (IllegalArgumentException e) {
                continue;
            }
            if (server.getPlayerList().getPlayer(id) == null && save.lastModified() >= since) active.add(levels.getOrDefault(id, 0));
        }
        return crewReady(active);
    }

    public static boolean crewReady(java.util.Collection<Integer> activeLevels) {
        long senior = activeLevels.stream().filter(l -> l >= OfficeConfig.takeoverCrewLevel()).count();
        return activeLevels.size() >= 2 && senior * 2 >= activeLevels.size();
    }

    /** How far the early stages reach from a source that starts at {@code start}: still, then creeping to {@code max}. */
    static double earlyFront(TakeoverData data, int start, int max) {
        int stage = stage(data);
        if (stage == NONE) return 0;
        if (stage == LANDSCAPING || data.expansionTicks <= 0) return start;
        return Math.min(max, start + data.expansionTicks * EXPANSION_BLOCKS_PER_TICK);
    }

    /** How far the goop reaches from a company village right now. */
    public static double villageFront(TakeoverData data) {
        double early = earlyFront(data, VILLAGE_START, EXPANSION_VILLAGE_MAX);
        if (!data.active) return early;
        double moved = data.ticks / 1200.0 * OfficeConfig.takeoverRate();
        return Math.max(early, Math.min(OfficeConfig.takeoverVillageMaxRadius(), VILLAGE_START + moved));
    }

    /** Company villages in {@code level} the goop grows from: charter villages and Access Terminal claims, not freed ones. */
    public static List<BlockPos> villageSources(ServerLevel level) {
        List<BlockPos> out = new ArrayList<>();
        var territory = com.middlemanagement.outreach.TerritoryData.get(level.getServer());
        for (var v : territory.villages) {
            if (v.dim.equals(level.dimension()) && !v.liberated) out.add(v.bell);
        }
        for (var c : territory.claims) {
            if (c.dim.equals(level.dimension()) && !com.middlemanagement.union.UnionService.shielded(level, c.pos)) out.add(c.pos);
        }
        return out;
    }

    /** Someone reached Level 12, which starts the ending if it hasn't started. Anyone later gets told it's already theirs. */
    public static void begin(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server != null && active(server)) {
            player.sendSystemMessage(Component.translatable("middlemanagement.takeover.signed").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            return;
        }
        begin(player, "middlemanagement.takeover.begun");
    }

    private static void begin(ServerPlayer player, String announcement) {
        MinecraftServer server = player.getServer();
        if (server == null || !OfficeConfig.takeoverEnabled()) return;
        TakeoverData data = TakeoverData.get(server);
        if (data.begun) return;
        start(server, player);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            p.sendSystemMessage(Component.translatable(announcement).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        }
    }

    public static void start(MinecraftServer server, @Nullable ServerPlayer by) {
        TakeoverData data = TakeoverData.get(server);
        data.active = true;
        data.begun = true;
        data.reverting = false;
        data.halted = false;
        data.stalemate = false;   // an admin restarting it overrides Brian's defeat
        if (by != null && data.by == null) {
            data.by = by.getUUID();
            data.byName = by.getGameProfile().getName();
        }
        data.setDirty();
        com.middlemanagement.union.UnionService.inviteAll(server);
    }

    public static void stop(MinecraftServer server) {
        TakeoverData data = TakeoverData.get(server);
        data.active = false;
        data.halted = true;
        data.setDirty();
    }

    /**
     * For servers that want to keep playing after the ending: stops the takeover, puts its front back at the towers and
     * turns Goop Grass back into grass wherever players go (the same way it spread: only near players, so it's cheap).
     * It won't start again by itself; {@code takeover start} begins it again.
     */
    public static void undo(MinecraftServer server) {
        TakeoverData data = TakeoverData.get(server);
        data.active = false;
        data.ticks = 0;
        data.expansionTicks = 0;
        data.halted = true;
        data.reverting = true;
        data.setDirty();
        REVERT_CURSOR.clear();
    }

    /** Chunks each player's revert sweep has reached, so each tick does a few more. */
    private static final java.util.Map<java.util.UUID, Integer> REVERT_CURSOR = new java.util.HashMap<>();
    /** Chunks around a player the sweep covers (a 13x13 square) and how many it does a tick. */
    public static final int REVERT_RADIUS_CHUNKS = 6, REVERT_CHUNKS_PER_TICK = 4;

    /** Turns Goop Grass back into grass in a few more loaded chunks around each player. Returns blocks changed. */
    public static int revertTick(MinecraftServer server) {
        int changed = 0;
        int side = REVERT_RADIUS_CHUNKS * 2 + 1;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            ServerLevel level = player.serverLevel();
            int cursor = REVERT_CURSOR.getOrDefault(player.getUUID(), 0);
            for (int i = 0; i < REVERT_CHUNKS_PER_TICK; i++, cursor = (cursor + 1) % (side * side)) {
                int cx = player.chunkPosition().x - REVERT_RADIUS_CHUNKS + cursor % side;
                int cz = player.chunkPosition().z - REVERT_RADIUS_CHUNKS + cursor / side;
                var chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk != null) changed += revertChunk(level, chunk);
            }
            REVERT_CURSOR.put(player.getUUID(), cursor);
        }
        return changed;
    }

    /** Every Goop Grass block at or just under the surface of one loaded chunk goes back to grass. */
    public static int revertChunk(ServerLevel level, net.minecraft.world.level.chunk.LevelChunk chunk) {
        int changed = 0;
        Block goop = ModBlocks.GOOP_GRASS.get();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                int top = chunk.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, dx, dz);
                for (int y = top; y >= top - 3; y--) {
                    pos.set(x0 + dx, y, z0 + dz);
                    if (chunk.getBlockState(pos).is(goop)) {
                        level.setBlock(pos, net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
                        changed++;
                    }
                }
            }
        }
        return changed;
    }

    /** How far the front has moved from each tower's middle. */
    public static double frontRadius(TakeoverData data) {
        double moved = data.ticks / 1200.0 * OfficeConfig.takeoverRate();
        return Math.min(OfficeConfig.takeoverMaxRadius(), START_RADIUS + moved);
    }

    // ---------------------------------------------------------------- the creep

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        TakeoverData data = TakeoverData.get(server);
        if (data.reverting) {
            if (server.getTickCount() % 5 == 0) revertTick(server);
            return;
        }
        if (server.getTickCount() % CYCLE != 0 || !OfficeConfig.takeoverEnabled()) return;
        int stage = stage(data);
        if (stage == NONE) return;
        if (stage == TAKEOVER) data.ticks += CYCLE;
        else if (stage == EXPANSION) data.expansionTicks += CYCLE;
        if (stage >= EXPANSION) data.setDirty();
        if (stage == TAKEOVER) holdBrokenFronts(server);
        double front = frontRadius(data);
        double villageFront = villageFront(data);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            ServerLevel level = player.serverLevel();
            List<BlockPos> towers = new ArrayList<>();
            // Each source's front can differ (a broken Uplink holds a tower's back; villages start smaller): group by front.
            java.util.Map<Double, List<BlockPos>> byFront = new java.util.HashMap<>();
            for (TowerData.Tower t : TowerService.towers(level)) {
                double f = towerFront(data, t);
                if (near(player, t.center(), f)) {
                    towers.add(t.center());
                    byFront.computeIfAbsent(f, k -> new ArrayList<>()).add(t.center());
                }
            }
            if (villageFront > 0) {
                for (BlockPos v : villageSources(level)) {
                    if (near(player, v, villageFront)) byFront.computeIfAbsent(villageFront, k -> new ArrayList<>()).add(v);
                }
            }
            if (byFront.isEmpty()) continue;
            int samples = Math.max(1, (stage == TAKEOVER ? 2 * SAMPLES : SAMPLES) / byFront.size());
            for (var e : byFront.entrySet()) creepAround(level, player.blockPosition(), e.getKey(), e.getValue(), player.getRandom(), samples);
            if (stage == TAKEOVER && !towers.isEmpty()) FounderSighting.maybeAppear(player, towers, front);
        }
    }

    private static boolean near(ServerPlayer player, BlockPos center, double front) {
        double reach = front + LEAD + SAMPLE_RADIUS;
        double dx = center.getX() - player.getX();
        double dz = center.getZ() - player.getZ();
        return dx * dx + dz * dz <= reach * reach;
    }

    /** How far the front has moved from this tower: the server's front, less the time this tower's Uplink was down. */
    public static double towerFront(TakeoverData data, TowerData.Tower tower) {
        double early = earlyFront(data, START_RADIUS, EXPANSION_TOWER_MAX);
        if (!data.active) return early;
        if (tower.frontLag <= 0) return Math.max(early, frontRadius(data));
        double moved = Math.max(0, data.ticks - tower.frontLag) / 1200.0 * OfficeConfig.takeoverRate();
        return Math.max(early, Math.min(OfficeConfig.takeoverMaxRadius(), START_RADIUS + moved));
    }

    /** While a tower's Uplink is broken its front stands still: it builds up lag at the rate the clock runs. */
    private static void holdBrokenFronts(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        for (ServerLevel level : server.getAllLevels()) {
            boolean changed = false;
            for (TowerData.Tower t : TowerService.towers(level)) {
                if (t.uplinkDownUntil > now) {
                    t.frontLag += CYCLE;
                    changed = true;
                }
            }
            if (changed) TowerData.get(level).setDirty();
        }
    }

    /** Turns some random surface blocks near {@code around} that are inside the front of any of {@code centers}. */
    public static int creepAround(ServerLevel level, BlockPos around, double front, List<BlockPos> centers,
                                  RandomSource random, int samples) {
        int turned = 0;
        for (int i = 0; i < samples; i++) {
            int x = around.getX() + random.nextInt(SAMPLE_RADIUS * 2 + 1) - SAMPLE_RADIUS;
            int z = around.getZ() + random.nextInt(SAMPLE_RADIUS * 2 + 1) - SAMPLE_RADIUS;
            if (creepColumn(level, x, z, front, centers, random, turned < 2)) turned++;
        }
        return turned;
    }

    /** Turns the top of one column if it's inside the front and bare ground. */
    public static boolean creepColumn(ServerLevel level, int x, int z, double front, List<BlockPos> centers,
                                      RandomSource random, boolean sound) {
        if (!level.hasChunk(x >> 4, z >> 4) || !insideFront(x, z, front, centers)) return false;
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
        BlockPos top = new BlockPos(x, y, z);
        // Round 17: a trunk in the way. Once the goop is spreading, natural trees rot where they stand.
        if (level.getBlockState(top).is(BlockTags.LOGS)) {
            if (!OfficeConfig.treesRot() || stage(level.getServer()) < EXPANSION || rotTree(level, top) <= 0) return false;
            if (OfficeConfig.wildlife() && random.nextInt(NEST_ODDS) == 0) growNest(level, top);
            return true;
        }
        return take(level, top, random, sound);
    }

    public static boolean insideFront(int x, int z, double front, List<BlockPos> centers) {
        // A small front (a village's lawn) gets a gentler edge, so its veins don't run three times its size.
        double edge = front - jag(x, z) * Math.min(1.0, front / START_RADIUS);
        if (edge <= 0) return false;
        for (BlockPos c : centers) {
            double dx = x - c.getX();
            double dz = z - c.getZ();
            if (dx * dx + dz * dz <= edge * edge) return true;
        }
        return false;
    }

    /**
     * How far behind (positive) or ahead (negative) of the front this column turns. A slow wobble, small teeth, and
     * thin veins (ridges in the noise) that run out ahead of the rest like roots. Always between -LEAD and +LAG.
     */
    static double jag(int x, int z) {
        double ridge = 1.0 - Math.abs(2.0 * valueNoise(x, z, 7) - 1.0);
        ridge = ridge * ridge * ridge * ridge;
        return valueNoise(x, z, 24) * 20.0 + valueNoise(x, z, 3) * 4.0 - ridge * 26.0 - 6.0;
    }

    private static double valueNoise(int x, int z, int cell) {
        int cx = Math.floorDiv(x, cell);
        int cz = Math.floorDiv(z, cell);
        double fx = (x - cx * cell) / (double) cell;
        double fz = (z - cz * cell) / (double) cell;
        double sx = fx * fx * (3 - 2 * fx);
        double sz = fz * fz * (3 - 2 * fz);
        double top = Mth.lerp(sx, hash(cx, cz), hash(cx + 1, cz));
        double bottom = Mth.lerp(sx, hash(cx, cz + 1), hash(cx + 1, cz + 1));
        return Mth.lerp(sz, top, bottom);
    }

    private static double hash(int x, int z) {
        long h = x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL;
        h ^= h >>> 31;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 29;
        return (h >>> 11) * 0x1.0p-53;
    }

    // ---------------------------------------------------------------- turning one block

    /** Whether {@code pos} is ground the grass can take: bare soil (or soil under a plant), open to the sky above it. */
    public static boolean canTake(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!state.is(ModTags.GOOP_REPLACEABLE) || state.is(ModBlocks.GOOP_GRASS.get())) return false;
        BlockState above = level.getBlockState(pos.above());
        if (above.isAir()) return true;
        if (!above.getFluidState().isEmpty()) return false;
        return above.canBeReplaced() || above.getBlock() instanceof BushBlock;
    }

    /** Turns {@code pos} into Goop Grass, killing any plant on it. Returns false if the ground can't be taken. */
    public static boolean take(ServerLevel level, BlockPos pos, RandomSource random, boolean sound) {
        if (!canTake(level, pos) || com.middlemanagement.union.UnionService.shielded(level, pos)) return false;
        BlockPos up = pos.above();
        if (!level.getBlockState(up).isAir()) level.destroyBlock(up, false);
        level.setBlock(pos, ModBlocks.GOOP_GRASS.get().defaultBlockState(), Block.UPDATE_ALL);
        level.sendParticles(ParticleTypes.WHITE_ASH, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5,
                8, 0.4, 0.05, 0.4, 0.0);
        if (sound) {
            level.playSound(null, pos, SoundEvents.SCULK_BLOCK_SPREAD, SoundSource.BLOCKS, 0.6F, 0.7F + random.nextFloat() * 0.3F);
        }
        return true;
    }

    /**
     * {@link #take} without the particles, sound or block-breaking effects, for turning a lot of ground at once (Brian's
     * arrival). Still refuses ground that can't be taken or that a liberated village shields.
     */
    public static boolean takeQuietly(ServerLevel level, BlockPos pos) {
        if (!canTake(level, pos) || com.middlemanagement.union.UnionService.shielded(level, pos)) return false;
        BlockPos up = pos.above();
        if (!level.getBlockState(up).isAir()) level.setBlock(up, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(pos, ModBlocks.GOOP_GRASS.get().defaultBlockState(), Block.UPDATE_ALL);
        return true;
    }

    // ---------------------------------------------------------------- round 17: trees rot

    /** The most logs one tree can have. Anything bigger is somebody's build, and left alone. */
    public static final int TREE_MAX_LOGS = 200;

    /**
     * Rots the natural tree {@code start} belongs to: every connected log turns to Goop Husk, keeping its direction, and
     * the leaves, no longer held by a log, fall away on their own as leaves do. A tree only counts as natural if it has
     * at least three natural (not player-placed) leaves touching its logs, so log cabins are safe. Returns logs turned.
     */
    public static int rotTree(ServerLevel level, BlockPos start) {
        if (!level.getBlockState(start).is(BlockTags.LOGS) || com.middlemanagement.union.UnionService.shielded(level, start)) return 0;
        List<BlockPos> logs = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        java.util.ArrayDeque<BlockPos> queue = new java.util.ArrayDeque<>();
        queue.add(start);
        seen.add(start);
        while (!queue.isEmpty()) {
            BlockPos p = queue.poll();
            logs.add(p);
            if (logs.size() > TREE_MAX_LOGS) return 0;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        BlockPos n = p.offset(dx, dy, dz);
                        if (seen.add(n) && level.isLoaded(n) && level.getBlockState(n).is(BlockTags.LOGS)) queue.add(n);
                    }
                }
            }
        }
        int leaves = 0;
        Set<BlockPos> counted = new HashSet<>();
        for (BlockPos log : logs) {
            for (Direction d : Direction.values()) {
                BlockPos n = log.relative(d);
                if (counted.add(n) && naturalLeaves(level.getBlockState(n))) leaves++;
            }
        }
        if (leaves < 3) return 0;
        Block husk = ModBlocks.GOOP_HUSK.get();
        for (BlockPos p : logs) {
            BlockState was = level.getBlockState(p);
            net.minecraft.core.Direction.Axis axis = was.hasProperty(net.minecraft.world.level.block.RotatedPillarBlock.AXIS)
                    ? was.getValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS) : net.minecraft.core.Direction.Axis.Y;
            level.setBlock(p, husk.defaultBlockState().setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, axis), Block.UPDATE_ALL);
            level.sendParticles(ParticleTypes.WHITE_ASH, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 4, 0.4, 0.4, 0.4, 0.0);
        }
        level.playSound(null, start, SoundEvents.SCULK_BLOCK_SPREAD, SoundSource.BLOCKS, 0.8F, 0.5F);
        level.playSound(null, start, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 0.6F, 0.6F);
        return logs.size();
    }

    /** Round 18: one rotted tree in this many grows a Goop Nest where its crown was. */
    public static final int NEST_ODDS = 3;

    /**
     * Grows a Goop Nest on the rotted tree at {@code trunk}: on top of its highest husk, if that spot is air or natural
     * leaves. Returns where it grew, or null.
     */
    @Nullable
    public static BlockPos growNest(ServerLevel level, BlockPos trunk) {
        Block husk = ModBlocks.GOOP_HUSK.get();
        if (!level.getBlockState(trunk).is(husk)) return null;
        BlockPos top = trunk;
        for (int i = 0; i < 40 && level.getBlockState(top.above()).is(husk); i++) top = top.above();
        BlockPos at = top.above();
        BlockState there = level.getBlockState(at);
        if (!there.isAir() && !naturalLeaves(there)) return null;
        level.setBlock(at, ModBlocks.GOOP_NEST.get().defaultBlockState(), Block.UPDATE_ALL);
        return at;
    }

    private static boolean naturalLeaves(BlockState state) {
        return state.is(BlockTags.LEAVES) && state.hasProperty(net.minecraft.world.level.block.LeavesBlock.PERSISTENT)
                && !state.getValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT);
    }

    // ---------------------------------------------------------------- round 17: the lawn feeds

    /**
     * What the goop works on: the kinds it keeps (the goopified monsters and the four farm animals, which turn) and any
     * other monster that's hostile by default (which it eats). Round 19b, the person's rule: passive and neutral mobs
     * that aren't on those lists (wolves, horses, rabbits, bees, llamas, zombified piglins...) are never touched. Never
     * players, company staff, villagers, golems, other goop, bosses, or anything someone has claimed (tamed, owned,
     * named or leashed) either.
     */
    public static boolean isPrey(LivingEntity e) {
        if (!claimable(e)) return false;
        return keeps(e) || hostileByDefault(e);
    }

    /** The kinds the goop turns rather than eats: the goopified monsters' originals and cows, pigs, sheep and chickens. */
    public static boolean keeps(LivingEntity e) {
        return com.middlemanagement.goopified.Goopified.goopVersion(e.getType()) != null
                || com.middlemanagement.wildlife.Assimilated.goopVersion(e.getType()) != null;
    }

    /** Hostile by default: a monster that attacks on sight (zombified piglins, wolves and other neutral mobs don't count). */
    public static boolean hostileByDefault(LivingEntity e) {
        return e instanceof net.minecraft.world.entity.monster.Enemy && !(e instanceof net.minecraft.world.entity.NeutralMob);
    }

    /** Whether the goop may lay a finger on {@code e} at all: nobody's pet, no person, no boss, no goop. */
    static boolean claimable(LivingEntity e) {
        if (!(e instanceof Mob mob) || !e.isAlive() || e.getType().getCategory() == MobCategory.MISC) return false;
        if (e instanceof LivingGoopEntity || com.middlemanagement.goopified.Goopified.is(e) || e instanceof BrianEntity || e instanceof FounderEntity
                || com.middlemanagement.wildlife.Assimilated.is(e)) return false;
        if (e instanceof com.middlemanagement.npc.GuardEntity || e instanceof com.middlemanagement.npc.EmployeeEntity
                || e instanceof net.minecraft.world.entity.npc.AbstractVillager || e instanceof net.minecraft.world.entity.animal.AbstractGolem
                || e instanceof net.minecraft.world.entity.animal.allay.Allay) return false;
        if (e.hasCustomName() || mob.isLeashed() || e.isPassenger() || e.isVehicle()) return false;
        if (e instanceof OwnableEntity owned && owned.getOwnerUUID() != null) return false;
        if (e instanceof AbstractHorse horse && horse.isTamed()) return false;
        return !e.getType().is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES);
    }

    /** Whether {@code e} is standing on goop grass right now. */
    public static boolean onGoopGrass(LivingEntity e) {
        return e.onGround() && e.level().getBlockState(e.getOnPos()).is(ModBlocks.GOOP_GRASS.get());
    }

    /** Ticks between bites, and how much each takes. */
    public static final int HARM_TICKS = 40;
    public static final float HARM = 1.0F;

    /**
     * Every two seconds, once the goop is spreading, for mobs standing on goop grass near a player: the kinds the goop
     * keeps soak it up and turn after a while (see {@link com.middlemanagement.goopified.Exposure}); other monsters that
     * are hostile by default lose 1 health. Passive and neutral mobs are left alone, and so are kept kinds that can't
     * turn right now (a baby cow, or too many goop animals around), unless they're hostile anyway.
     */
    @SubscribeEvent
    static void onHarmTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % HARM_TICKS != 7 || stage(server) < EXPANSION) return;
        boolean harm = OfficeConfig.grassHarmsMobs();
        Set<LivingEntity> seen = new HashSet<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            ServerLevel level = player.serverLevel();
            for (Mob mob : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(48, 24, 48),
                    m -> isPrey(m) && onGoopGrass(m))) {
                if (!seen.add(mob)) continue;
                if (com.middlemanagement.goopified.Exposure.expose(level, mob)) continue;
                if (harm && hostileByDefault(mob)) bite(level, mob);
            }
        }
    }

    public static void bite(ServerLevel level, LivingEntity prey) {
        if (prey.hurt(com.middlemanagement.registry.ModDamageTypes.absorbed(level), HARM)) {
            level.sendParticles(ParticleTypes.WHITE_ASH, prey.getX(), prey.getY() + 0.1, prey.getZ(), 5, 0.3, 0.05, 0.3, 0.0);
        }
    }

    // ---------------------------------------------------------------- deaths feed it

    /** Lowest priority, so a death that insurance or a perk cancels never feeds the grass. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        // Living goop going back into the grass is no growth: otherwise every one killed (and its splits) spreads it.
        if (dead instanceof ArmorStand || dead instanceof LivingGoopEntity || com.middlemanagement.wildlife.Assimilated.is(dead)
                || com.middlemanagement.goopified.Goopified.is(dead)
                || !(dead.level() instanceof ServerLevel level)) return;
        TakeoverData data = TakeoverData.get(level.getServer());
        if (data.reverting || data.stalemate) return;
        int stage = stage(data);
        if (stage == LANDSCAPING) return;   // company landscaping stays where it was put
        // While it's only expanding, deaths feed the lawn but only a little way past the slow front (infectionLimit).
        grow(level, dead.blockPosition(), charge(dead), dead.getRandom(), infectionLimit(level, data));
    }

    /** How many blocks a death turns: half its health, so a chicken barely registers and a golem feeds a lawn. */
    public static int charge(LivingEntity dead) {
        return Mth.clamp(Math.round(dead.getMaxHealth() / 2.0F), 1, MAX_CHARGE);
    }

    /**
     * Sculk-style growth: find Goop Grass near {@code at}, then spend {@code charge} turning ground at the edge of that
     * patch, travelling through grass that's already there. Returns how many blocks turned.
     */
    public static int grow(ServerLevel level, BlockPos at, int charge, RandomSource random) {
        return grow(level, at, charge, random, null);
    }

    /** The expansion stage's reach in {@code level}: inside a tower's or a company village's early front. */
    static java.util.function.Predicate<BlockPos> earlyLimit(ServerLevel level, TakeoverData data) {
        List<BlockPos> towers = new ArrayList<>();
        for (TowerData.Tower t : TowerService.towers(level)) towers.add(t.center());
        List<BlockPos> villages = villageSources(level);
        double tf = earlyFront(data, START_RADIUS, EXPANSION_TOWER_MAX), vf = earlyFront(data, VILLAGE_START, EXPANSION_VILLAGE_MAX);
        return p -> insideFront(p.getX(), p.getZ(), tf, towers) || insideFront(p.getX(), p.getZ(), vf, villages);
    }

    public static java.util.function.Predicate<BlockPos> earlyLimitForTests(ServerLevel level, TakeoverData data) {
        return earlyLimit(level, data);
    }

    /**
     * Round 19b: how far infection (mobs turning, deaths on the lawn, goop animals grazing, drifters) may spread the lawn.
     * Null means anywhere: outside the expansion stage, or when takeover.infectionReach is -1. During expansion it's up to
     * takeover.infectionReach blocks past the slow front, so patches and veins show ahead of the line without the world
     * being eaten before Level 12.
     */
    @Nullable
    public static java.util.function.Predicate<BlockPos> infectionLimit(ServerLevel level, TakeoverData data) {
        // Only the expansion stage has a limit. Landscaping never spreads (its callers stop first); with no stage at all a
        // block of goop grass carried off with Silk Touch still grows from deaths, as it always has.
        if (stage(data) != EXPANSION) return null;
        int reach = OfficeConfig.infectionReach();
        if (reach < 0) return null;
        List<BlockPos> towers = new ArrayList<>();
        for (TowerData.Tower t : TowerService.towers(level)) towers.add(t.center());
        List<BlockPos> villages = villageSources(level);
        double tf = earlyFront(data, START_RADIUS, EXPANSION_TOWER_MAX) + reach;
        double vf = earlyFront(data, VILLAGE_START, EXPANSION_VILLAGE_MAX) + reach;
        return p -> insideFront(p.getX(), p.getZ(), tf, towers) || insideFront(p.getX(), p.getZ(), vf, villages);
    }

    public static int grow(ServerLevel level, BlockPos at, int charge, RandomSource random,
                           @Nullable java.util.function.Predicate<BlockPos> allowed) {
        BlockPos seed = nearestGrass(level, at);
        if (seed == null) return 0;
        List<BlockPos> frontier = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        frontier.add(seed);
        seen.add(seed);
        int turned = 0;
        int steps = 0;
        Block grass = ModBlocks.GOOP_GRASS.get();
        List<Direction> dirs = new ArrayList<>(Direction.Plane.HORIZONTAL.stream().toList());
        while (charge > 0 && !frontier.isEmpty() && steps++ < 512) {
            BlockPos p = frontier.remove(random.nextInt(frontier.size()));
            java.util.Collections.shuffle(dirs, new java.util.Random(random.nextLong()));
            for (Direction dir : dirs) {
                for (int dy : new int[] {0, 1, -1}) {
                    BlockPos next = p.relative(dir).above(dy);
                    if (!seen.add(next)) continue;
                    if (level.getBlockState(next).is(grass)) {
                        frontier.add(next);
                        break;
                    }
                    if (charge > 0 && (allowed == null || allowed.test(next)) && take(level, next, random, turned % 4 == 0)) {
                        charge--;
                        turned++;
                        frontier.add(next);
                        break;
                    }
                }
            }
        }
        return turned;
    }

    // ---------------------------------------------------------------- round 18: goop animals graze

    /**
     * A goop animal standing on {@code under} grazes: one block of plain grass within two blocks that touches goop grass
     * turns, if infection is allowed to reach it yet ({@link #infectionLimit}, like deaths). Returns whether a block turned.
     */
    public static boolean graze(ServerLevel level, BlockPos under, RandomSource random) {
        TakeoverData data = TakeoverData.get(level.getServer());
        int stage = stage(data);
        if (data.reverting || data.stalemate || stage < EXPANSION) return false;
        java.util.function.Predicate<BlockPos> allowed = infectionLimit(level, data);
        for (int i = 0; i < 6; i++) {
            BlockPos p = under.offset(random.nextInt(5) - 2, random.nextInt(3) - 1, random.nextInt(5) - 2);
            if (!level.getBlockState(p).is(Blocks.GRASS_BLOCK) || !touchesGoop(level, p)) continue;
            if (allowed != null && !allowed.test(p)) continue;
            if (take(level, p, random, false)) return true;
        }
        return false;
    }

    /** Whether goop grass is beside {@code p} (level with it, or one up or down). */
    public static boolean touchesGoop(Level level, BlockPos p) {
        Block grass = ModBlocks.GOOP_GRASS.get();
        for (Direction d : Direction.Plane.HORIZONTAL) {
            for (int dy = -1; dy <= 1; dy++) {
                if (level.getBlockState(p.relative(d).above(dy)).is(grass)) return true;
            }
        }
        return false;
    }

    @Nullable
    static BlockPos nearestGrass(ServerLevel level, BlockPos at) {
        Block grass = ModBlocks.GOOP_GRASS.get();
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-DEATH_REACH, -3, -DEATH_REACH), at.offset(DEATH_REACH, 1, DEATH_REACH))) {
            if (!level.getBlockState(p).is(grass)) continue;
            double d = p.distSqr(at);
            if (d < bestDist) {
                bestDist = d;
                best = p.immutable();
            }
        }
        return best;
    }

    // ---------------------------------------------------------------- guards

    /**
     * Animals the tower guards clear off company turf during the takeover. Pets are spared (tamed or wearing a name
     * tag), so nobody's dog gets shot on the way to work.
     */
    public static boolean isQuarry(LivingEntity target) {
        if (!(target instanceof Animal animal) || !OfficeConfig.guardsHuntAnimals() || com.middlemanagement.wildlife.Assimilated.is(target)) return false;
        if (animal.hasCustomName() || animal.isLeashed()) return false;
        if (animal instanceof TamableAnimal tame && tame.isTame()) return false;
        return !(animal instanceof AbstractHorse horse && horse.isTamed());
    }
}
