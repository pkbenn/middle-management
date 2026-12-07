package com.middlemanagement.ending;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.UUID;

/**
 * Whether the Level 12 takeover has started on this server, and how far it has got. Saved with the world
 * (data/middlemanagement_takeover.dat). One record for the whole server: the first employee to reach Level 12 starts it.
 */
public final class TakeoverData extends SavedData {
    private static final String NAME = "middlemanagement_takeover";

    /** Whether the creep is running right now. */
    public boolean active;
    /** Whether it has ever started (stays true after a pause, so the guards and the grass remember). */
    public boolean begun;
    /** Game ticks the creep has been running, which sets how far the front has moved. */
    public long ticks;
    /** Set by "takeover undo": Goop Grass near players turns back into grass, and deaths stop feeding it. */
    public boolean reverting;
    /** Who set it off, for the status command. */
    public UUID by;
    public String byName = "";
    /** Round 15: Brian was sent home. The grass stops for good: no creep, no growth from deaths, no sightings. */
    public boolean stalemate;
    /** How many times he's been beaten (union.rematch lets the pyramid call him again). */
    public int brianDefeats;
    /** Round 17: the highest career level any employee on this server has reached. Sets the early stages. */
    public int peakLevel;
    /** Round 17: game ticks the expansion stage (before the takeover) has been creeping. */
    public long expansionTicks;
    /** Round 17: an admin stopped or undid it. Nothing creeps again, early stages included, until "takeover start". */
    public boolean halted;

    public static TakeoverData get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(TakeoverData::new, TakeoverData::load, null), NAME);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean("active", active);
        tag.putBoolean("begun", begun);
        tag.putLong("ticks", ticks);
        tag.putBoolean("reverting", reverting);
        if (by != null) tag.putUUID("by", by);
        tag.putString("byName", byName);
        tag.putBoolean("stalemate", stalemate);
        tag.putInt("brianDefeats", brianDefeats);
        tag.putInt("peakLevel", peakLevel);
        tag.putLong("expansionTicks", expansionTicks);
        tag.putBoolean("halted", halted);
        return tag;
    }

    private static TakeoverData load(CompoundTag tag, HolderLookup.Provider registries) {
        TakeoverData data = new TakeoverData();
        data.active = tag.getBoolean("active");
        data.begun = tag.getBoolean("begun") || data.active;
        data.ticks = tag.getLong("ticks");
        data.reverting = tag.getBoolean("reverting");
        data.by = tag.hasUUID("by") ? tag.getUUID("by") : null;
        data.byName = tag.getString("byName");
        data.stalemate = tag.getBoolean("stalemate");
        data.brianDefeats = tag.getInt("brianDefeats");
        data.peakLevel = tag.getInt("peakLevel");
        data.expansionTicks = tag.getLong("expansionTicks");
        // Saves from before round 17: a takeover that had begun and was paused stays paused.
        data.halted = tag.contains("halted") ? tag.getBoolean("halted") : data.begun && !data.active && !data.stalemate;
        return data;
    }
}
