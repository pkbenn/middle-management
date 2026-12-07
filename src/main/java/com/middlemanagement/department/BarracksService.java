package com.middlemanagement.department;

import com.middlemanagement.OfficeConfig;
import com.middlemanagement.worldgen.TowerData;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * The Company Barracks (0.6.0): where field employees sleep. Every tower gets one, levelled and built by the crew like
 * the R&amp;D Annex (see {@link Outbuildings}), as soon as the tower stands and someone's near it. Eight bunks.
 */
public final class BarracksService {
    private BarracksService() {}

    public static final Outbuildings.Kind KIND = new Outbuildings.Kind() {
        @Override public String id() { return "barracks"; }
        @Override public int minX() { return BarracksLayout.MIN_X; }
        @Override public int maxX() { return BarracksLayout.MAX_X; }
        @Override public int minZ() { return BarracksLayout.MIN_Z; }
        @Override public int maxZ() { return BarracksLayout.MAX_Z; }
        @Override public void forEachBlock(java.util.function.BiConsumer<BlockPos, BlockState> out) { BarracksLayout.forEachBlock(out); }
        @Override public void forEachChecked(java.util.function.Consumer<BlockPos> out) { BarracksLayout.forEachChecked(out); }
        @Override public int state(TowerData.Tower t) { return t.barracksState; }
        @Override public void setState(TowerData.Tower t, int state) { t.barracksState = state; }
        @Override public int cursor(TowerData.Tower t) { return t.barracksCursor; }
        @Override public void setCursor(TowerData.Tower t, int cursor) { t.barracksCursor = cursor; }
        @Override public boolean wanted(TowerData.Tower t) { return BarracksService.wanted(t); }
        @Override public boolean enabled() { return OfficeConfig.barracks(); }
    };

    public static boolean wanted(TowerData.Tower tower) {
        return OfficeConfig.barracks() && tower.barracksState == Outbuildings.NONE && tower.builtFloors >= 1;
    }

    public static boolean done(TowerData.Tower tower) {
        return tower.barracksState == Outbuildings.DONE;
    }

    @Nullable
    public static BlockPos begin(ServerLevel level, TowerData.Tower tower, boolean force) {
        return Outbuildings.begin(level, tower, KIND, force);
    }

    public static int buildSome(ServerLevel level, TowerData.Tower tower, int budget) {
        return Outbuildings.buildSome(level, tower, KIND, budget);
    }

    public static Component status(TowerData.Tower tower) {
        return Outbuildings.status(tower, KIND);
    }

    public static void skip(ServerLevel level, TowerData.Tower tower) {
        Outbuildings.skip(level, tower, KIND);
    }

    /** The head half of each bunk at this tower, in the world. */
    public static List<BlockPos> beds(TowerData.Tower tower) {
        List<BlockPos> out = new ArrayList<>();
        for (BlockPos rel : BarracksLayout.beds()) out.add(tower.origin.offset(rel));
        return out;
    }

    /** Just inside the door: where someone arriving unseen turns up. */
    public static BlockPos inside(TowerData.Tower tower) {
        return tower.origin.offset(BarracksLayout.INSIDE);
    }

    /**
     * A bunk nobody is in or heading for, or null. {@code taken} says whether someone else is already heading for a
     * bed. A bed marked occupied with nobody in it (a server stopped mid-night) is freed.
     */
    @Nullable
    public static BlockPos freeBed(ServerLevel level, TowerData.Tower tower, Predicate<BlockPos> taken) {
        if (!done(tower)) return null;
        for (BlockPos head : beds(tower)) {
            if (!level.isLoaded(head)) continue;
            BlockState s = level.getBlockState(head);
            if (!(s.getBlock() instanceof BedBlock) || s.getValue(BedBlock.PART) != BedPart.HEAD) continue;
            if (taken.test(head)) continue;
            if (s.getValue(BedBlock.OCCUPIED)) {
                boolean someone = !level.getEntitiesOfClass(LivingEntity.class, new AABB(head).inflate(1.0),
                        e -> e.getSleepingPos().map(head::equals).orElse(false)).isEmpty();
                if (someone) continue;
                level.setBlock(head, s.setValue(BedBlock.OCCUPIED, false), 3);
            }
            return head;
        }
        return null;
    }
}
