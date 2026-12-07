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
 * The R&amp;D Annex (round 18). The first time anyone at a tower reaches Level 4 (and the tower has floor 3 for the sky
 * bridge), a crew levels the lot west of the tower and builds the annex block by block like a new floor, at no cost. The
 * lot, the levelling and the "Clear the Lot" assignment are shared with the Company Barracks: see {@link Outbuildings}.
 * When it's done Dr. Pike moves into his new lab and containment breaches happen there.
 */
public final class AnnexService {
    public static final int NONE = Outbuildings.NONE, BUILDING = Outbuildings.BUILDING, DONE = Outbuildings.DONE,
            BLOCKED = Outbuildings.BLOCKED, SKIPPED = Outbuildings.SKIPPED;

    private AnnexService() {}

    /** The annex as one of the crew's outbuildings. */
    public static final Outbuildings.Kind KIND = new Outbuildings.Kind() {
        @Override public String id() { return "annex"; }
        @Override public int minX() { return AnnexLayout.MIN_X; }
        @Override public int maxX() { return AnnexLayout.MAX_X; }
        @Override public int minZ() { return AnnexLayout.MIN_Z; }
        @Override public int maxZ() { return AnnexLayout.MAX_Z; }
        @Override public void forEachBlock(java.util.function.BiConsumer<BlockPos, BlockState> out) { AnnexLayout.forEachBlock(out); }
        @Override public void forEachChecked(java.util.function.Consumer<BlockPos> out) { AnnexLayout.forEachChecked(out); }
        @Override public int state(TowerData.Tower t) { return t.annexState; }
        @Override public void setState(TowerData.Tower t, int state) { t.annexState = state; }
        @Override public int cursor(TowerData.Tower t) { return t.annexCursor; }
        @Override public void setCursor(TowerData.Tower t, int cursor) { t.annexCursor = cursor; }
        @Override public boolean wanted(TowerData.Tower t) { return AnnexService.wanted(t); }
        @Override public boolean enabled() { return OfficeConfig.annex(); }
    };

    public static boolean done(TowerData.Tower tower) {
        return tower.annexState == DONE;
    }

    /** Whether the crew may build over this block: it's air, something growing, or natural ground. */
    public static boolean isNatural(BlockState s) {
        return Outbuildings.isNatural(s);
    }

    /** The first block in {@code positions} that a player must have put there, or null if it's all natural. */
    @Nullable
    public static BlockPos firstObstruction(ServerLevel level, Iterable<BlockPos> positions) {
        List<BlockPos> in = Outbuildings.obstructions(level, positions, 1);
        return in.isEmpty() ? null : in.get(0);
    }

    /** Starts the annex at {@code tower}. Returns where it's blocked, or null if the crew started. */
    @Nullable
    public static BlockPos begin(ServerLevel level, TowerData.Tower tower, boolean force) {
        return Outbuildings.begin(level, tower, KIND, force);
    }

    /** Levels, pours and places up to {@code budget} blocks' worth of the annex. Returns the budget left. */
    public static int buildSome(ServerLevel level, TowerData.Tower tower, int budget) {
        return Outbuildings.buildSome(level, tower, KIND, budget);
    }

    /** Whether the tower is ready for its annex: someone there is Level 4 (config) and it has floor 3 for the bridge. */
    public static boolean wanted(TowerData.Tower tower) {
        return OfficeConfig.annex() && tower.annexState == NONE && tower.builtFloors >= AnnexLayout.BRIDGE_FLOOR
                && tower.highestLevel() >= OfficeConfig.annexLevel();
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
        return Outbuildings.status(tower, KIND);
    }

    /** Admin: stop building (or never build) the annex here. */
    public static void skip(ServerLevel level, TowerData.Tower tower) {
        Outbuildings.skip(level, tower, KIND);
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
