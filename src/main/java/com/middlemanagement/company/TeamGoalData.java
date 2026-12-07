package com.middlemanagement.company;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Each tower's weekly team directive, and payouts owed to people who were offline when one finished. */
public final class TeamGoalData extends SavedData {
    private static final String NAME = "middlemanagement_team_goals";

    public static final class Goal {
        public long week;
        public String kind = "";
        public int target;
        public int progress;
        public boolean done;
        public final Map<UUID, Integer> contributors = new LinkedHashMap<>();

        CompoundTag save() {
            CompoundTag c = new CompoundTag();
            c.putLong("week", week);
            c.putString("kind", kind);
            c.putInt("target", target);
            c.putInt("progress", progress);
            c.putBoolean("done", done);
            ListTag list = new ListTag();
            contributors.forEach((id, n) -> {
                CompoundTag e = new CompoundTag();
                e.putUUID("id", id);
                e.putInt("n", n);
                list.add(e);
            });
            c.put("contributors", list);
            return c;
        }

        static Goal load(CompoundTag c) {
            Goal g = new Goal();
            g.week = c.getLong("week");
            g.kind = c.getString("kind");
            g.target = c.getInt("target");
            g.progress = c.getInt("progress");
            g.done = c.getBoolean("done");
            for (Tag t : c.getList("contributors", Tag.TAG_COMPOUND)) {
                CompoundTag e = (CompoundTag) t;
                g.contributors.put(e.getUUID("id"), e.getInt("n"));
            }
            return g;
        }
    }

    /** Keyed by "dimension|tower origin". */
    public final Map<String, Goal> goals = new HashMap<>();
    /** Finished team directives a player hasn't been paid for yet (they were offline). */
    public final Map<UUID, Integer> owed = new HashMap<>();

    public static TeamGoalData get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(TeamGoalData::new, TeamGoalData::load, null), NAME);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag g = new CompoundTag();
        goals.forEach((k, v) -> g.put(k, v.save()));
        tag.put("goals", g);
        ListTag list = new ListTag();
        owed.forEach((id, n) -> {
            CompoundTag e = new CompoundTag();
            e.putUUID("id", id);
            e.putInt("n", n);
            list.add(e);
        });
        tag.put("owed", list);
        return tag;
    }

    private static TeamGoalData load(CompoundTag tag, HolderLookup.Provider registries) {
        TeamGoalData data = new TeamGoalData();
        CompoundTag g = tag.getCompound("goals");
        for (String k : g.getAllKeys()) data.goals.put(k, Goal.load(g.getCompound(k)));
        for (Tag t : tag.getList("owed", Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) t;
            data.owed.put(e.getUUID("id"), e.getInt("n"));
        }
        return data;
    }
}
