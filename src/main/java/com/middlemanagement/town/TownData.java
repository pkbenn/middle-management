package com.middlemanagement.town;

import com.middlemanagement.outreach.TerritoryData;
import com.middlemanagement.outreach.VillageService;
import com.middlemanagement.outreach.Villages;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Round 20 (villages): every village a player has walked into, whatever mod generated it, plus the news going round
 * and the caravans on the road. Kept on the overworld like the company's other world-wide records.
 */
public final class TownData extends SavedData {
    private static final String NAME = "middlemanagement_towns";
    private static final SavedData.Factory<TownData> FACTORY = new SavedData.Factory<>(TownData::new, TownData::load, null);

    public final List<Town> towns = new ArrayList<>();
    public final List<News> news = new ArrayList<>();
    public final List<Caravan> caravans = new ArrayList<>();
    private int nextTown = 1, nextNews = 1, nextCaravan = 1;

    public static TownData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    // ------------------------------------------------------------------ towns

    /** A village: found by its bell. */
    public static final class Town {
        public int id;
        public ResourceKey<Level> dim = Level.OVERWORLD;
        public BlockPos bell = BlockPos.ZERO;
        public long found;
        /** Where the market stall went, once built. */
        @Nullable
        public BlockPos stall;
        public int stallTries;
        /** The full market (partner villages), once finished. */
        public boolean market;
        /** Buildings the company's crews have finished here (the market not counted). */
        public int grown;
        /** Overworld day the last building was finished (or the market, or the partnership). */
        public long lastBuilt = -1;
        /** What's under construction, if anything. */
        @Nullable
        public Build build;
        /** Player trades with villagers here, by overworld day (only the last week is kept). */
        public final java.util.TreeMap<Long, Integer> trades = new java.util.TreeMap<>();
        /** Extra trade-like credit from caravans arriving or leaving, same week window. */
        public final java.util.TreeMap<Long, Integer> caravanTrade = new java.util.TreeMap<>();
        /** The prosperity score (0..100), worked out while a player was near; and its parts, for the wiki and tests. */
        public int prosperity, population, safety, goop;
        /** News this village has heard early, from a caravan. */
        public final Set<Integer> heard = new HashSet<>();
        /** Overworld day the company last paid its dividend for this village. */
        public long dividendDay = -1;
        /** Credits owed to the partner who signed it, waiting for them to come online. */
        public long owed;
        /** Round 21: where the market square stands and which way it faces, once built. */
        @Nullable
        public BlockPos marketAt;
        public Direction marketFacing = Direction.NORTH;
        /** Round 21: requests on the notice board, festival and market-day state ({@link RequestService}, {@link MarketDayService}). */
        public CompoundTag extra = new CompoundTag();

        /** The name villagers use: the partner village's name, or the homely name its bell always gets. */
        public String name(MinecraftServer server) {
            TerritoryData.Village v = partner(server);
            if (v != null && !v.name.isEmpty()) return v.name;
            return VillageService.suggestName(bell, dim);
        }

        /** The company partnership here, if the village has one (liberated or not). */
        @Nullable
        public TerritoryData.Village partner(MinecraftServer server) {
            return TerritoryData.get(server).villageAt(dim, bell);
        }

        public boolean isPartner(MinecraftServer server) {
            TerritoryData.Village v = partner(server);
            return v != null && !v.liberated;
        }

        public int tradesThisWeek(long today) {
            int n = 0;
            for (var e : trades.tailMap(today - 6).entrySet()) n += e.getValue();
            for (var e : caravanTrade.tailMap(today - 6).entrySet()) n += e.getValue();
            return n;
        }

        public void addTrade(long today, int n, boolean caravan) {
            var map = caravan ? caravanTrade : trades;
            map.merge(today, n, Integer::sum);
            map.headMap(today - 7).clear();
        }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putInt("id", id);
            t.putString("dim", dim.location().toString());
            t.putLong("bell", bell.asLong());
            t.putLong("found", found);
            if (stall != null) t.putLong("stall", stall.asLong());
            t.putInt("stallTries", stallTries);
            t.putBoolean("market", market);
            t.putInt("grown", grown);
            t.putLong("lastBuilt", lastBuilt);
            if (build != null) t.put("build", build.save());
            t.put("trades", days(trades));
            t.put("caravanTrade", days(caravanTrade));
            t.putInt("prosperity", prosperity);
            t.putInt("population", population);
            t.putInt("safety", safety);
            t.putInt("goop", goop);
            t.put("heard", new IntArrayTag(new ArrayList<>(heard)));
            t.putLong("dividendDay", dividendDay);
            t.putLong("owed", owed);
            if (marketAt != null) t.putLong("marketAt", marketAt.asLong());
            t.putString("marketFacing", marketFacing.getName());
            t.put("extra", extra);
            return t;
        }

