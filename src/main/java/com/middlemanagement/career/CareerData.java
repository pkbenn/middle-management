package com.middlemanagement.career;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.common.util.INBTSerializable;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Everything the company knows about one player. Attached to the player (see ModAttachments), saved with the
 * player file, and kept through death. Credits live here, server-side, so they can't be traded or duplicated.
 *
 * The client gets a read-only copy through {@code CareerSyncPayload} for the screens and the task tracker.
 */
public final class CareerData implements INBTSerializable<CompoundTag> {
    public boolean hired;
    public int level;
    /** Points earned toward the next level. */
    public int points;
    public long credits;
    public int tasksCompleted;

    /** Tasks the player accepted (at most {@link CareerLevels#MAX_ACTIVE_TASKS}), plus at most one directive. */
    public final List<ActiveTask> active = new ArrayList<>();
    /** Offers on the board, refreshed every Minecraft day. */
    public final List<ActiveTask> board = new ArrayList<>();
    public long boardDay = -1;
    public long rerollDay = -1;

    @Nullable
    public ActiveTask directiveOffer;
    public int directiveCharges;
    /** Real-world day (epoch day) when charges were last topped up. */
    public long directiveDay = -1;

    /** Pick-1-of-3 promotion rewards waiting for a choice. Several promotions can stack up. */
    public final List<List<RewardOption>> pendingRewards = new ArrayList<>();

    /** Keycard: serial of the current card (older prints stop working) and the level it was last raised to. */
    public int keycardSerial;
    public int keycardLevel;

    /** Client only: facts about the player's tower sent with each sync (the Level 6 project). Never saved. */
    public CompoundTag towerInfo = new CompoundTag();
    /**
     * Round-6 odds and ends, kept in one tag so new features don't each need save code: mayor questline
     * ("mayorStep", "mayorProgress"), benefits ("perk_<id>" = expiry), Employee of the Month counts, branch office
     * and drone flags. Saved and synced with everything else.
     */
    public CompoundTag extras = new CompoundTag();
    /** Client copy only: cameras, territory, perks and other company things the desk shows (see CompanyInfo). */
    public CompoundTag company = new CompoundTag();

    /** Last shop or Goop trade, for the undo button. */
    @Nullable
    public com.middlemanagement.economy.Transaction lastTransaction;

    /** Transit Pad: when the next trip is allowed (real time, ms), and the pad to return to from the lobby. */
    public long transitReadyAt;
    @Nullable
    public BlockPos transitReturn;
    public ResourceKey<Level> transitReturnDim = Level.OVERWORLD;

    /** Item ids from other mods this player has scanned into the company catalog (unlocks them in the shop). */
    public final Set<String> scanned = new HashSet<>();

    /** Overtime: tasks finished on {@link #completedDay} (a real day), and extra boards requested that day. */
    public int completedToday;
    public long completedDay = -1;
    public int overtimeRounds;

    /** Minecraft day of the last Goop ration. */
    public long rationDay = -1;

    /**
     * Biodiversity Program, counted per real week: for each sample type, {@code week * 100 + lots sold that week}
     * (read it with {@link #sampleLotsThisWeek}); every type ever sold; the week of {@link #sampleCreditsToday}, which
     * holds the credits earned from samples that week. (Field names are from when this was daily.)
     */
    public final Map<String, Long> sampleSoldDay = new HashMap<>();
    public final Set<String> samplesEverSold = new HashSet<>();
    public long sampleCapDay = -1;
    public long sampleCreditsToday;

    /** Lots of one sample type a week, the same total the old one-a-day rule allowed. */
    public static final int SAMPLE_LOTS_PER_WEEK = 7;

    public int sampleLotsThisWeek(String item) {
        long v = sampleSoldDay.getOrDefault(item, -1L);
        long week = com.middlemanagement.util.Days.realWeek();
        return v >= 0 && v / 100 == week ? (int) (v % 100) : 0;
    }

