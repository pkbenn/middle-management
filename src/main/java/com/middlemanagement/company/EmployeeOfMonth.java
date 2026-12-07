package com.middlemanagement.company;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.registry.ModItems;
import com.middlemanagement.util.Days;
import com.middlemanagement.util.ItemMatch;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Employee of the Month (counted per real week, because nobody waits a month on a friends' server). Whoever files the
 * most tasks in a week wins: a server-wide announcement, a named plaque, and 10% more pay for the next week. Last
 * week's winner sits the next one out, so the friend with the lightest job doesn't win every week, and everyone who
 * files {@link #STEADY_TASKS} or more in a week gets {@link #STEADY_PERCENT}% more pay for the next one.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class EmployeeOfMonth {
    public static final long BONUS_MS = Benefits.WEEK_MS;
    public static final int STEADY_TASKS = 15;
    public static final int STEADY_PERCENT = 5;

    private EmployeeOfMonth() {}

    public static long week() {
        return Days.realDay() / 7;
    }

    public static final class Data extends SavedData {
        private static final String NAME = "middlemanagement_eotm";
        private static final SavedData.Factory<Data> FACTORY = new SavedData.Factory<>(Data::new, Data::load, null);
        public long week = -1;
        public final Map<UUID, Integer> counts = new HashMap<>();
        public final Map<UUID, String> names = new HashMap<>();
        public String lastWinner = "";
        public long lastWeek = -1;
        /** Winners who were offline when they won: they get their plaque on next login. */
        public final Map<UUID, Long> unclaimed = new HashMap<>();
        /** Last week's winner, who can't win this week. */
        @org.jetbrains.annotations.Nullable
        public UUID lastWinnerId;
        /** Steady workers who were offline when the week closed: their bonus starts on next login. */
        public final java.util.Set<UUID> steadyUnclaimed = new java.util.HashSet<>();

        public static Data get(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
        }

        private static Data load(CompoundTag tag, HolderLookup.Provider registries) {
            Data d = new Data();
            d.week = tag.getLong("week");
            CompoundTag counts = tag.getCompound("counts");
            CompoundTag names = tag.getCompound("names");
            for (String k : counts.getAllKeys()) {
                try {
                    UUID id = UUID.fromString(k);
                    d.counts.put(id, counts.getInt(k));
                    d.names.put(id, names.getString(k));
                } catch (IllegalArgumentException ignored) {
                }
            }
            d.lastWinner = tag.getString("lastWinner");
            d.lastWeek = tag.contains("lastWeek") ? tag.getLong("lastWeek") : -1;
            CompoundTag un = tag.getCompound("unclaimed");
            for (String k : un.getAllKeys()) {
                try {
                    d.unclaimed.put(UUID.fromString(k), un.getLong(k));
                } catch (IllegalArgumentException ignored) {
                }
            }
            if (tag.hasUUID("lastWinnerId")) d.lastWinnerId = tag.getUUID("lastWinnerId");
            for (net.minecraft.nbt.Tag t : tag.getList("steadyUnclaimed", net.minecraft.nbt.Tag.TAG_INT_ARRAY)) {
                d.steadyUnclaimed.add(net.minecraft.nbt.NbtUtils.loadUUID(t));
            }
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            tag.putLong("week", week);
            CompoundTag counts = new CompoundTag();
            CompoundTag names = new CompoundTag();
            counts.getAllKeys();
            for (var e : this.counts.entrySet()) {
                counts.putInt(e.getKey().toString(), e.getValue());
                names.putString(e.getKey().toString(), this.names.getOrDefault(e.getKey(), "?"));
            }
            tag.put("counts", counts);
            tag.put("names", names);
            tag.putString("lastWinner", lastWinner);
            tag.putLong("lastWeek", lastWeek);
            CompoundTag un = new CompoundTag();
            for (var e : unclaimed.entrySet()) un.putLong(e.getKey().toString(), e.getValue());
            tag.put("unclaimed", un);
            if (lastWinnerId != null) tag.putUUID("lastWinnerId", lastWinnerId);
            net.minecraft.nbt.ListTag steady = new net.minecraft.nbt.ListTag();
            for (UUID id : steadyUnclaimed) steady.add(net.minecraft.nbt.NbtUtils.createUUID(id));
            tag.put("steadyUnclaimed", steady);
            return tag;
        }
    }

    /** A task was filed: count it toward this week. */
    public static void recordTask(ServerPlayer player) {
        Data d = Data.get(player.server);
        roll(player.server, d);
        d.counts.merge(player.getUUID(), 1, Integer::sum);
        d.names.put(player.getUUID(), player.getGameProfile().getName());
        d.setDirty();
    }

    public static boolean bonus(CareerData data) {
        return data.extras.getLong("eotmBonusUntil") > System.currentTimeMillis();
    }

    /** Filed {@link #STEADY_TASKS}+ tasks last week: a small raise for the week after. */
    public static boolean steady(CareerData data) {
        return data.extras.getLong("eotmSteadyUntil") > System.currentTimeMillis();
    }

    /** Extra pay percent from this program right now. */
    public static int payBonusPercent(CareerData data) {
        return (bonus(data) ? 10 : 0) + (steady(data) ? STEADY_PERCENT : 0);
    }

    /** For the desk: last winner, this week's leader, your count and rank. */
    public static CompoundTag info(ServerPlayer player) {
        Data d = Data.get(player.server);
        roll(player.server, d);
        CompoundTag tag = new CompoundTag();
        tag.putString("last", d.lastWinner);
        int mine = d.counts.getOrDefault(player.getUUID(), 0);
        int rank = 1;
        UUID leader = null;
        for (var e : d.counts.entrySet()) {
            if (e.getValue() > mine) rank++;
            if (leader == null || e.getValue() > d.counts.get(leader)) leader = e.getKey();
        }
        tag.putInt("mine", mine);
        tag.putInt("rank", mine == 0 ? 0 : rank);
        if (leader != null) {
            tag.putString("leader", d.names.getOrDefault(leader, "?"));
            tag.putInt("leaderCount", d.counts.get(leader));
        }
        tag.putLong("daysLeft", 7 - Days.realDay() % 7);
        tag.putBoolean("bonus", bonus(CareerService.get(player)));
        return tag;
    }

    private static void roll(MinecraftServer server, Data d) {
        long now = week();
        if (d.week == now) return;
        if (d.week >= 0 && !d.counts.isEmpty()) {
            UUID best = null;
            for (var e : d.counts.entrySet()) {
                if (e.getKey().equals(d.lastWinnerId)) continue; // sits this one out
                if (best == null || e.getValue() > d.counts.get(best)) best = e.getKey();
            }
            for (var e : d.counts.entrySet()) {
                if (e.getValue() < STEADY_TASKS) continue;
                ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
                if (p != null) steadyAward(p);
                else d.steadyUnclaimed.add(e.getKey());
            }
            d.lastWinnerId = best;
            if (best != null) {
                String name = d.names.getOrDefault(best, "?");
                int count = d.counts.get(best);
                d.lastWinner = name;
                d.lastWeek = d.week;
                server.getPlayerList().broadcastSystemMessage(Component.translatable("middlemanagement.eotm.announce", name, count)
                        .withStyle(ChatFormatting.GOLD), false);
                ServerPlayer winner = server.getPlayerList().getPlayer(best);
                if (winner != null) award(winner, d.week);
                else d.unclaimed.put(best, d.week);
            }
        }
        d.week = now;
        d.counts.clear();
        d.setDirty();
    }

    private static void award(ServerPlayer winner, long week) {
        CareerData data = CareerService.get(winner);
        data.extras.putLong("eotmBonusUntil", System.currentTimeMillis() + BONUS_MS);
        data.extras.putInt("eotmWins", data.extras.getInt("eotmWins") + 1);
        ItemStack plaque = new ItemStack(ModItems.EOTM_PLAQUE.get());
        plaque.set(DataComponents.CUSTOM_NAME, Component.translatable("middlemanagement.eotm.plaque_name",
                winner.getGameProfile().getName(), week + 1).withStyle(ChatFormatting.GOLD));
        ItemMatch.give(winner, plaque, 1);
        winner.displayClientMessage(Component.translatable("middlemanagement.eotm.you").withStyle(ChatFormatting.GOLD), false);
        CareerService.sync(winner);
    }

    private static void steadyAward(ServerPlayer player) {
        CareerData data = CareerService.get(player);
        data.extras.putLong("eotmSteadyUntil", System.currentTimeMillis() + BONUS_MS);
        player.displayClientMessage(Component.translatable("middlemanagement.eotm.steady", STEADY_PERCENT).withStyle(ChatFormatting.GREEN), false);
        CareerService.sync(player);
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 1200 == 0) roll(event.getServer(), Data.get(event.getServer()));
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Data d = Data.get(player.server);
        Long week = d.unclaimed.remove(player.getUUID());
        if (week != null) {
            d.setDirty();
            award(player, week);
        }
        if (d.steadyUnclaimed.remove(player.getUUID())) {
            d.setDirty();
            steadyAward(player);
        }
    }
}