        @Nullable
        static Town load(CompoundTag t) {
            ResourceLocation dim = ResourceLocation.tryParse(t.getString("dim"));
            if (dim == null) return null;
            Town town = new Town();
            town.id = t.getInt("id");
            town.dim = ResourceKey.create(Registries.DIMENSION, dim);
            town.bell = BlockPos.of(t.getLong("bell"));
            town.found = t.getLong("found");
            if (t.contains("stall")) town.stall = BlockPos.of(t.getLong("stall"));
            town.stallTries = t.getInt("stallTries");
            town.market = t.getBoolean("market");
            town.grown = t.getInt("grown");
            town.lastBuilt = t.contains("lastBuilt") ? t.getLong("lastBuilt") : -1;
            if (t.contains("build")) town.build = Build.load(t.getCompound("build"));
            readDays(t.getCompound("trades"), town.trades);
            readDays(t.getCompound("caravanTrade"), town.caravanTrade);
            town.prosperity = t.getInt("prosperity");
            town.population = t.getInt("population");
            town.safety = t.getInt("safety");
            town.goop = t.getInt("goop");
            for (int i : t.getIntArray("heard")) town.heard.add(i);
            town.dividendDay = t.contains("dividendDay") ? t.getLong("dividendDay") : -1;
            town.owed = t.getLong("owed");
            if (t.contains("marketAt")) town.marketAt = BlockPos.of(t.getLong("marketAt"));
            Direction mf = Direction.byName(t.getString("marketFacing"));
            town.marketFacing = mf != null && mf.getAxis().isHorizontal() ? mf : Direction.NORTH;
            town.extra = t.getCompound("extra");
            return town;
        }
    }

    private static CompoundTag days(java.util.TreeMap<Long, Integer> map) {
        CompoundTag c = new CompoundTag();
        map.forEach((day, n) -> c.putInt(Long.toString(day), n));
        return c;
    }

    private static void readDays(CompoundTag c, java.util.TreeMap<Long, Integer> into) {
        for (String k : c.getAllKeys()) {
            try {
                into.put(Long.parseLong(k), c.getInt(k));
            } catch (NumberFormatException ignored) {
            }
        }
    }

    /** A building going up: what, where, which way it faces, its wood, and how many blocks are already placed. */
    public static final class Build {
        public String kind = "";
        public BlockPos origin = BlockPos.ZERO;
        public Direction facing = Direction.NORTH;
        public String palette = "oak";
        public int placed;
        @Nullable
        public UUID contractor;

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putString("kind", kind);
            t.putLong("origin", origin.asLong());
            t.putString("facing", facing.getName());
            t.putString("palette", palette);
            t.putInt("placed", placed);
            if (contractor != null) t.putUUID("contractor", contractor);
            return t;
        }

        static Build load(CompoundTag t) {
            Build b = new Build();
            b.kind = t.getString("kind");
            b.origin = BlockPos.of(t.getLong("origin"));
            Direction d = Direction.byName(t.getString("facing"));
            b.facing = d == null || d.getAxis().isVertical() ? Direction.NORTH : d;
            b.palette = t.getString("palette");
            b.placed = t.getInt("placed");
            if (t.hasUUID("contractor")) b.contractor = t.getUUID("contractor");
            return b;
        }
    }

    @Nullable
    public Town townAt(ResourceKey<Level> dim, BlockPos pos) {
        Town best = null;
        double bestD = (double) Villages.RADIUS * Villages.RADIUS;
        for (Town t : towns) {
            if (!t.dim.equals(dim)) continue;
            double dx = t.bell.getX() - pos.getX(), dz = t.bell.getZ() - pos.getZ();
            double d = dx * dx + dz * dz;
            if (d <= bestD) {
                bestD = d;
                best = t;
            }
        }
        return best;
    }

    @Nullable
    public Town town(int id) {
        for (Town t : towns) if (t.id == id) return t;
        return null;
    }

    public Town addTown(ResourceKey<Level> dim, BlockPos bell, long day) {
        Town t = new Town();
        t.id = nextTown++;
        t.dim = dim;
        t.bell = bell.immutable();
        t.found = day;
        towns.add(t);
        setDirty();
        return t;
    }

    public void removeTown(Town t) {
        if (towns.remove(t)) {
            caravans.removeIf(c -> c.from == t.id || c.to == t.id);
            setDirty();
        }
    }

    // ------------------------------------------------------------------ news

    /** Something people talk about: who did it, where, and when (overworld day-time ticks). */
    public static final class News {
        public int id;
        public String kind = "";
        /** The name in the story: a player, or a village for caravan news. */
        public String subject = "";
        @Nullable
        public UUID player;
        /** Where it started spreading from (in the overworld for things that happened elsewhere). */
        public BlockPos origin = BlockPos.ZERO;
        public ResourceKey<Level> dim = Level.OVERWORLD;
        public long time;

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putInt("id", id);
            t.putString("kind", kind);
            t.putString("subject", subject);
            if (player != null) t.putUUID("player", player);
            t.putLong("origin", origin.asLong());
            t.putString("dim", dim.location().toString());
            t.putLong("time", time);
            return t;
        }

        @Nullable
        static News load(CompoundTag t) {
            ResourceLocation dim = ResourceLocation.tryParse(t.getString("dim"));
            if (dim == null) return null;
            News n = new News();
            n.id = t.getInt("id");
            n.kind = t.getString("kind");
            n.subject = t.getString("subject");
            if (t.hasUUID("player")) n.player = t.getUUID("player");
            n.origin = BlockPos.of(t.getLong("origin"));
            n.dim = ResourceKey.create(Registries.DIMENSION, dim);
            n.time = t.getLong("time");
            return n;
        }
    }

    public News addNews(String kind, String subject, @Nullable UUID player, ResourceKey<Level> dim, BlockPos origin, long time) {
        News n = new News();
        n.id = nextNews++;
        n.kind = kind;
        n.subject = subject;
        n.player = player;
        n.dim = dim;
        n.origin = origin.immutable();
        n.time = time;
        news.add(n);
        setDirty();
        return n;
    }

    // ------------------------------------------------------------------ caravans

    /** A caravan on the road between two villages. */
    public static final class Caravan {
        public int id;
        public int from, to;
        /** Blocks covered so far along the straight line from one bell to the other. */
        public double traveled;
        /** Game time (ticks) {@link #traveled} was last brought up to date. */
        public long updated;
        /** The trader, while the caravan is out where a player can see it. */
        @Nullable
        public UUID trader;
        /** News the caravan picked up where it set out (handed on when it arrives). */
        public final Set<Integer> carries = new HashSet<>();
        /** Game time it last made real progress while walking (to spot one that's stuck). */
        public long progressAt;

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putInt("id", id);
            t.putInt("from", from);
            t.putInt("to", to);
            t.putDouble("traveled", traveled);
            t.putLong("updated", updated);
            if (trader != null) t.putUUID("trader", trader);
            t.put("carries", new IntArrayTag(new ArrayList<>(carries)));
            return t;
        }

        static Caravan load(CompoundTag t) {
            Caravan c = new Caravan();
            c.id = t.getInt("id");
            c.from = t.getInt("from");
            c.to = t.getInt("to");
            c.traveled = t.getDouble("traveled");
            c.updated = t.getLong("updated");
            if (t.hasUUID("trader")) c.trader = t.getUUID("trader");
            for (int i : t.getIntArray("carries")) c.carries.add(i);
            return c;
        }
    }

    public Caravan addCaravan(int from, int to, long now) {
        Caravan c = new Caravan();
        c.id = nextCaravan++;
        c.from = from;
        c.to = to;
        c.updated = now;
        c.progressAt = now;
        caravans.add(c);
        setDirty();
        return c;
    }

    @Nullable
    public Caravan caravan(int id) {
        for (Caravan c : caravans) if (c.id == id) return c;
        return null;
    }

    // ------------------------------------------------------------------ save

    private static TownData load(CompoundTag tag, HolderLookup.Provider registries) {
        TownData data = new TownData();
        for (Tag t : tag.getList("towns", Tag.TAG_COMPOUND)) {
            Town town = Town.load((CompoundTag) t);
            if (town != null) data.towns.add(town);
        }
        for (Tag t : tag.getList("news", Tag.TAG_COMPOUND)) {
            News n = News.load((CompoundTag) t);
            if (n != null) data.news.add(n);
        }
        for (Tag t : tag.getList("caravans", Tag.TAG_COMPOUND)) data.caravans.add(Caravan.load((CompoundTag) t));
        data.nextTown = Math.max(1, tag.getInt("nextTown"));
        data.nextNews = Math.max(1, tag.getInt("nextNews"));
        data.nextCaravan = Math.max(1, tag.getInt("nextCaravan"));
        for (Town t : data.towns) data.nextTown = Math.max(data.nextTown, t.id + 1);
        for (News n : data.news) data.nextNews = Math.max(data.nextNews, n.id + 1);
        for (Caravan c : data.caravans) data.nextCaravan = Math.max(data.nextCaravan, c.id + 1);
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag ts = new ListTag();
        for (Town t : towns) ts.add(t.save());
        tag.put("towns", ts);
        ListTag ns = new ListTag();
        for (News n : news) ns.add(n.save());
        tag.put("news", ns);
        ListTag cs = new ListTag();
        for (Caravan c : caravans) cs.add(c.save());
        tag.put("caravans", cs);
        tag.putInt("nextTown", nextTown);
        tag.putInt("nextNews", nextNews);
        tag.putInt("nextCaravan", nextCaravan);
        return tag;
    }
}