    public void setSampleLots(String item, int lots) {
        if (lots <= 0) sampleSoldDay.remove(item);
        else sampleSoldDay.put(item, com.middlemanagement.util.Days.realWeek() * 100 + lots);
    }

    /** Credits earned from samples this real week. */
    public long sampleCreditsThisWeek() {
        return sampleCapDay == com.middlemanagement.util.Days.realWeek() ? sampleCreditsToday : 0;
    }

    @Nullable
    public BlockPos tower;
    /** Dimension of {@link #tower} (towers generate in the Overworld and the End). */
    public ResourceKey<Level> towerDim = Level.OVERWORLD;
    @Nullable
    public BlockPos desk;

    public boolean hasActiveDirective() {
        return active.stream().anyMatch(t -> t.directive);
    }

    public int regularActiveCount() {
        return (int) active.stream().filter(t -> !t.directive).count();
    }

    public Optional<ActiveTask> findActive(String id) {
        return active.stream().filter(t -> t.id.equals(id)).findFirst();
    }

    /** Shop tiers follow your keycard: a promotion only opens the next tier once the card is raised at the terminal. */
    public int shopLevel() {
        return Math.min(level, keycardLevel);
    }

    public int pointsForNextLevel() {
        return level >= CareerLevels.MAX_LEVEL ? 0 : CareerLevels.pointsToReach(level + 1);
    }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        return save();
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        load(tag);
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("hired", hired);
        tag.putInt("level", level);
        tag.putInt("points", points);
        tag.putLong("credits", credits);
        tag.putInt("tasksCompleted", tasksCompleted);
        tag.put("active", saveTasks(active));
        tag.put("board", saveTasks(board));
        tag.putLong("boardDay", boardDay);
        tag.putLong("rerollDay", rerollDay);
        if (directiveOffer != null) {
            tag.put("directiveOffer", directiveOffer.save());
        }
        tag.putInt("directiveCharges", directiveCharges);
        tag.putLong("directiveDay", directiveDay);
        ListTag rewards = new ListTag();
        for (List<RewardOption> choice : pendingRewards) {
            ListTag options = new ListTag();
            choice.forEach(o -> options.add(o.save()));
            rewards.add(options);
        }
        tag.put("pendingRewards", rewards);
        tag.putLong("rationDay", rationDay);
        if (lastTransaction != null) tag.put("lastTransaction", lastTransaction.save());
        tag.putLong("transitReadyAt", transitReadyAt);
        if (transitReturn != null) {
            tag.put("transitReturn", NbtUtils.writeBlockPos(transitReturn));
            tag.putString("transitReturnDim", transitReturnDim.location().toString());
        }
        ListTag scannedList = new ListTag();
        scanned.forEach(s -> scannedList.add(StringTag.valueOf(s)));
        tag.put("scanned", scannedList);
        tag.putInt("keycardSerial", keycardSerial);
        tag.putInt("keycardLevel", keycardLevel);
        tag.putInt("completedToday", completedToday);
        tag.putLong("completedDay", completedDay);
        tag.putInt("overtimeRounds", overtimeRounds);
        CompoundTag sold = new CompoundTag();
        sampleSoldDay.forEach(sold::putLong);
        tag.put("sampleSoldDay", sold);
        ListTag ever = new ListTag();
        samplesEverSold.forEach(s -> ever.add(StringTag.valueOf(s)));
        tag.put("samplesEverSold", ever);
        tag.putLong("sampleCapDay", sampleCapDay);
        tag.putLong("sampleCreditsToday", sampleCreditsToday);
        if (tower != null) {
            tag.put("tower", NbtUtils.writeBlockPos(tower));
        }
        if (desk != null) {
            tag.put("desk", NbtUtils.writeBlockPos(desk));
        }
        tag.putString("towerDim", towerDim.location().toString());
        tag.put("extras", extras.copy());
        return tag;
    }

    public void load(CompoundTag tag) {
        hired = tag.getBoolean("hired");
        level = CareerLevels.clamp(tag.getInt("level"));
        points = tag.getInt("points");
        credits = tag.getLong("credits");
        tasksCompleted = tag.getInt("tasksCompleted");
        loadTasks(tag.getList("active", Tag.TAG_COMPOUND), active);
        loadTasks(tag.getList("board", Tag.TAG_COMPOUND), board);
        boardDay = tag.contains("boardDay") ? tag.getLong("boardDay") : -1;
        rerollDay = tag.contains("rerollDay") ? tag.getLong("rerollDay") : -1;
        directiveOffer = tag.contains("directiveOffer") ? ActiveTask.load(tag.getCompound("directiveOffer")) : null;
        directiveCharges = tag.getInt("directiveCharges");
        directiveDay = tag.contains("directiveDay") ? tag.getLong("directiveDay") : -1;
        pendingRewards.clear();
        for (Tag t : tag.getList("pendingRewards", Tag.TAG_LIST)) {
            List<RewardOption> choice = new ArrayList<>();
            for (Tag o : (ListTag) t) {
                choice.add(RewardOption.load((CompoundTag) o));
            }
            pendingRewards.add(choice);
        }
        rationDay = tag.contains("rationDay") ? tag.getLong("rationDay") : -1;
        towerInfo = tag.getCompound("towerInfo");
        company = tag.getCompound("company");
        lastTransaction = tag.contains("lastTransaction")
                ? com.middlemanagement.economy.Transaction.load(tag.getCompound("lastTransaction")) : null;
        transitReadyAt = tag.getLong("transitReadyAt");
        transitReturn = NbtUtils.readBlockPos(tag, "transitReturn").orElse(null);
        ResourceLocation rdim = tag.contains("transitReturnDim") ? ResourceLocation.tryParse(tag.getString("transitReturnDim")) : null;
        transitReturnDim = rdim != null ? ResourceKey.create(Registries.DIMENSION, rdim) : Level.OVERWORLD;
        scanned.clear();
        for (Tag t : tag.getList("scanned", Tag.TAG_STRING)) scanned.add(t.getAsString());
        keycardSerial = tag.getInt("keycardSerial");
        keycardLevel = tag.getInt("keycardLevel");
        completedToday = tag.getInt("completedToday");
        completedDay = tag.contains("completedDay") ? tag.getLong("completedDay") : -1;
        overtimeRounds = tag.getInt("overtimeRounds");
        sampleSoldDay.clear();
        CompoundTag sold = tag.getCompound("sampleSoldDay");
        for (String key : sold.getAllKeys()) {
            sampleSoldDay.put(key, sold.getLong(key));
        }
        samplesEverSold.clear();
        for (Tag t : tag.getList("samplesEverSold", Tag.TAG_STRING)) {
            samplesEverSold.add(t.getAsString());
        }
        sampleCapDay = tag.contains("sampleCapDay") ? tag.getLong("sampleCapDay") : -1;
        sampleCreditsToday = tag.getLong("sampleCreditsToday");
        tower = NbtUtils.readBlockPos(tag, "tower").orElse(null);
        desk = NbtUtils.readBlockPos(tag, "desk").orElse(null);
        extras = tag.getCompound("extras").copy();
        ResourceLocation dim = tag.contains("towerDim") ? ResourceLocation.tryParse(tag.getString("towerDim")) : null;
        towerDim = dim != null ? ResourceKey.create(Registries.DIMENSION, dim) : Level.OVERWORLD;
    }

    private static ListTag saveTasks(List<ActiveTask> tasks) {
        ListTag list = new ListTag();
        tasks.forEach(t -> list.add(t.save()));
        return list;
    }

    private static void loadTasks(ListTag list, List<ActiveTask> into) {
        into.clear();
        for (Tag t : list) {
            into.add(ActiveTask.load((CompoundTag) t));
        }
    }
}
