package com.middlemanagement.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Every office tower the company knows about in a dimension, saved with the world
 * (data/middlemanagement_towers.dat). A tower is registered the first time someone is hired at it.
 */
public final class TowerData extends SavedData {
    private static final String NAME = "middlemanagement_towers";

    public static final class Tower {
        public final BlockPos origin;
        public int builtFloors;
        /** Highest floor the builder has been asked to reach. */
        public int targetFloors;
        /** Index into the current floor's block list while building; -1 when idle. */
        public int buildCursor = -1;
        /** Whether the starting floors still need placing (towers made with /middlemanagement tower place). */
        public boolean initialBuild;
        public final Map<BlockPos, UUID> deskOwners = new HashMap<>();
        public final Map<UUID, Integer> employeeLevels = new HashMap<>();
        /** Level 6 project: materials handed in so far, and whether the tower is fortified. */
        public final Map<String, Integer> projectProgress = new HashMap<>();
        public boolean fortified;
        /** 0.9.7: how many layers of the outside walls have their armor on, counting from the ground (see FortificationService). */
        public int armoredLayers;
        /** Round 15: someone at this tower made Company Alloy, so R&D issued its guards rifles. */
        public boolean alloyUnlocked;
        /** Round 15: game time (overworld) until which this tower's Uplink is broken; while it is, its front holds still. */
        public long uplinkDownUntil;
        /** Ticks the takeover front here has spent standing still (subtracted from the server's front). */
        public long frontLag;
        /** Round 18: each department's budget points at this tower (from department tasks). */
        public final Map<String, Integer> budgets = new HashMap<>();
        /** Round 18: the R&amp;D Annex (see AnnexService): not started, building, done, blocked by a build, or skipped. */
        public int annexState;
        public int annexCursor;
        /** 0.6.0: the Company Barracks (same states as the annex, see department/AnnexService) and its build cursor. */
        public int barracksState;
        public int barracksCursor;

        Tower(BlockPos origin, int builtFloors) {
            this.origin = origin;
            this.builtFloors = builtFloors;
            this.targetFloors = builtFloors;
        }

        public int highestLevel() {
            return employeeLevels.values().stream().mapToInt(Integer::intValue).max().orElse(0);
        }

        public boolean contains(BlockPos pos) {
            int dx = pos.getX() - origin.getX();
            int dz = pos.getZ() - origin.getZ();
            int dy = pos.getY() - origin.getY();
            return dx >= TowerLayout.SITE_MIN_X && dz >= TowerLayout.SITE_MIN_Z
                    && dx <= TowerLayout.SITE_MAX_X && dz <= TowerLayout.SITE_MAX_Z
                    && dy >= -1 && dy <= TowerLayout.height(Math.max(builtFloors, targetFloors));
        }

        public BlockPos center() {
            return origin.offset(TowerLayout.SIZE / 2, 1, TowerLayout.SIZE / 2);
        }

        CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.put("origin", NbtUtils.writeBlockPos(origin));
            tag.putInt("built", builtFloors);
            tag.putInt("target", targetFloors);
            tag.putInt("cursor", buildCursor);
            tag.putBoolean("initial", initialBuild);
            ListTag desks = new ListTag();
            deskOwners.forEach((pos, owner) -> {
                CompoundTag d = new CompoundTag();
                d.put("pos", NbtUtils.writeBlockPos(pos));
                d.putUUID("owner", owner);
                desks.add(d);
            });
            tag.put("desks", desks);
            CompoundTag levels = new CompoundTag();
            employeeLevels.forEach((id, level) -> levels.putInt(id.toString(), level));
            tag.put("employees", levels);
            CompoundTag project = new CompoundTag();
            projectProgress.forEach(project::putInt);
            tag.put("project", project);
            tag.putBoolean("fortified", fortified);
            tag.putInt("armored", armoredLayers);
            tag.putBoolean("alloy", alloyUnlocked);
            tag.putLong("uplinkDown", uplinkDownUntil);
            tag.putLong("frontLag", frontLag);
            CompoundTag budget = new CompoundTag();
            budgets.forEach(budget::putInt);
            tag.put("budgets", budget);
            tag.putInt("annex", annexState);
            tag.putInt("annexCursor", annexCursor);
            tag.putInt("barracks", barracksState);
            tag.putInt("barracksCursor", barracksCursor);
            return tag;
        }

        static Tower load(CompoundTag tag) {
            BlockPos origin = NbtUtils.readBlockPos(tag, "origin").orElse(BlockPos.ZERO);
            Tower t = new Tower(origin, tag.getInt("built"));
            t.targetFloors = Math.max(t.builtFloors, tag.getInt("target"));
            t.buildCursor = tag.contains("cursor") ? tag.getInt("cursor") : -1;
            t.initialBuild = tag.getBoolean("initial");
            for (Tag d : tag.getList("desks", Tag.TAG_COMPOUND)) {
                CompoundTag c = (CompoundTag) d;
                NbtUtils.readBlockPos(c, "pos").ifPresent(pos -> t.deskOwners.put(pos, c.getUUID("owner")));
            }
            CompoundTag levels = tag.getCompound("employees");
            for (String key : levels.getAllKeys()) {
                try {
                    t.employeeLevels.put(UUID.fromString(key), levels.getInt(key));
                } catch (IllegalArgumentException ignored) {
                    // Skip a corrupt entry rather than lose the whole tower.
                }
            }
            CompoundTag project = tag.getCompound("project");
            for (String key : project.getAllKeys()) {
                t.projectProgress.put(key, project.getInt(key));
            }
            t.fortified = tag.getBoolean("fortified");
            t.armoredLayers = tag.getInt("armored");
            t.alloyUnlocked = tag.getBoolean("alloy");
            t.uplinkDownUntil = tag.getLong("uplinkDown");
            t.frontLag = tag.getLong("frontLag");
            CompoundTag budget = tag.getCompound("budgets");
            for (String key : budget.getAllKeys()) t.budgets.put(key, budget.getInt(key));
            t.annexState = tag.getInt("annex");
            t.annexCursor = tag.getInt("annexCursor");
            t.barracksState = tag.getInt("barracks");
            t.barracksCursor = tag.getInt("barracksCursor");
            return t;
        }
    }

    private final Map<BlockPos, Tower> towers = new LinkedHashMap<>();

    public static TowerData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(TowerData::new, TowerData::load, null), NAME);
    }

    public Map<BlockPos, Tower> towers() {
        return towers;
    }

    @Nullable
    public Tower at(BlockPos origin) {
        return towers.get(origin);
    }

    @Nullable
    public Tower containing(BlockPos pos) {
        for (Tower t : towers.values()) {
            if (t.contains(pos)) return t;
        }
        return null;
    }

    public Tower register(BlockPos origin, int builtFloors) {
        Tower t = towers.computeIfAbsent(origin.immutable(), o -> new Tower(o, builtFloors));
        setDirty();
        return t;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        towers.values().forEach(t -> list.add(t.save()));
        tag.put("towers", list);
        return tag;
    }

    private static TowerData load(CompoundTag tag, HolderLookup.Provider registries) {
        TowerData data = new TowerData();
        for (Tag t : tag.getList("towers", Tag.TAG_COMPOUND)) {
            Tower tower = Tower.load((CompoundTag) t);
            data.towers.put(tower.origin, tower);
        }
        return data;
    }
}
