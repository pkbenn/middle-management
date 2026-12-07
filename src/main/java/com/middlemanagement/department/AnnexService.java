package com.middlemanagement.department;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.OfficeConfig;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.worldgen.TowerData;
import com.middlemanagement.worldgen.TowerLayout;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Builds the R&amp;D Annex (round 18). The first time anyone at a tower reaches Level 4, a crew starts on the annex west
 * of the tower, block by block like a new floor, at no cost. It only ever builds over natural ground: if anything a
 * player built is in the way, it stops, tells the tower's employees where, and checks again now and then. Admins can
 * start, force or skip it. When it's done Dr. Pike moves into his new lab and containment breaches happen there.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class AnnexService {
    public static final int NONE = 0, BUILDING = 1, DONE = 2, BLOCKED = 3, SKIPPED = 4;
    /** How often a blocked site is looked at again (5 minutes). */
    static final int RECHECK_TICKS = 6000;
    /** Natural blocks the tags don't cover. Anything else in the footprint means someone built there. */
    static final Set<Block> NATURAL = Set.of(Blocks.GRAVEL, Blocks.CLAY, Blocks.SNOW_BLOCK, Blocks.POWDER_SNOW, Blocks.SANDSTONE,
            Blocks.RED_SANDSTONE, Blocks.SUGAR_CANE, Blocks.CACTUS, Blocks.BAMBOO, Blocks.PUMPKIN, Blocks.MELON, Blocks.SWEET_BERRY_BUSH,
            Blocks.VINE, Blocks.MOSS_BLOCK, Blocks.MOSS_CARPET, Blocks.BROWN_MUSHROOM_BLOCK, Blocks.RED_MUSHROOM_BLOCK, Blocks.MUSHROOM_STEM,
            Blocks.BROWN_MUSHROOM, Blocks.RED_MUSHROOM, Blocks.DRIPSTONE_BLOCK, Blocks.POINTED_DRIPSTONE, Blocks.CALCITE, Blocks.KELP,
            Blocks.KELP_PLANT, Blocks.SEAGRASS, Blocks.TALL_SEAGRASS, Blocks.LILY_PAD, Blocks.BEE_NEST, Blocks.COBWEB, Blocks.LAVA,
            Blocks.WATER, Blocks.BUBBLE_COLUMN, Blocks.MUD, Blocks.MUDDY_MANGROVE_ROOTS, Blocks.MANGROVE_ROOTS, Blocks.SMOOTH_BASALT,
            Blocks.AMETHYST_BLOCK, Blocks.BUDDING_AMETHYST, Blocks.AMETHYST_CLUSTER, Blocks.GLOW_LICHEN, Blocks.HANGING_ROOTS,
            Blocks.ROOTED_DIRT, Blocks.BIG_DRIPLEAF, Blocks.BIG_DRIPLEAF_STEM, Blocks.SMALL_DRIPLEAF, Blocks.SPORE_BLOSSOM, Blocks.AZALEA,
            Blocks.FLOWERING_AZALEA, Blocks.SCULK, Blocks.SCULK_VEIN, Blocks.PACKED_ICE, Blocks.BLUE_ICE);

    private static final Map<String, List<Map.Entry<BlockPos, BlockState>>> LISTS = new HashMap<>();
    private static final Map<String, Long> RECHECK = new HashMap<>();

    private AnnexService() {}

    static String key(ServerLevel level, BlockPos origin) {
        return level.dimension().location() + "@" + origin.asLong();
    }

    public static boolean done(TowerData.Tower tower) {
        return tower.annexState == DONE;
    }

    // ---------------------------------------------------------------- is the ground clear?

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

    /** The first block in {@code positions} that a player must have put there, or null if it's all natural. */
    @Nullable
    public static BlockPos firstObstruction(ServerLevel level, Iterable<BlockPos> positions) {
        for (BlockPos p : positions) {
            if (!isNatural(level.getBlockState(p))) return p.immutable();
        }
        return null;
    }

    static List<BlockPos> checked(BlockPos origin) {
        List<BlockPos> out = new ArrayList<>();
        AnnexLayout.forEachChecked(rel -> out.add(origin.offset(rel)));
        return out;
    }

    static boolean siteLoaded(ServerLevel level, BlockPos origin) {
        return level.isLoaded(origin.offset(AnnexLayout.MIN_X, 0, AnnexLayout.MIN_Z))
                && level.isLoaded(origin.offset(AnnexLayout.MIN_X, 0, AnnexLayout.MAX_Z + 4))
                && level.isLoaded(origin.offset(0, 0, AnnexLayout.MIN_Z))
                && level.isLoaded(origin.offset(0, 0, AnnexLayout.MAX_Z));
    }

    // ---------------------------------------------------------------- building

    /** Starts the annex at {@code tower}. Returns where it's blocked, or null if the crew started. */
    @Nullable
    public static BlockPos begin(ServerLevel level, TowerData.Tower tower, boolean force) {
        BlockPos blocked = force ? null : firstObstruction(level, checked(tower.origin));
        if (blocked != null) {
            if (tower.annexState != BLOCKED) {
                announce(level, tower, Component.translatable("middlemanagement.annex.blocked", blocked.getX(), blocked.getY(), blocked.getZ())
                        .withStyle(ChatFormatting.GOLD));
            }
            tower.annexState = BLOCKED;
            RECHECK.put(key(level, tower.origin), level.getGameTime() + RECHECK_TICKS);
            TowerData.get(level).setDirty();
            return blocked;
        }
        tower.annexState = BUILDING;
        tower.annexCursor = 0;
        pourFoundation(level, tower.origin);
        LISTS.remove(key(level, tower.origin));
        TowerData.get(level).setDirty();
        announce(level, tower, Component.translatable("middlemanagement.annex.started").withStyle(ChatFormatting.AQUA));
        return null;
    }

    static List<Map.Entry<BlockPos, BlockState>> blockList(BlockPos origin) {
        List<Map.Entry<BlockPos, BlockState>> list = new ArrayList<>();
        AnnexLayout.forEachBlock((rel, state) -> list.add(Map.entry(origin.offset(rel), state)));
        return list;
    }

    private static void pourFoundation(ServerLevel level, BlockPos origin) {
        for (int x = AnnexLayout.MIN_X; x <= AnnexLayout.MAX_X; x++) {
            for (int z = AnnexLayout.MIN_Z; z <= AnnexLayout.MAX_Z; z++) {
                for (int d = 1; d <= TowerLayout.FOUNDATION_DEPTH; d++) {
                    BlockPos pos = origin.offset(x, -d, z);
                    BlockState current = level.getBlockState(pos);
                    if (!current.canBeReplaced() && current.isSolid()) break;
                    level.setBlock(pos, Blocks.STONE_BRICKS.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    /** Places up to {@code budget} blocks of the annex. Returns the budget left. */
    public static int buildSome(ServerLevel level, TowerData.Tower tower, int budget) {
        List<Map.Entry<BlockPos, BlockState>> blocks = LISTS.computeIfAbsent(key(level, tower.origin), k -> blockList(tower.origin));
        int i = Math.max(0, tower.annexCursor);
        while (i < blocks.size() && budget > 0) {
            Map.Entry<BlockPos, BlockState> e = blocks.get(i++);
            if (!level.getBlockState(e.getKey()).equals(e.getValue())) {
                level.setBlock(e.getKey(), e.getValue(), Block.UPDATE_CLIENTS);
                budget--;
            }
        }
        tower.annexCursor = i;
        if (i >= blocks.size()) finish(level, tower);
        TowerData.get(level).setDirty();
        return budget;
    }

    static void finish(ServerLevel level, TowerData.Tower tower) {
        LISTS.remove(key(level, tower.origin));
        tower.annexState = DONE;
        tower.annexCursor = 0;
        TowerData.get(level).setDirty();
        // Doors want their neighbours told (the halves were placed separately); a light update tidies the rest.
        for (Map.Entry<BlockPos, BlockState> e : blockList(tower.origin)) {
            if (e.getValue().is(Blocks.IRON_DOOR)) level.blockUpdated(e.getKey(), e.getValue().getBlock());
        }
        announce(level, tower, Component.translatable("middlemanagement.annex.finished").withStyle(ChatFormatting.AQUA));
    }

    /** Tells the tower's employees who are online. */
    static void announce(ServerLevel level, TowerData.Tower tower, Component message) {
        MinecraftServer server = level.getServer();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            CareerData d = CareerService.get(p);
            if (d.hired && tower.origin.equals(d.tower) && level.dimension().equals(d.towerDim)) p.sendSystemMessage(message);
        }
    }

    /** Whether the tower is ready for its annex: someone there is Level 4 (config) and it has floor 3 for the bridge. */
    public static boolean wanted(TowerData.Tower tower) {
        return OfficeConfig.annex() && tower.annexState == NONE && tower.builtFloors >= AnnexLayout.BRIDGE_FLOOR
                && tower.highestLevel() >= OfficeConfig.annexLevel();
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (!OfficeConfig.annex() || server instanceof net.minecraft.gametest.framework.GameTestServer) return;
        int budget = OfficeConfig.floorBlocksPerTick();
        boolean slow = server.getTickCount() % 100 == 37;
        for (ServerLevel level : server.getAllLevels()) {
            for (TowerData.Tower tower : TowerData.get(level).towers().values()) {
                switch (tower.annexState) {
                    case BUILDING -> {
                        if (siteLoaded(level, tower.origin)) budget = buildSome(level, tower, budget);
                    }
                    case NONE -> {
                        if (slow && wanted(tower) && siteLoaded(level, tower.origin)) begin(level, tower, false);
                    }
                    case BLOCKED -> {
                        Long at = RECHECK.get(key(level, tower.origin));
                        if (slow && (at == null || level.getGameTime() >= at) && siteLoaded(level, tower.origin)) begin(level, tower, false);
                    }
                    default -> { }
                }
                if (budget <= 0) return;
            }
        }
    }

    // ---------------------------------------------------------------- for other systems

    /** Spots on annex floor {@code floor} (1 or 2) where escaped specimens can stand. */
    public static List<BlockPos> spots(ServerLevel level, TowerData.Tower tower, int floor, int count, RandomSource random) {
        List<BlockPos> out = new ArrayList<>();
        int y = tower.origin.getY() + TowerLayout.floorBaseY(floor) + 1;
        for (int i = 0; i < count * 12 && out.size() < count; i++) {
            int x = AnnexLayout.MIN_X + 2 + random.nextInt(AnnexLayout.MAX_X - AnnexLayout.MIN_X - 3);
            int z = AnnexLayout.MIN_Z + 3 + random.nextInt(AnnexLayout.MAX_Z - AnnexLayout.MIN_Z - 4);
            BlockPos p = new BlockPos(tower.origin.getX() + x, y, tower.origin.getZ() + z);
            if (standable(level, p) && !out.contains(p)) out.add(p);
        }
        return out;
    }

    static boolean standable(ServerLevel level, BlockPos feet) {
        return level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP)
                && level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()
                && level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty();
    }

    /** Where Dr. Pike works at this tower: his annex lab once it's open, the cafeteria before that. */
    public static BlockPos pikePost(TowerData.Tower tower) {
        return done(tower) ? AnnexLayout.PIKE_POST : com.middlemanagement.research.ResearchService.POST;
    }

    public static float pikeYaw(TowerData.Tower tower) {
        return done(tower) ? AnnexLayout.PIKE_YAW : com.middlemanagement.research.ResearchService.POST_YAW;
    }

    /** Admin: status line for the nearest tower. */
    public static Component status(TowerData.Tower tower) {
        return Component.translatable("middlemanagement.annex.status." + tower.annexState, tower.annexCursor);
    }

    /** Admin: stop building (or never build) the annex here. */
    public static void skip(ServerLevel level, TowerData.Tower tower) {
        LISTS.remove(key(level, tower.origin));
        tower.annexState = SKIPPED;
        TowerData.get(level).setDirty();
    }

    public static void forgetCaches() {
        LISTS.clear();
        RECHECK.clear();
    }

    static boolean inSite(BlockPos origin, BlockPos pos) {
        int x = pos.getX() - origin.getX(), z = pos.getZ() - origin.getZ();
        return AnnexLayout.inAnnex(x, z) || AnnexLayout.inBridge(x, z);
    }

    /** Whether a tower's annex (built or being built) covers {@code pos}. */
    public static boolean inAnnex(ServerLevel level, BlockPos pos) {
        for (TowerData.Tower t : TowerData.get(level).towers().values()) {
            if (t.annexState != NONE && t.annexState != SKIPPED && inSite(t.origin, pos)) return true;
        }
        return false;
    }
}
