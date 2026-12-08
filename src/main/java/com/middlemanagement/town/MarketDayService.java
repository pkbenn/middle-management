package com.middlemanagement.town;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.OfficeConfig;
import com.middlemanagement.util.Days;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Round 21 (the person: "market day and festivals"). Every seventh Minecraft day is market day in every village players
 * have found: from morning to dusk merchants spread rugs and crates in front of the stalls, banners go up at the
 * entrance, a visiting merchant sets up shop, and everything is 10% cheaper. Big news (the dragon, a Wither, a Warden,
 * an Elder Guardian, Herobrine, someone reaching the top of the company) and a village reaching Grand set off a
 * festival when the news gets there: a day of feast tables with cakes and candles, banners, fireworks after dark,
 * and 10% off (on top of market day). Everything put out comes back in again afterwards, and only where it was
 * empty ground: nothing that was there before is touched.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class MarketDayService {
    private MarketDayService() {}

    public static final int EVERY = 7;
    /** Percent off on market day, and during a festival. */
    public static final int MARKET_DISCOUNT = 10, FESTIVAL_DISCOUNT = 10;
    public static final String VISITOR_TAG = "middlemanagement_market_visitor";
    public static final String GRAND = "grand";
    /** News that's worth a party, and how fresh it has to be when it gets to a village. */
    static final List<String> PARTY_NEWS = List.of(NewsService.DRAGON, NewsService.WITHER, NewsService.WARDEN, NewsService.ELDER,
            NewsService.HEROBRINE, NewsService.MANAGEMENT);
    static final long FRESH = 3 * 24000L, FESTIVAL_LENGTH = 24000L;
    private static final Map<UUID, String> TOLD = new HashMap<>();

    public static boolean isMarketDay(long day) {
        return Math.floorMod(day, (long) EVERY) == 0;
    }

    /** Days until the next market day (0 = today). */
    public static int daysToMarket(long day) {
        return (int) Math.floorMod(-day, (long) EVERY);
    }

    /** Market day and still daylight (morning to dusk). */
    public static boolean marketOpen(MinecraftServer server) {
        long t = server.overworld().getDayTime();
        return OfficeConfig.marketDays() && isMarketDay(t / 24000L) && Math.floorMod(t, 24000L) < 12000L;
    }

    @Nullable
    public static CompoundTag festival(TownData.Town town) {
        return town.extra.contains("festival", Tag.TAG_COMPOUND) ? town.extra.getCompound("festival") : null;
    }

    // ------------------------------------------------------------------ ticking

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server instanceof net.minecraft.gametest.framework.GameTestServer) return;
        int t = server.getTickCount();
        if (t % 40 == 29) tick(server, t % 200 == 29);
    }

    /** Every 2 seconds: fireworks and sparkles; every 10, market day and festival upkeep. */
    static void tick(MinecraftServer server, boolean upkeep) {
        TownData data = TownData.get(server);
        boolean open = marketOpen(server);
        long now = NewsService.now(server);
        for (TownData.Town town : data.towns) {
            ServerLevel level = TownService.active(server, town);
            if (level == null) continue;
            if (upkeep) {
                if (open && (town.stall != null || town.market)) openMarket(level, data, town);
                else closeMarket(level, data, town);
                if (OfficeConfig.marketDays()) checkFestival(server, level, data, town, now);
                announce(server, level, town, open);
            }
            CompoundTag fest = festival(town);
            if (fest != null) celebrate(level, town, now);
        }
    }

    // ------------------------------------------------------------------ market day

    /** Public for the game tests and screenshots: puts out the market (once a day). */
    public static void openMarket(ServerLevel level, TownData data, TownData.Town town) {
        long day = Days.gameDay(level.getServer());
        if (town.extra.getLong("marketDay") == day && town.extra.contains("marketDay")) return;
        town.extra.putLong("marketDay", day);
        put(level, town, "marketDecor", marketDecor(level, town));
        BlockPos at = anchor(town);
        WanderingTrader trader = EntityType.WANDERING_TRADER.create(level);
        if (trader != null) {
            BlockPos stand = town.marketAt != null ? Builds.squareEntrance(town.marketAt, town.marketFacing).relative(town.marketFacing.getOpposite(), 6)
                    : level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.offset(2, 0, 2));
            trader.moveTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, level.random.nextFloat() * 360F, 0);
            trader.addTag(VISITOR_TAG);
            trader.setDespawnDelay((int) Math.max(1200, 12000 - Math.floorMod(level.getDayTime(), 24000L)));
            trader.setWanderTarget(stand);
            trader.restrictTo(stand, 6);
            level.addFreshEntity(trader);
        }
        data.setDirty();
    }

    static void closeMarket(ServerLevel level, TownData data, TownData.Town town) {
        if (!town.extra.contains("marketDecor")) return;
        take(level, town, "marketDecor");
        for (WanderingTrader w : level.getEntitiesOfClass(WanderingTrader.class, new AABB(town.bell).inflate(80, 32, 80),
                e -> e.getTags().contains(VISITOR_TAG))) {
            w.discard();
        }
        data.setDirty();
    }

    /** Tells players walking into a village that it's market day or a festival, once a day each. */
    static void announce(MinecraftServer server, ServerLevel level, TownData.Town town, boolean open) {
        CompoundTag fest = festival(town);
        if (!open && fest == null) return;
        long day = Days.gameDay(server);
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(town.bell.getX(), town.bell.getY(), town.bell.getZ()) > 40 * 40) continue;
            String key = town.id + ":" + day + ":" + (fest != null ? "f" : "m");
            if (key.equals(TOLD.get(p.getUUID()))) continue;
            TOLD.put(p.getUUID(), key);
            Component msg = fest != null
                    ? Component.translatable("middlemanagement.festival.welcome", town.name(server), festivalReason(fest))
                    : Component.translatable("middlemanagement.market_day.welcome", town.name(server));
            p.displayClientMessage(msg.copy().withStyle(ChatFormatting.GOLD), true);
        }
    }

    public static Component festivalReason(CompoundTag fest) {
        return Component.translatable("middlemanagement.festival.reason." + fest.getString("kind"), fest.getString("subject"));
    }

    // ------------------------------------------------------------------ festivals

    /** Starts a festival when party-worthy news first reaches the village (or it first becomes Grand), and ends it after a day. */
    static void checkFestival(MinecraftServer server, ServerLevel level, TownData data, TownData.Town town, long now) {
        CompoundTag fest = festival(town);
        if (fest != null) {
            if (now >= fest.getLong("until")) endFestival(level, data, town);
            return;
        }
        if (town.prosperity >= TownService.GRAND && !town.extra.getBoolean("grandParty")) {
            town.extra.putBoolean("grandParty", true);
            startFestival(level, data, town, GRAND, town.name(server), now);
            return;
        }
        if (!OfficeConfig.villageNews()) return;
        int[] seen = town.extra.getIntArray("festNews");
        for (TownData.News n : data.news) {
            if (!PARTY_NEWS.contains(n.kind) || now - n.time > FRESH) continue;
            boolean done = false;
            for (int i : seen) done |= i == n.id;
            if (done || !NewsService.reached(server, n, town.dim, town.bell, town)) continue;
            int[] more = java.util.Arrays.copyOf(seen, seen.length + 1);
            more[seen.length] = n.id;
            town.extra.putIntArray("festNews", more);
            startFestival(level, data, town, n.kind, n.subject, now);
            return;
        }
    }

    /** Public for the game tests and screenshots. */
    public static void startFestival(ServerLevel level, TownData data, TownData.Town town, String kind, String subject, long now) {
        CompoundTag fest = new CompoundTag();
        fest.putString("kind", kind);
        fest.putString("subject", subject);
        fest.putLong("until", now + FESTIVAL_LENGTH);
        town.extra.put("festival", fest);
        put(level, town, "festDecor", festivalDecor(level, town));
        level.playSound(null, town.bell, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 2.0F, 1.0F);
        Component msg = Component.translatable("middlemanagement.festival.started", town.name(level.getServer()), festivalReason(fest))
                .withStyle(ChatFormatting.GOLD);
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(town.bell.getX(), town.bell.getY(), town.bell.getZ()) <= 96 * 96) p.sendSystemMessage(msg);
        }
        data.setDirty();
    }

    public static void endFestival(ServerLevel level, TownData data, TownData.Town town) {
        take(level, town, "festDecor");
        town.extra.remove("festival");
        data.setDirty();
    }

    /** Fireworks over the square after dark, happy villagers by day. */
    static void celebrate(ServerLevel level, TownData.Town town, long now) {
        RandomSource r = level.random;
        BlockPos at = anchor(town);
        long time = Math.floorMod(level.getDayTime(), 24000L);
        if (time > 12500 && time < 23000) {
            for (int i = 0; i < 1 + r.nextInt(2); i++) firework(level, at.offset(r.nextInt(13) - 6, 1, r.nextInt(13) - 6), r);
        }
        for (Villager v : level.getEntitiesOfClass(Villager.class, new AABB(town.bell).inflate(32, 12, 32))) {
            if (r.nextInt(3) == 0) level.sendParticles(ParticleTypes.HAPPY_VILLAGER, v.getX(), v.getY() + 2.1, v.getZ(), 2, 0.3, 0.2, 0.3, 0);
            if (r.nextInt(40) == 0) v.playSound(SoundEvents.VILLAGER_CELEBRATE, 0.8F, 1.0F);
        }
    }

    public static void firework(ServerLevel level, BlockPos pos, RandomSource r) {
        firework(level, pos, r, 1 + r.nextInt(2));
    }

    public static void firework(ServerLevel level, BlockPos pos, RandomSource r, int flight) {
        DyeColor[] colors = DyeColor.values();
        IntList main = IntList.of(colors[r.nextInt(colors.length)].getFireworkColor(), colors[r.nextInt(colors.length)].getFireworkColor());
        IntList fade = IntList.of(colors[r.nextInt(colors.length)].getFireworkColor());
        FireworkExplosion.Shape shape = FireworkExplosion.Shape.values()[r.nextInt(FireworkExplosion.Shape.values().length)];
        ItemStack rocket = new ItemStack(Items.FIREWORK_ROCKET);
        rocket.set(DataComponents.FIREWORKS, new Fireworks(flight, List.of(new FireworkExplosion(shape, main, fade, r.nextBoolean(), r.nextBoolean()))));
        level.addFreshEntity(new FireworkRocketEntity(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, rocket));
    }

    // ------------------------------------------------------------------ discounts

    /** Percent off in the village at {@code pos} right now: market day, plus a festival. */
    public static int discount(MinecraftServer server, @Nullable TownData.Town town) {
        if (town == null || !OfficeConfig.marketDays()) return 0;
        int pct = 0;
        if (marketOpen(server) && (town.stall != null || town.market)) pct += MARKET_DISCOUNT;
        if (festival(town) != null) pct += FESTIVAL_DISCOUNT;
        return pct;
    }

    @SubscribeEvent
    static void onTrade(PlayerContainerEvent.Open event) {
        if (!(event.getContainer() instanceof MerchantMenu menu) || !(event.getEntity() instanceof ServerPlayer player)) return;
        if (com.middlemanagement.npc.EmployeeEntity.tradingWith(player)) return;
        TownData.Town town = TownData.get(player.server).townAt(player.level().dimension(), player.blockPosition());
        int pct = discount(player.server, town) + RequestService.titleDiscount(town, player.getUUID());
        if (pct <= 0) return;
        for (MerchantOffer offer : menu.getOffers()) {
            int cut = Math.max(1, offer.getItemCostA().count() * pct / 100);
            if (offer.getItemCostA().count() > 1) offer.addToSpecialPriceDiff(-cut);
        }
    }

    // ------------------------------------------------------------------ decorations

    /** Where the fun happens: the market square, or the stall, or the bell. */
    static BlockPos anchor(TownData.Town town) {
        if (town.marketAt != null) return Builds.squareEntrance(town.marketAt, town.marketFacing).relative(town.marketFacing.getOpposite(), 4);
        return town.stall != null ? town.stall : town.bell;
    }

    /** One thing put out for the day, in world coordinates. */
    record Decor(BlockPos pos, BlockState state) {}

    /** Market day: rugs in front of the stalls, crates and banners at the entrance (square); a few crates and banners by the stall otherwise. */
    static List<Decor> marketDecor(ServerLevel level, TownData.Town town) {
        List<Decor> out = new ArrayList<>();
        if (town.marketAt != null) {
            Builds.Plan p = new Builds.Plan(town.marketAt, town.marketFacing, "oak");
            Block[] rugs = {Blocks.RED_CARPET, Blocks.YELLOW_CARPET, Blocks.BLUE_CARPET};
            for (int i = 0; i < 3; i++) {
                int a = 1 + i * 4;
                for (int x = a; x <= a + 2; x++) out.add(new Decor(p.at(x, 0, 7), rugs[i].defaultBlockState()));
            }
            out.add(new Decor(p.at(1, 0, 1), Blocks.HAY_BLOCK.defaultBlockState()));
            out.add(new Decor(p.at(2, 0, 1), Blocks.BARREL.defaultBlockState()));
            out.add(new Decor(p.at(11, 0, 1), Blocks.HAY_BLOCK.defaultBlockState()));
            out.add(new Decor(p.at(10, 0, 1), Blocks.PUMPKIN.defaultBlockState()));
            out.add(new Decor(p.at(1, 1, 1), Blocks.MELON.defaultBlockState()));
            out.add(new Decor(p.at(2, 0, 0), banner(Blocks.RED_BANNER, p.front)));
            out.add(new Decor(p.at(10, 0, 0), banner(Blocks.YELLOW_BANNER, p.front)));
            out.add(new Decor(p.at(4, 0, 0), banner(Blocks.BLUE_BANNER, p.front)));
            out.add(new Decor(p.at(8, 0, 0), banner(Blocks.LIME_BANNER, p.front)));
        } else {
            BlockState[] bits = {Blocks.HAY_BLOCK.defaultBlockState(), Blocks.BARREL.defaultBlockState(), banner(Blocks.RED_BANNER, Direction.SOUTH),
                    Blocks.PUMPKIN.defaultBlockState(), banner(Blocks.YELLOW_BANNER, Direction.NORTH), Blocks.RED_CARPET.defaultBlockState(),
                    Blocks.YELLOW_CARPET.defaultBlockState()};
            scatter(level, anchor(town), bits, out);
        }
        return out;
    }

    /** Festival: feast tables with a cake and candles, and festival banners. */
    static List<Decor> festivalDecor(ServerLevel level, TownData.Town town) {
        List<Decor> out = new ArrayList<>();
        BlockState table = Blocks.SPRUCE_SLAB.defaultBlockState().setValue(net.minecraft.world.level.block.SlabBlock.TYPE,
                net.minecraft.world.level.block.state.properties.SlabType.TOP);
        BlockState candle = Blocks.WHITE_CANDLE.defaultBlockState().setValue(CandleBlock.LIT, true).setValue(CandleBlock.CANDLES, 3);
        if (town.marketAt != null) {
            Builds.Plan p = new Builds.Plan(town.marketAt, town.marketFacing, "oak");
            for (int[] row : new int[][]{{1, 3}, {9, 11}}) {
                for (int x = row[0]; x <= row[1]; x++) {
                    out.add(new Decor(p.at(x, 0, 2), table));
                    out.add(new Decor(p.at(x, 1, 2), x == row[0] + 1 ? Blocks.CAKE.defaultBlockState() : candle));
                }
            }
            out.add(new Decor(p.at(3, 0, 0), banner(Blocks.MAGENTA_BANNER, p.front)));
            out.add(new Decor(p.at(9, 0, 0), banner(Blocks.CYAN_BANNER, p.front)));
            out.add(new Decor(p.at(0, 0, 1), Blocks.JACK_O_LANTERN.defaultBlockState()));
            out.add(new Decor(p.at(12, 0, 1), Blocks.JACK_O_LANTERN.defaultBlockState()));
        } else {
            BlockState[] bits = {table, table, banner(Blocks.MAGENTA_BANNER, Direction.SOUTH), banner(Blocks.CYAN_BANNER, Direction.NORTH),
                    Blocks.JACK_O_LANTERN.defaultBlockState(), Blocks.JACK_O_LANTERN.defaultBlockState()};
            scatter(level, town.bell, bits, out);
            // A cake on the first table that went down.
            for (Decor d : List.copyOf(out)) {
                if (d.state().equals(table)) {
                    out.add(new Decor(d.pos().above(), Blocks.CAKE.defaultBlockState()));
                    break;
                }
            }
        }
        return out;
    }

    static BlockState banner(Block b, Direction facing) {
        return b.defaultBlockState().setValue(BannerBlock.ROTATION, net.minecraft.world.level.block.state.properties.RotationSegment.convertToSegment(facing));
    }

    /** Spots on open ground 3 to 7 blocks round {@code center}, one for each bit. */
    static void scatter(ServerLevel level, BlockPos center, BlockState[] bits, List<Decor> out) {
        RandomSource r = RandomSource.create(center.asLong());
        int i = 0;
        for (int tries = 0; tries < 80 && i < bits.length; tries++) {
            int dx = r.nextInt(15) - 7, dz = r.nextInt(15) - 7;
            if (Math.abs(dx) < 3 && Math.abs(dz) < 3) continue;
            BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, center.offset(dx, 0, dz));
            if (Math.abs(top.getY() - center.getY()) > 3 || !free(level, top) || !free(level, top.above())) continue;
            boolean taken = false;
            for (Decor d : out) taken |= d.pos().distManhattan(top) < 2;
            if (taken) continue;
            out.add(new Decor(top, bits[i++]));
        }
    }

    static boolean free(ServerLevel level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        return s.isAir() && level.getFluidState(pos).isEmpty();
    }

    /** Puts out decorations where there's room (open air on solid ground, or on a table that went out first), remembering them. */
    static void put(ServerLevel level, TownData.Town town, String key, List<Decor> decor) {
        ListTag placed = town.extra.getList(key, Tag.TAG_COMPOUND);
        for (Decor d : decor) {
            if (!level.isLoaded(d.pos()) || !free(level, d.pos())) continue;
            BlockPos below = d.pos().below();
            if (!level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) continue;
            if (d.state().getBlock() instanceof BannerBlock && !free(level, d.pos().above())) continue;
            level.setBlock(d.pos(), d.state(), Block.UPDATE_ALL);
            CompoundTag c = new CompoundTag();
            c.putLong("pos", d.pos().asLong());
            c.put("state", NbtUtils.writeBlockState(d.state()));
            placed.add(c);
        }
        town.extra.put(key, placed);
    }

    /** Takes back in what {@link #put} put out, if it's still there and unchanged (a cake someone ate is left alone). */
    static void take(ServerLevel level, TownData.Town town, String key) {
        ListTag placed = town.extra.getList(key, Tag.TAG_COMPOUND);
        ListTag later = new ListTag();
        for (int i = placed.size() - 1; i >= 0; i--) {
            CompoundTag c = placed.getCompound(i);
            BlockPos pos = BlockPos.of(c.getLong("pos"));
            if (!level.isLoaded(pos)) {
                later.add(c);
                continue;
            }
            BlockState was = NbtUtils.readBlockState(level.holderLookup(net.minecraft.core.registries.Registries.BLOCK), c.getCompound("state"));
            BlockState now = level.getBlockState(pos);
            if (now.getBlock() == was.getBlock()) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        if (later.isEmpty()) town.extra.remove(key);
        else town.extra.put(key, later);   // the rest when its chunk is loaded again
    }
}
