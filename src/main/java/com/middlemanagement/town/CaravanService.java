package com.middlemanagement.town;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.OfficeConfig;
import com.middlemanagement.npc.GuardEntity;
import com.middlemanagement.npc.GuardService;
import com.middlemanagement.util.Days;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.horse.TraderLlama;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Round 20: caravans. Now and then a village doing steadily well sends a trader with two pack llamas to another
 * village a player has found, with two company guards walking alongside. While nobody is near, a caravan is only a
 * dot moving along the road at {@code villages.caravanSpeed} blocks a second; when a player comes within 80 blocks of
 * that dot it is out there for real, walking, trading, and guarded. When it arrives, both villages count it as trade
 * and the village it reached hears all the news from the one it left. If the trader is killed, the caravan is lost,
 * and that's news too.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class CaravanService {
    private CaravanService() {}

    public static final String TAG = "middlemanagement_caravan";
    public static final String TAG_ID = "middlemanagement_caravan_";
    public static final int SEEN = 80, GONE = 112, ESCORTS = 4, COMPANY_ESCORTS = 2, LLAMAS = 2, ARRIVE = 16;
    /** Who arrived where lately, for the villagers to mention: town id -> (from town id, game time). */
    static final Map<Integer, long[]> ARRIVED = new HashMap<>();
    static final Map<Integer, long[]> DEPARTED = new HashMap<>();

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server instanceof net.minecraft.gametest.framework.GameTestServer) return;
        int t = server.getTickCount();
        if (t % 40 == 17) update(server);
        if (t % 1200 == 401) maybeDepart(server, server.overworld().getRandom());
    }

    // ------------------------------------------------------------------ setting out

    /** Each village doing steadily well may send one caravan a day or so, up to {@code villages.caravanMax} at once. */
    static void maybeDepart(MinecraftServer server, RandomSource random) {
        if (!OfficeConfig.villageCaravans()) return;
        TownData data = TownData.get(server);
        for (TownData.Town from : List.copyOf(data.towns)) {
            if (data.caravans.size() >= OfficeConfig.caravanMax()) return;
            if (from.prosperity < TownService.STEADY) continue;
            if (data.caravans.stream().anyMatch(c -> c.from == from.id)) continue;
            if (random.nextInt(20) != 0) continue;   // checked once a minute, so about once a Minecraft day
            TownData.Town to = destination(data, from, random);
            if (to != null) depart(server, data, from, to);
        }
    }

    /** A random one of the three nearest villages within {@code villages.caravanRange}, at least 120 blocks off. */
    @Nullable
    public static TownData.Town destination(TownData data, TownData.Town from, RandomSource random) {
        List<TownData.Town> near = new ArrayList<>();
        double range = OfficeConfig.caravanRange();
        for (TownData.Town t : data.towns) {
            if (t == from || !t.dim.equals(from.dim)) continue;
            double d = Math.sqrt(t.bell.distSqr(from.bell));
            if (d >= 120 && d <= range) near.add(t);
        }
        if (near.isEmpty()) return null;
        near.sort(java.util.Comparator.comparingDouble(t -> t.bell.distSqr(from.bell)));
        return near.get(random.nextInt(Math.min(3, near.size())));
    }

    public static TownData.Caravan depart(MinecraftServer server, TownData data, TownData.Town from, TownData.Town to) {
        TownData.Caravan c = data.addCaravan(from.id, to.id, server.overworld().getGameTime());
        for (TownData.News n : NewsService.known(server, from.dim, from.bell, null)) c.carries.add(n.id);
        DEPARTED.put(from.id, new long[]{to.id, server.overworld().getGameTime()});
        ServerLevel level = server.getLevel(from.dim);
        if (level != null) {
            Component msg = Component.translatable("middlemanagement.caravan.departs", from.name(server), to.name(server)).withStyle(ChatFormatting.GOLD);
            for (ServerPlayer p : level.players()) {
                if (p.distanceToSqr(from.bell.getX(), from.bell.getY(), from.bell.getZ()) <= 64 * 64) p.sendSystemMessage(msg);
            }
        }
        return c;
    }

    // ------------------------------------------------------------------ on the road

    static double length(TownData.Town from, TownData.Town to) {
        return Math.sqrt(from.bell.distSqr(to.bell));
    }

    /** Where the caravan would be by now along the road (at the bell heights' level). */
    public static Vec3 point(TownData.Town from, TownData.Town to, double traveled) {
        Vec3 a = Vec3.atBottomCenterOf(from.bell), b = Vec3.atBottomCenterOf(to.bell);
        double len = a.distanceTo(b);
        if (len < 1e-3) return b;
        return a.add(b.subtract(a).scale(Math.min(1.0, Math.max(0.0, traveled / len))));
    }

    static void update(MinecraftServer server) {
        TownData data = TownData.get(server);
        long now = server.overworld().getGameTime();
        for (TownData.Caravan c : List.copyOf(data.caravans)) tick(server, data, c, now);
    }

    /** Moves one caravan along. Public for the game tests. */
    public static void tick(MinecraftServer server, TownData data, TownData.Caravan c, long now) {
        TownData.Town from = data.town(c.from), to = data.town(c.to);
        ServerLevel level = from == null ? null : server.getLevel(from.dim);
        if (from == null || to == null || level == null) {
            data.caravans.remove(c);
            data.setDirty();
            return;
        }
        double len = length(from, to);
        WanderingTrader trader = c.trader == null ? null : level.getEntity(c.trader) instanceof WanderingTrader w ? w : null;
        if (c.trader != null && trader == null) {
            c.trader = null;   // its chunk unloaded under it: carry on as a dot from where it got to
            c.updated = now;
        }
        if (trader != null) {
            if (level.getNearestPlayer(trader, GONE) == null) {
                dematerialize(level, c);
                c.updated = now;
                data.setDirty();
                return;
            }
            walk(level, data, c, from, to, trader, now, len);
            return;
        }
        c.traveled += Math.max(0, now - c.updated) / 20.0 * OfficeConfig.caravanSpeed();
        c.updated = now;
        data.setDirty();
        if (c.traveled >= len - ARRIVE) {
            arrive(server, data, c, from, to);
            return;
        }
        Vec3 p = point(from, to, c.traveled);
        BlockPos at = BlockPos.containing(p);
        if (!level.isLoaded(at)) return;
        if (level.getNearestPlayer(p.x, p.y, p.z, SEEN, false) == null) return;
        materialize(level, c, from, to, at);
    }

    static void walk(ServerLevel level, TownData data, TownData.Caravan c, TownData.Town from, TownData.Town to,
                     WanderingTrader trader, long now, double len) {
        trader.setDespawnDelay(48000);
        Vec3 a = Vec3.atBottomCenterOf(from.bell), b = Vec3.atBottomCenterOf(to.bell);
        Vec3 dir = len < 1e-3 ? Vec3.ZERO : b.subtract(a).scale(1 / len);
        double along = trader.position().subtract(a).dot(dir);
        if (along > c.traveled + 1) {
            c.traveled = along;
            c.progressAt = now;
        }
        c.updated = now;
        data.setDirty();
        if (trader.position().distanceTo(b) <= ARRIVE || c.traveled >= len - ARRIVE) {
            arrive(level.getServer(), data, c, from, to);
            return;
        }
        BlockPos ahead = surface(level, BlockPos.containing(point(from, to, Math.min(len, c.traveled + 24))));
        trader.setWanderTarget(ahead);
        List<GuardEntity> escorts = escorts(level, c, trader);
        for (GuardEntity g : escorts) {
            g.assignPost(trader.blockPosition(), 8, null);
            if (g.distanceToSqr(trader) > 32 * 32) g.teleportTo(trader.getX() + 1, trader.getY(), trader.getZ() + 1);
        }
        // Stuck behind a river or a cliff for half a minute with nobody close: hop ahead along the road.
        if (now - c.progressAt > 600 && level.getNearestPlayer(trader, 24) == null) {
            BlockPos hop = surface(level, BlockPos.containing(point(from, to, Math.min(len, c.traveled + 12))));
            if (level.isLoaded(hop)) {
                trader.teleportTo(hop.getX() + 0.5, hop.getY(), hop.getZ() + 0.5);
                for (Entity e : group(level, c, trader)) {
                    if (e != trader) e.teleportTo(hop.getX() + 0.5, hop.getY(), hop.getZ() + 0.5);
                }
                c.traveled += 12;
                c.progressAt = now;
            }
        }
    }

    /** The ground a few blocks from {@code ground}, or {@code ground} itself if that spot's chunk isn't loaded. */
    static BlockPos near(ServerLevel level, BlockPos ground, int dx, int dz) {
        BlockPos p = ground.offset(dx, 0, dz);
        return level.isLoaded(p) ? surface(level, p) : ground;
    }

    static BlockPos surface(ServerLevel level, BlockPos pos) {
        return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos);
    }

    /** Puts the caravan out in the world at {@code at}: the trader, the llamas on leads, and the guards. */
    @Nullable
    public static WanderingTrader materialize(ServerLevel level, TownData.Caravan c, TownData.Town from, TownData.Town to, BlockPos at) {
        if (!level.isLoaded(at)) return null;
        BlockPos ground = surface(level, at);
        WanderingTrader trader = EntityType.WANDERING_TRADER.create(level);
        if (trader == null) return null;
        trader.moveTo(ground.getX() + 0.5, ground.getY(), ground.getZ() + 0.5, level.random.nextFloat() * 360F, 0);
        trader.finalizeSpawn(level, level.getCurrentDifficultyAt(ground), MobSpawnType.EVENT, null);
        trader.setDespawnDelay(48000);
        trader.setPersistenceRequired();
        trader.setCustomName(Component.translatable("middlemanagement.caravan.name", from.name(level.getServer())));
        trader.setCustomNameVisible(true);
        tag(trader, c);
        stock(trader, c.id * 31L + from.id);
        c.trader = trader.getUUID();
        level.addFreshEntity(trader);
        for (int i = 0; i < LLAMAS; i++) {
            TraderLlama llama = EntityType.TRADER_LLAMA.create(level);
            if (llama == null) continue;
            BlockPos l = near(level, ground, i == 0 ? 2 : -2, 0);
            llama.moveTo(l.getX() + 0.5, l.getY(), l.getZ() + 0.5, 0, 0);
            llama.finalizeSpawn(level, level.getCurrentDifficultyAt(ground), MobSpawnType.EVENT, null);
            llama.setPersistenceRequired();
            tag(llama, c);
            level.addFreshEntity(llama);
            llama.setLeashedTo(trader, true);
        }
        // Round 21: two company guards, and two of the village's own watch (company guards too, from a partner village).
        boolean partner = from.isPartner(level.getServer());
        for (int i = 0; i < ESCORTS; i++) {
            BlockPos g = near(level, ground, i % 2 == 0 ? 2 : -2, i < 2 ? 2 : -2);
            GuardEntity guard = GuardService.spawnPostGuard(level, g, ground, 8, null);
            if (guard == null) continue;
            if (i >= COMPANY_ESCORTS && !partner) guard.setWatch(true);
            TownWatch.name(guard);
            tag(guard, c);
        }
        c.progressAt = level.getServer().overworld().getGameTime();
        TownData.get(level.getServer()).setDirty();
        return trader;
    }

    static void tag(Entity e, TownData.Caravan c) {
        e.addTag(TAG);
        e.addTag(TAG_ID + c.id);
    }

    /** Everything belonging to this caravan near the trader (or near where it was). */
    static List<Entity> group(ServerLevel level, TownData.Caravan c, @Nullable Entity around) {
        AABB box = around != null ? around.getBoundingBox().inflate(64) : null;
        List<Entity> out = new ArrayList<>();
        if (box == null) return out;
        for (Entity e : level.getEntitiesOfClass(Entity.class, box, e -> e.getTags().contains(TAG_ID + c.id))) out.add(e);
        return out;
    }

    static List<GuardEntity> escorts(ServerLevel level, TownData.Caravan c, Entity trader) {
        return level.getEntitiesOfClass(GuardEntity.class, trader.getBoundingBox().inflate(64), g -> g.getTags().contains(TAG_ID + c.id));
    }

    /** Takes the caravan out of the world again (it carries on as a dot). */
    public static void dematerialize(ServerLevel level, TownData.Caravan c) {
        Entity trader = c.trader == null ? null : level.getEntity(c.trader);
        for (Entity e : group(level, c, trader)) e.discard();
        if (trader != null) trader.discard();
        c.trader = null;
    }

    static void arrive(MinecraftServer server, TownData data, TownData.Caravan c, TownData.Town from, TownData.Town to) {
        ServerLevel level = server.getLevel(to.dim);
        if (level != null) dematerialize(level, c);
        to.heard.addAll(c.carries);
        for (TownData.News n : NewsService.known(server, from.dim, from.bell, null)) to.heard.add(n.id);
        long day = Days.gameDay(server);
        from.addTrade(day, 6, true);
        to.addTrade(day, 6, true);
        data.caravans.remove(c);
        data.setDirty();
        ARRIVED.put(to.id, new long[]{from.id, server.overworld().getGameTime()});
        RequestService.caravanArrived(server, data, from, to);
        if (level != null) {
            Component msg = Component.translatable("middlemanagement.caravan.arrives", from.name(server), to.name(server)).withStyle(ChatFormatting.GOLD);
            for (ServerPlayer p : level.players()) {
                if (p.distanceToSqr(to.bell.getX(), to.bell.getY(), to.bell.getZ()) <= 64 * 64) p.sendSystemMessage(msg);
            }
        }
    }

    // ------------------------------------------------------------------ the goods

    private record Good(int emeralds, ItemLike item, int count) {}

    private static final List<Good> GOODS = List.of(
            new Good(2, Items.GLASS, 16), new Good(1, Items.BREAD, 12), new Good(2, Items.OAK_LOG, 16),
            new Good(2, Items.SPRUCE_LOG, 16), new Good(2, Items.BIRCH_LOG, 16), new Good(1, Items.TORCH, 16),
            new Good(1, Items.LEAD, 2), new Good(3, Items.BOOK, 4), new Good(2, Items.WHITE_WOOL, 12),
            new Good(4, Items.IRON_INGOT, 8), new Good(1, Items.PAPER, 16), new Good(3, Items.HAY_BLOCK, 4),
            new Good(2, Items.BRICKS, 16), new Good(5, Items.EXPERIENCE_BOTTLE, 4), new Good(1, Items.APPLE, 8),
            new Good(6, Items.SADDLE, 1), new Good(2, Items.SUGAR, 16), new Good(3, Items.LANTERN, 4));

    /** Swaps the trader's usual stock for the caravan's: six of the goods, picked the same way every time for this caravan. */
    static void stock(WanderingTrader trader, long seed) {
        MerchantOffers offers = trader.getOffers();
        offers.clear();
        List<Good> pool = new ArrayList<>(GOODS);
        java.util.Collections.shuffle(pool, new java.util.Random(seed));
        for (int i = 0; i < 6 && i < pool.size(); i++) {
            Good g = pool.get(i);
            offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, g.emeralds()), new ItemStack(g.item(), g.count()), 4, 1, 0.05F));
        }
        offers.add(new MerchantOffer(new ItemCost(Items.WHEAT, 20), new ItemStack(Items.EMERALD), 8, 1, 0.05F));
    }

    // ------------------------------------------------------------------ keeping it honest

    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !event.getEntity().getTags().contains(TAG)) return;
        Entity e = event.getEntity();
        TownData data = TownData.get(event.getLevel().getServer());
        TownData.Caravan c = caravanOf(data, e);
        // Left behind when a chunk was saved: the caravan has moved on as a dot (or arrived), so this copy goes.
        if (c == null || c.trader == null || (e instanceof WanderingTrader && !e.getUUID().equals(c.trader))) event.setCanceled(true);
    }

    @Nullable
    static TownData.Caravan caravanOf(TownData data, Entity e) {
        for (String tag : e.getTags()) {
            if (!tag.startsWith(TAG_ID)) continue;
            try {
                return data.caravan(Integer.parseInt(tag.substring(TAG_ID.length())));
            } catch (NumberFormatException ignored) {
            }
        }
        return null;
    }

    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof WanderingTrader trader) || !(trader.level() instanceof ServerLevel level)) return;
        if (!trader.getTags().contains(TAG)) return;
        MinecraftServer server = level.getServer();
        TownData data = TownData.get(server);
        TownData.Caravan c = caravanOf(data, trader);
        if (c == null || !trader.getUUID().equals(c.trader)) return;
        lose(level, data, c, trader.blockPosition());
    }

    /** Whoever hurts the trader or a llama has the caravan's guards to answer to. */
    @SubscribeEvent
    static void onHurt(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event) {
        net.minecraft.world.entity.LivingEntity hurt = event.getEntity();
        if (!hurt.getTags().contains(TAG) || hurt instanceof GuardEntity || !(hurt.level() instanceof ServerLevel level)) return;
        if (!(event.getSource().getEntity() instanceof net.minecraft.world.entity.LivingEntity attacker) || attacker.getTags().contains(TAG)) return;
        if (attacker instanceof net.minecraft.world.entity.player.Player p && (p.isCreative() || p.isSpectator() || !OfficeConfig.guardsVsPlayers())) return;
        TownData.Caravan c = caravanOf(TownData.get(level.getServer()), hurt);
        if (c == null) return;
        for (GuardEntity g : level.getEntitiesOfClass(GuardEntity.class, hurt.getBoundingBox().inflate(32), g -> g.getTags().contains(TAG_ID + c.id))) {
            g.setTarget(attacker);
        }
    }

    /** The trader died: the caravan is lost, its guards go home, and word gets round. */
    public static void lose(ServerLevel level, TownData data, TownData.Caravan c, BlockPos where) {
        MinecraftServer server = level.getServer();
        TownData.Town from = data.town(c.from);
        Entity trader = c.trader == null ? null : level.getEntity(c.trader);
        for (Entity e : group(level, c, trader)) {
            if (e instanceof GuardEntity) e.discard();
        }
        c.trader = null;
        data.caravans.remove(c);
        if (from != null) {
            from.addTrade(Days.gameDay(server), -6, true);
            NewsService.report(server, NewsService.CARAVAN_LOST, from.name(server), null, level.dimension(), where);
        }
        data.setDirty();
    }

    /** For the villagers: the village a caravan from here set out for lately, or that one from there arrived from. */
    @Nullable
    public static TownData.Town recentArrival(MinecraftServer server, TownData.Town town) {
        return recent(server, ARRIVED, town);
    }

    @Nullable
    public static TownData.Town recentDeparture(MinecraftServer server, TownData.Town town) {
        return recent(server, DEPARTED, town);
    }

    @Nullable
    private static TownData.Town recent(MinecraftServer server, Map<Integer, long[]> map, TownData.Town town) {
        long[] r = map.get(town.id);
        if (r == null || server.overworld().getGameTime() - r[1] > 24000L) return null;
        return TownData.get(server).town((int) r[0]);
    }
}
