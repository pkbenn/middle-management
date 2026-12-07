package com.middlemanagement.department;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.worldgen.TowerData;
import com.middlemanagement.worldgen.TowerLayout;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * The crew's outbuildings next to a tower (0.6.0): the R&amp;D Annex and the Company Barracks. Both go up the same way:
 * <ol>
 *   <li><b>The lot.</b> The crew only builds over natural ground. If anything a player built is on the lot, the build
 *       waits and the tower's employees get a "Clear the Lot" assignment: the lot is outlined in the air while they're
 *       near it, {@code /company lot} lists what's in the way, and whoever is there when it's clear is paid one
 *       assignment's pay (the person's call: a quest, but only for player builds).</li>
 *   <li><b>Levelling.</b> The crew levels the lot itself: hills are cut down and dips and water filled up to the lobby's
 *       ground height, with a two-block margin, and the ground eases back to its natural height over the next eight
 *       blocks. It only ever moves natural blocks: a column with anything built in it is left exactly as it is.</li>
 *   <li><b>Building.</b> A foundation is poured, then the building goes up block by block like a new floor.</li>
 * </ol>
 * A building's cursor counts levelled columns first, then one step for the foundation, then placed blocks.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class Outbuildings {
    private Outbuildings() {}

    public static final int NONE = 0, BUILDING = 1, DONE = 2, BLOCKED = 3, SKIPPED = 4;
    /** How often a blocked lot is looked at again: often while someone's near it, otherwise every 5 minutes. */
    static final int RECHECK_NEAR = 200, RECHECK_FAR = 6000;
    /** Flat margin around a lot, and how far the ground takes to ease back to its natural height beyond it. */
    public static final int MARGIN = 2, BLEND = 8;
    /** How far from a lot players see its outline and get paid for clearing it. */
    static final int NEAR = 48;
    /** What one levelled column costs out of the tick's block budget. */
    static final int COLUMN_COST = 6;

    /** One kind of building the crew puts up next to towers. Lang keys live under middlemanagement.{id}. */
    public interface Kind {
        String id();

        /** The footprint, relative to the tower origin: what gets levelled and outlined. */
        int minX();

        int maxX();

        int minZ();

        int maxZ();

        void forEachBlock(BiConsumer<BlockPos, BlockState> out);

        void forEachChecked(Consumer<BlockPos> out);

        int state(TowerData.Tower t);

        void setState(TowerData.Tower t, int state);

        int cursor(TowerData.Tower t);

        void setCursor(TowerData.Tower t, int cursor);

        /** Whether the tower is ready for one and the server wants it. */
        boolean wanted(TowerData.Tower t);

        /** Whether the server has this kind turned on at all. */
        boolean enabled();
    }

    /** Every kind, in building order. */
    static List<Kind> kinds() {
        return List.of(BarracksService.KIND, AnnexService.KIND);
    }

    private static final Map<String, List<Map.Entry<BlockPos, BlockState>>> LISTS = new HashMap<>();
    private static final Map<String, List<int[]>> COLUMNS = new HashMap<>();
    private static final Map<String, Long> RECHECK = new HashMap<>();
    /** The first blocking block of each lot that's waiting, for the outline. */
    private static final Map<String, BlockPos> BLOCKER = new HashMap<>();

    static String key(ServerLevel level, BlockPos origin, Kind kind) {
        return level.dimension().location() + "@" + origin.asLong() + "#" + kind.id();
    }

    // ---------------------------------------------------------------- natural ground

    /** Natural blocks the tags don't cover. Anything else on a lot means someone built there. */
    static final Set<Block> NATURAL = Set.of(Blocks.GRAVEL, Blocks.CLAY, Blocks.SNOW_BLOCK, Blocks.POWDER_SNOW, Blocks.SANDSTONE,
            Blocks.RED_SANDSTONE, Blocks.SUGAR_CANE, Blocks.CACTUS, Blocks.BAMBOO, Blocks.PUMPKIN, Blocks.MELON, Blocks.SWEET_BERRY_BUSH,
            Blocks.VINE, Blocks.MOSS_BLOCK, Blocks.MOSS_CARPET, Blocks.BROWN_MUSHROOM_BLOCK, Blocks.RED_MUSHROOM_BLOCK, Blocks.MUSHROOM_STEM,
            Blocks.BROWN_MUSHROOM, Blocks.RED_MUSHROOM, Blocks.DRIPSTONE_BLOCK, Blocks.POINTED_DRIPSTONE, Blocks.CALCITE, Blocks.KELP,
            Blocks.KELP_PLANT, Blocks.SEAGRASS, Blocks.TALL_SEAGRASS, Blocks.LILY_PAD, Blocks.BEE_NEST, Blocks.COBWEB, Blocks.LAVA,
            Blocks.WATER, Blocks.BUBBLE_COLUMN, Blocks.MUD, Blocks.MUDDY_MANGROVE_ROOTS, Blocks.MANGROVE_ROOTS, Blocks.SMOOTH_BASALT,
            Blocks.AMETHYST_BLOCK, Blocks.BUDDING_AMETHYST, Blocks.AMETHYST_CLUSTER, Blocks.GLOW_LICHEN, Blocks.HANGING_ROOTS,
            Blocks.ROOTED_DIRT, Blocks.BIG_DRIPLEAF, Blocks.BIG_DRIPLEAF_STEM, Blocks.SMALL_DRIPLEAF, Blocks.SPORE_BLOSSOM, Blocks.AZALEA,
            Blocks.FLOWERING_AZALEA, Blocks.SCULK, Blocks.SCULK_VEIN, Blocks.PACKED_ICE, Blocks.BLUE_ICE, Blocks.END_STONE,
            Blocks.CHORUS_PLANT, Blocks.CHORUS_FLOWER);

    /** Whether the crew may build over this block: it's air, something growing, or natural ground. */
    public static boolean isNatural(BlockState s) {
        if (s.isAir() || s.canBeReplaced()) return true;
        if (s.is(BlockTags.DIRT) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.SAND) || s.is(BlockTags.LOGS)
                || s.is(BlockTags.LEAVES) || s.is(BlockTags.FLOWERS) || s.is(BlockTags.SAPLINGS) || s.is(BlockTags.SNOW)
                || s.is(BlockTags.ICE) || s.is(BlockTags.STONE_ORE_REPLACEABLES) || s.is(BlockTags.DEEPSLATE_ORE_REPLACEABLES)
                || s.is(BlockTags.TERRACOTTA) || s.is(BlockTags.CAVE_VINES) || s.is(BlockTags.CORAL_BLOCKS) || s.is(Tags.Blocks.ORES)) {
            return true;
        }
        if (NATURAL.contains(s.getBlock())) return true;
        // What the goop grew there itself.
        return s.is(ModBlocks.GOOP_GRASS.get()) || s.is(ModBlocks.GOOP_HUSK.get()) || s.is(ModBlocks.GOOP_NEST.get())
                || s.is(ModBlocks.GOOP_RESIDUE.get());
    }

    /** Up to {@code limit} blocks in {@code positions} that a player must have put there. */
    public static List<BlockPos> obstructions(ServerLevel level, Iterable<BlockPos> positions, int limit) {
        List<BlockPos> out = new ArrayList<>();
        for (BlockPos p : positions) {
            if (!isNatural(level.getBlockState(p))) {
                out.add(p.immutable());
                if (out.size() >= limit) break;
            }
        }
        return out;
    }

    static List<BlockPos> checked(BlockPos origin, Kind kind) {
        List<BlockPos> out = new ArrayList<>();
        kind.forEachChecked(rel -> out.add(origin.offset(rel)));
        return out;
    }

    static boolean siteLoaded(ServerLevel level, BlockPos origin, Kind kind) {
        int pad = MARGIN + BLEND;
        return level.isLoaded(origin.offset(kind.minX() - pad, 0, kind.minZ() - pad))
                && level.isLoaded(origin.offset(kind.minX() - pad, 0, kind.maxZ() + pad))
                && level.isLoaded(origin.offset(kind.maxX() + pad, 0, kind.minZ() - pad))
                && level.isLoaded(origin.offset(kind.maxX() + pad, 0, kind.maxZ() + pad));
    }

    // ---------------------------------------------------------------- starting

    /**
     * Starts {@code kind} at {@code tower}: checks the lot (unless forced), and either sets the crew going or puts up the
     * "Clear the Lot" assignment. Returns where it's blocked, or null if the crew started.
     */
    @Nullable
    public static BlockPos begin(ServerLevel level, TowerData.Tower tower, Kind kind, boolean force) {
        List<BlockPos> blocked = force ? List.of() : obstructions(level, checked(tower.origin, kind), 1);
        String key = key(level, tower.origin, kind);
        if (!blocked.isEmpty()) {
            BlockPos first = blocked.get(0);
            if (kind.state(tower) != BLOCKED) {
                announce(level, tower, lotNotice(kind, first));
            }
            kind.setState(tower, BLOCKED);
            BLOCKER.put(key, first);
            RECHECK.put(key, level.getGameTime() + RECHECK_FAR);
            TowerData.get(level).setDirty();
            return first;
        }
        boolean wasBlocked = kind.state(tower) == BLOCKED;
        kind.setState(tower, BUILDING);
        kind.setCursor(tower, 0);
        LISTS.remove(key);
        BLOCKER.remove(key);
        TowerData.get(level).setDirty();
        if (wasBlocked && !force) payForTheLot(level, tower, kind);
        announce(level, tower, Component.translatable("middlemanagement." + kind.id() + ".started").withStyle(ChatFormatting.AQUA));
        return null;
    }

    static MutableComponent lotNotice(Kind kind, BlockPos first) {
        MutableComponent link = Component.translatable("middlemanagement.lot.show").withStyle(s -> s.withColor(ChatFormatting.YELLOW)
                .withUnderlined(true)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/company lot"))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal("/company lot"))));
        return Component.translatable("middlemanagement.lot.blocked", Component.translatable("middlemanagement." + kind.id() + ".name"),
                first.getX(), first.getY(), first.getZ()).withStyle(ChatFormatting.GOLD).append(" ").append(link);
    }

    /** The lot's clear: everyone with a desk here who's near it gets one assignment's pay for their trouble. */
    static void payForTheLot(ServerLevel level, TowerData.Tower tower, Kind kind) {
        BlockPos centre = tower.origin.offset((kind.minX() + kind.maxX()) / 2, 0, (kind.minZ() + kind.maxZ()) / 2);
        for (ServerPlayer p : level.players()) {
            CareerData d = CareerService.get(p);
            if (!d.hired || p.isSpectator() || p.distanceToSqr(centre.getX() + 0.5, centre.getY(), centre.getZ() + 0.5) > (double) NEAR * NEAR) continue;
            com.middlemanagement.office.IncidentService.reward(p, 1.0, "lot");
        }
    }

    // ---------------------------------------------------------------- building

    static List<Map.Entry<BlockPos, BlockState>> blockList(BlockPos origin, Kind kind) {
        List<Map.Entry<BlockPos, BlockState>> list = new ArrayList<>();
        kind.forEachBlock((rel, state) -> list.add(Map.entry(origin.offset(rel), state)));
        return list;
    }

    /** The columns to level, relative to the origin: the lot and its margin first (distance 0), then the easing ring. */
    static List<int[]> columns(Kind kind) {
        return COLUMNS.computeIfAbsent(kind.id(), k -> {
            List<int[]> inner = new ArrayList<>(), outer = new ArrayList<>();
            int pad = MARGIN + BLEND;
            for (int x = kind.minX() - pad; x <= kind.maxX() + pad; x++) {
                for (int z = kind.minZ() - pad; z <= kind.maxZ() + pad; z++) {
                    int dx = Math.max(0, Math.max(kind.minX() - MARGIN - x, x - kind.maxX() - MARGIN));
                    int dz = Math.max(0, Math.max(kind.minZ() - MARGIN - z, z - kind.maxZ() - MARGIN));
                    double d = Math.sqrt(dx * dx + dz * dz);
                    if (d > BLEND) continue;
                    (d == 0 ? inner : outer).add(new int[] {x, z, (int) Math.round(d * 100)});
                }
            }
            inner.addAll(outer);
            return inner;
        });
    }

    /** Levels, pours and places up to {@code budget} blocks' worth. Returns the budget left. */
    public static int buildSome(ServerLevel level, TowerData.Tower tower, Kind kind, int budget) {
        List<int[]> cols = columns(kind);
        int i = Math.max(0, kind.cursor(tower));
        while (i < cols.size() && budget > 0) {
            int[] c = cols.get(i++);
            grade(level, tower.origin, c[0], c[1], c[2] / 100.0, !TowerLayout.inFootprint(c[0], c[1]));
            budget -= COLUMN_COST;
        }
        if (i == cols.size() && budget > 0) {
            pourFoundation(level, tower.origin, kind);
            i++;
            budget -= COLUMN_COST;
        }
        List<Map.Entry<BlockPos, BlockState>> blocks = LISTS.computeIfAbsent(key(level, tower.origin, kind), k -> blockList(tower.origin, kind));
        int start = cols.size() + 1;
        while (i >= start && i - start < blocks.size() && budget > 0) {
            Map.Entry<BlockPos, BlockState> e = blocks.get(i - start);
            i++;
            if (!level.getBlockState(e.getKey()).equals(e.getValue())) {
                level.setBlock(e.getKey(), e.getValue(), Block.UPDATE_CLIENTS);
                budget--;
            }
        }
        kind.setCursor(tower, i);
        if (i >= start + blocks.size()) finish(level, tower, kind);
        TowerData.get(level).setDirty();
        return budget;
    }

    static void finish(ServerLevel level, TowerData.Tower tower, Kind kind) {
        List<Map.Entry<BlockPos, BlockState>> blocks = blockList(tower.origin, kind);
        LISTS.remove(key(level, tower.origin, kind));
        kind.setState(tower, DONE);
        kind.setCursor(tower, 0);
        TowerData.get(level).setDirty();
        // Doors want their neighbours told (the halves were placed separately).
        for (Map.Entry<BlockPos, BlockState> e : blocks) {
            if (e.getValue().getBlock() instanceof DoorBlock) level.blockUpdated(e.getKey(), e.getValue().getBlock());
        }
        announce(level, tower, Component.translatable("middlemanagement." + kind.id() + ".finished").withStyle(ChatFormatting.AQUA));
    }

    private static void pourFoundation(ServerLevel level, BlockPos origin, Kind kind) {
        for (int x = kind.minX(); x <= kind.maxX(); x++) {
            for (int z = kind.minZ(); z <= kind.maxZ(); z++) {
                for (int d = 1; d <= TowerLayout.FOUNDATION_DEPTH; d++) {
                    BlockPos pos = origin.offset(x, -d, z);
                    BlockState current = level.getBlockState(pos);
                    if (!current.canBeReplaced() && current.isSolid()) break;
                    level.setBlock(pos, Blocks.STONE_BRICKS.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    // ---------------------------------------------------------------- levelling

    /** Smoothstep: 0 at the margin, 1 at the easing ring's outer edge, flat at both ends. */
    static double weight(double t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }

    /** Ground to stand on: solid, natural, and not part of a tree or a plant. */
    static boolean isGround(BlockState s) {
        return s.isSolid() && s.getFluidState().isEmpty() && !s.is(BlockTags.LOGS) && !s.is(BlockTags.LEAVES)
                && !s.canBeReplaced() && isNatural(s);
    }

    /**
     * Levels one column at ({@code rx}, {@code rz}) from the tower origin. {@code dist} is how far it is outside the lot's
     * margin (0 inside): inside, the ground goes to the lobby's ground height and water is filled; outside, it eases back
     * over {@link #BLEND} blocks and water is left alone. Any column with a built block in the part that would change
     * is skipped. Returns whether anything changed.
     */
    public static boolean grade(ServerLevel level, BlockPos origin, int rx, int rz, double dist, boolean allowed) {
        if (!allowed) return false;
        int x = origin.getX() + rx, z = origin.getZ() + rz;
        int ground = origin.getY() - 1;
        boolean inside = dist <= 0;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
        int surface = top;
        boolean wet = false;
        while (surface > level.getMinBuildHeight() + 1) {
            BlockState s = level.getBlockState(p.set(x, surface, z));
            if (!s.getFluidState().isEmpty() && !s.isSolid()) {
                if (!inside) return false;              // a lake or river beyond the lot: leave it be
                wet = true;
            } else if (!isNatural(s)) {
                return false;                           // something built in this column
            } else if (isGround(s)) {
                break;
            }
            surface--;
        }
        if (surface <= level.getMinBuildHeight() + 1) return false;
        int target = (int) Math.round(ground + (surface - ground) * weight(dist / BLEND));
        if (target == surface && !wet) return false;
        BlockState topBlock = level.getBlockState(p.set(x, surface, z));
        if (topBlock.is(BlockTags.BASE_STONE_OVERWORLD) || topBlock.is(Tags.Blocks.ORES) || !topBlock.getFluidState().isEmpty()) {
            topBlock = Blocks.GRASS_BLOCK.defaultBlockState();
        }
        BlockState fill = topBlock.is(BlockTags.SAND) || topBlock.is(Blocks.END_STONE) ? topBlock : Blocks.DIRT.defaultBlockState();
        if (target < surface) {
            for (int y = target + 1; y <= surface; y++) {
                if (!isNatural(level.getBlockState(p.set(x, y, z)))) return false;
            }
            for (int y = target + 1; y <= top; y++) {
                BlockState s = level.getBlockState(p.set(x, y, z));
                if (!s.isAir() && isNatural(s)) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            level.setBlock(p.set(x, target, z), topBlock, Block.UPDATE_CLIENTS);
        } else {
            for (int y = surface; y < target; y++) level.setBlock(p.set(x, y, z), fill, Block.UPDATE_CLIENTS);
            level.setBlock(p.set(x, target, z), topBlock, Block.UPDATE_CLIENTS);
            // Plants that were on the old ground, and water over the lot.
            for (int y = target + 1; y <= top; y++) {
                BlockState s = level.getBlockState(p.set(x, y, z));
                if (!s.isAir() && isNatural(s)) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        return true;
    }

    // ---------------------------------------------------------------- telling people

    /** Tells the tower's employees who are online. */
    static void announce(ServerLevel level, TowerData.Tower tower, Component message) {
        MinecraftServer server = level.getServer();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            CareerData d = CareerService.get(p);
            if (d.hired && tower.origin.equals(d.tower) && level.dimension().equals(d.towerDim)) p.sendSystemMessage(message);
        }
    }

    /** {@code /company lot}: what's in the way of the nearest tower's waiting buildings. Returns lines sent. */
    public static int lotReport(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        var found = com.middlemanagement.worldgen.TowerService.nearestTower(level, player.blockPosition(), 256);
        int lines = 0;
        if (found.isPresent()) {
            TowerData.Tower tower = found.get();
            for (Kind kind : kinds()) {
                if (kind.state(tower) != BLOCKED) continue;
                List<BlockPos> in = obstructions(level, checked(tower.origin, kind), 5);
                if (in.isEmpty()) {
                    player.sendSystemMessage(Component.translatable("middlemanagement.lot.clear",
                            Component.translatable("middlemanagement." + kind.id() + ".name")).withStyle(ChatFormatting.AQUA));
                    RECHECK.put(key(level, tower.origin, kind), level.getGameTime());
                } else {
                    player.sendSystemMessage(Component.translatable("middlemanagement.lot.list",
                            Component.translatable("middlemanagement." + kind.id() + ".name")).withStyle(ChatFormatting.GOLD));
                    for (BlockPos b : in) {
                        player.sendSystemMessage(Component.translatable("middlemanagement.lot.item",
                                level.getBlockState(b).getBlock().getName(), b.getX(), b.getY(), b.getZ()).withStyle(ChatFormatting.GRAY));
                    }
                    BLOCKER.put(key(level, tower.origin, kind), in.get(0));
                }
                lines++;
            }
        }
        if (lines == 0) player.sendSystemMessage(Component.translatable("middlemanagement.lot.none").withStyle(ChatFormatting.GRAY));
        return lines;
    }

    // ---------------------------------------------------------------- the tick

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server instanceof net.minecraft.gametest.framework.GameTestServer) return;
        int budget = com.middlemanagement.OfficeConfig.floorBlocksPerTick();
        boolean slow = server.getTickCount() % 100 == 37;
        boolean outline = server.getTickCount() % 40 == 11;
        for (ServerLevel level : server.getAllLevels()) {
            for (TowerData.Tower tower : TowerData.get(level).towers().values()) {
                for (Kind kind : kinds()) {
                    if (!kind.enabled()) continue;
                    switch (kind.state(tower)) {
                        case BUILDING -> {
                            if (budget > 0 && siteLoaded(level, tower.origin, kind)) budget = buildSome(level, tower, kind, budget);
                        }
                        case NONE -> {
                            if (slow && kind.wanted(tower) && siteLoaded(level, tower.origin, kind)) begin(level, tower, kind, false);
                        }
                        case BLOCKED -> {
                            String key = key(level, tower.origin, kind);
                            Long at = RECHECK.get(key);
                            if (outline) drawOutline(level, tower, kind);
                            if (slow && (at == null || level.getGameTime() >= at) && siteLoaded(level, tower.origin, kind)) {
                                if (begin(level, tower, kind, false) != null && anyoneNear(level, tower, kind)) {
                                    RECHECK.put(key, level.getGameTime() + RECHECK_NEAR);
                                }
                            }
                        }
                        default -> { }
                    }
                }
            }
        }
    }

    static boolean anyoneNear(ServerLevel level, TowerData.Tower tower, Kind kind) {
        BlockPos c = tower.origin.offset((kind.minX() + kind.maxX()) / 2, 0, (kind.minZ() + kind.maxZ()) / 2);
        return level.getNearestPlayer(c.getX() + 0.5, c.getY(), c.getZ() + 0.5, NEAR, false) != null;
    }

    private static final DustParticleOptions BLOCKED_DUST = new DustParticleOptions(new Vector3f(1.0F, 0.25F, 0.2F), 1.4F);

    /** The waiting lot's edge in the air, and a red marker on the first thing in the way, for employees near it. */
    static void drawOutline(ServerLevel level, TowerData.Tower tower, Kind kind) {
        BlockPos o = tower.origin;
        BlockPos blocker = BLOCKER.get(key(level, o, kind));
        double y = o.getY() + 1.2;
        for (ServerPlayer p : level.players()) {
            if (!CareerService.get(p).hired || !anyoneNearPlayer(p, o, kind)) continue;
            for (int x = kind.minX(); x <= kind.maxX() + 1; x++) {
                level.sendParticles(p, ParticleTypes.END_ROD, true, o.getX() + x, y, o.getZ() + kind.minZ(), 1, 0, 0, 0, 0);
                level.sendParticles(p, ParticleTypes.END_ROD, true, o.getX() + x, y, o.getZ() + kind.maxZ() + 1, 1, 0, 0, 0, 0);
            }
            for (int z = kind.minZ(); z <= kind.maxZ() + 1; z++) {
                level.sendParticles(p, ParticleTypes.END_ROD, true, o.getX() + kind.minX(), y, o.getZ() + z, 1, 0, 0, 0, 0);
                level.sendParticles(p, ParticleTypes.END_ROD, true, o.getX() + kind.maxX() + 1, y, o.getZ() + z, 1, 0, 0, 0, 0);
            }
            if (blocker != null) {
                for (int i = 0; i < 4; i++) {
                    level.sendParticles(p, BLOCKED_DUST, true, blocker.getX() + 0.5, blocker.getY() + 0.5 + i * 0.6, blocker.getZ() + 0.5,
                            2, 0.15, 0.1, 0.15, 0);
                }
            }
        }
    }

    static boolean anyoneNearPlayer(ServerPlayer p, BlockPos origin, Kind kind) {
        double cx = origin.getX() + (kind.minX() + kind.maxX()) / 2.0, cz = origin.getZ() + (kind.minZ() + kind.maxZ()) / 2.0;
        double dx = p.getX() - cx, dz = p.getZ() - cz;
        return dx * dx + dz * dz <= (double) NEAR * NEAR;
    }

    // ---------------------------------------------------------------- admin

    public static Component status(TowerData.Tower tower, Kind kind) {
        return Component.translatable("middlemanagement." + kind.id() + ".status." + kind.state(tower), kind.cursor(tower));
    }

    public static void skip(ServerLevel level, TowerData.Tower tower, Kind kind) {
        String key = key(level, tower.origin, kind);
        LISTS.remove(key);
        BLOCKER.remove(key);
        kind.setState(tower, SKIPPED);
        TowerData.get(level).setDirty();
    }

    public static void forgetCaches() {
        LISTS.clear();
        RECHECK.clear();
        BLOCKER.clear();
    }
}
