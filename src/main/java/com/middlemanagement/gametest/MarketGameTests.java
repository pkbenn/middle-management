package com.middlemanagement.gametest;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.outreach.Remarks;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.town.Builds;
import com.middlemanagement.town.CaravanService;
import com.middlemanagement.town.MarketProfessions;
import com.middlemanagement.town.NewsService;
import com.middlemanagement.town.TownData;
import com.middlemanagement.town.TownService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.PoiTypeTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.animal.horse.TraderLlama;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/** Round 20: market jobs and their trades, the crews' buildings, prosperity, news that travels, and caravans. */
@GameTestHolder(MiddleManagement.MODID)
@PrefixGameTestTemplate(false)
public final class MarketGameTests {
    private MarketGameTests() {}

    /** Somewhere far from every other test, on flat ground, with the chunks around it loaded for this tick. */
    private static BlockPos faraway(GameTestHelper helper, int dx, int dz) {
        ServerLevel level = helper.getLevel();
        BlockPos base = helper.absolutePos(BlockPos.ZERO).offset(dx, 0, dz);
        for (int cx = -4; cx <= 4; cx++) {
            for (int cz = -4; cz <= 4; cz++) level.getChunk((base.getX() >> 4) + cx, (base.getZ() >> 4) + cz);
        }
        return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, base);
    }

    @GameTest(template = "test_pad", batch = "round20")
    public static void marketJobsTakeTheirJobSitesAndTrade(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var pairs = List.of(
                new Object[]{ModBlocks.MARKET_COUNTER.get(), MarketProfessions.COUNTER_POI, MarketProfessions.STALLKEEPER},
                new Object[]{ModBlocks.PRODUCE_STAND.get(), MarketProfessions.PRODUCE_POI, MarketProfessions.GROCER},
                new Object[]{ModBlocks.LEDGER_DESK.get(), MarketProfessions.LEDGER_POI, MarketProfessions.BROKER});
        for (Object[] p : pairs) {
            Block block = (Block) p[0];
            @SuppressWarnings("unchecked")
            var poi = (net.neoforged.neoforge.registries.DeferredHolder<net.minecraft.world.entity.ai.village.poi.PoiType, net.minecraft.world.entity.ai.village.poi.PoiType>) p[1];
            @SuppressWarnings("unchecked")
            var job = (net.neoforged.neoforge.registries.DeferredHolder<net.minecraft.world.entity.npc.VillagerProfession, net.minecraft.world.entity.npc.VillagerProfession>) p[2];
            var held = PoiTypes.forState(block.defaultBlockState());
            helper.assertTrue(held.isPresent() && held.get().is(poi.getKey()), block + " is a job site");
            helper.assertTrue(held.get().is(PoiTypeTags.ACQUIRABLE_JOB_SITE), block + " can be claimed by an unemployed villager");
            helper.assertTrue(job.get().acquirableJobSite().test(held.get()), job.getId() + " takes " + block);

            Villager v = helper.spawn(EntityType.VILLAGER, new BlockPos(2, 2, 2));
            v.setNoAi(true);
            v.setVillagerData(v.getVillagerData().setProfession(job.get()).setLevel(1));
            helper.assertTrue(!v.getOffers().isEmpty(), job.getId() + " has trades as a novice");
            helper.assertTrue(MarketProfessions.isMarketJob(job.get()), job.getId() + " counts as a market job");
            v.discard();
        }
        for (String job : MarketProfessions.JOBS) {
            if (job.equals("mekanism_trader") && MarketProfessions.MEKANISM_TRADER == null) continue;
            for (int lvl = 1; lvl <= 5; lvl++) {
                helper.assertTrue(!MarketProfessions.listings(job, lvl).isEmpty(), job + " has level " + lvl + " trades");
            }
        }
        // Round 20b: the Mekanism Trader takes an Enrichment Chamber, and every master one sells the fuel pellet.
        Villager v = helper.spawn(EntityType.VILLAGER, new BlockPos(2, 2, 2));
        v.setNoAi(true);
        if (net.neoforged.fml.ModList.get().isLoaded("mekanism")) {
            Block chamber = MarketProfessions.chamber();
            helper.assertTrue(chamber != null && MarketProfessions.MEKANISM_TRADER != null, "with the mod installed the job exists");
            var held = PoiTypes.forState(chamber.defaultBlockState());
            helper.assertTrue(held.isPresent() && held.get().is(PoiTypeTags.ACQUIRABLE_JOB_SITE)
                    && MarketProfessions.MEKANISM_TRADER.get().acquirableJobSite().test(held.get()), "the Enrichment Chamber is its job site");
            for (int lvl = 1; lvl <= 4; lvl++) {
                for (var listing : MarketProfessions.listings("mekanism_trader", lvl)) {
                    helper.assertTrue(listing.getOffer(v, level.getRandom()) != null, "every level " + lvl + " trade names a real item");
                }
            }
            helper.assertValueEqual(MarketProfessions.listings("mekanism_trader", 5).size(), 1, "the master level has one trade, so it's always offered");
            v.setVillagerData(v.getVillagerData().setProfession(MarketProfessions.MEKANISM_TRADER.get()).setLevel(5));
            MerchantOffer pellet = null;
            for (MerchantOffer o : v.getOffers()) if (o.getResult().getItem() == MarketProfessions.masterItem()) pellet = o;
            helper.assertTrue(pellet != null, "a master Mekanism Trader sells the pellet");
            helper.assertValueEqual(BuiltInRegistries.ITEM.getKey(pellet.getResult().getItem()).toString(), "mekanism:pellet_plutonium", "the pellet");
            helper.assertTrue(pellet.getItemCostA().item().value() == net.minecraft.world.item.Items.EMERALD_BLOCK, "priced in emerald blocks");
            helper.assertTrue(Builds.plan(Builds.STALL, new BlockPos(0, 70, 0), Direction.NORTH, "oak", 1L).stream()
                    .anyMatch(p -> p.state().is(chamber)), "every village's stall has a chamber for one");
            helper.assertTrue(Builds.plan(Builds.MARKET, new BlockPos(0, 70, 0), Direction.NORTH, "oak", 1L).stream()
                    .anyMatch(p -> p.state().is(chamber)), "and so does the partner market");
        } else {
            helper.assertTrue(MarketProfessions.chamber() == null, "without the mod there's no Mekanism Trader");
        }
        for (String job : List.of("stallkeeper", "broker")) {
            for (var listing : MarketProfessions.listings(job, 5)) {
                MerchantOffer o = listing.getOffer(v, level.getRandom());
                helper.assertTrue(o == null || o.getResult().getItem() != MarketProfessions.masterItem(), job + "s no longer sell it");
            }
        }
        v.discard();
        helper.succeed();
    }

    /** Round 20c: master smiths sell the netherite template, plus one high-tier template each when that mod is there. */
    @GameTest(template = "test_pad", batch = "round20")
    public static void masterSmithsSellUpgradeTemplates(GameTestHelper helper) {
        for (VillagerProfession job : List.of(VillagerProfession.ARMORER, VillagerProfession.WEAPONSMITH, VillagerProfession.TOOLSMITH)) {
            Villager v = helper.spawn(EntityType.VILLAGER, new BlockPos(2, 2, 2));
            v.setNoAi(true);
            v.setVillagerData(v.getVillagerData().setProfession(job).setLevel(5));
            var offers = v.getOffers();
            helper.assertTrue(offers.stream().anyMatch(o -> o.getResult().is(net.minecraft.world.item.Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE)),
                    "a master " + job + " always sells the netherite template; got " + offers.stream()
                            .map(o -> BuiltInRegistries.ITEM.getKey(o.getResult().getItem()).toString()).toList());
            helper.assertValueEqual(offers.size(), 2, "a master " + job + " has two trades");
            if (MarketProfessions.highTierMetals()) {
                helper.assertTrue(offers.stream().anyMatch(o -> BuiltInRegistries.ITEM.getKey(o.getResult().getItem()).getNamespace().equals("allthemodium")),
                        "and a high-tier template");
            }
            v.discard();
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad", batch = "round20")
    public static void buildingPlansAreComplete(GameTestHelper helper) {
        BlockPos o = new BlockPos(1000, 70, 1000);
        for (String kind : List.of(Builds.STALL, Builds.MARKET, Builds.HALL, Builds.HOUSE, Builds.LAMP, Builds.GARDEN, Builds.WELL, Builds.WATCHTOWER)) {
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                List<Builds.Place> plan = Builds.plan(kind, o, facing, "oak", 12345L);
                helper.assertTrue(!plan.isEmpty(), kind + " has blocks");
                Builds.Size s = Builds.size(kind);
                for (Builds.Place p : plan) {
                    int dx = Math.abs(p.pos().getX() - o.getX()), dz = Math.abs(p.pos().getZ() - o.getZ());
                    helper.assertTrue(dx < Math.max(s.w(), s.d()) && dz < Math.max(s.w(), s.d()), kind + " stays on its footprint");
                    helper.assertTrue(p.pos().getY() >= o.getY() - 2 && p.pos().getY() < o.getY() + s.h() + 1, kind + " stays within its height");
                }
            }
        }
        List<Builds.Place> house = Builds.plan(Builds.HOUSE, o, Direction.NORTH, "spruce", 7L);
        helper.assertTrue(house.stream().anyMatch(p -> p.state().getBlock() instanceof BedBlock), "a house has a bed");
        helper.assertTrue(house.stream().anyMatch(p -> p.state().getBlock() instanceof DoorBlock), "and a door");
        helper.assertTrue(house.stream().anyMatch(p -> PoiTypes.forState(p.state()).map(h -> h.is(PoiTypeTags.ACQUIRABLE_JOB_SITE)).orElse(false)),
                "and a job site");
        List<Builds.Place> market = Builds.plan(Builds.MARKET, o, Direction.EAST, "oak", 1L);
        for (Block b : List.of(ModBlocks.MARKET_COUNTER.get(), ModBlocks.PRODUCE_STAND.get(), ModBlocks.LEDGER_DESK.get())) {
            helper.assertTrue(market.stream().anyMatch(p -> p.state().is(b)), "the market has a " + b);
        }
        helper.assertTrue(Builds.plan(Builds.STALL, o, Direction.SOUTH, "sandstone", 3L).stream()
                .anyMatch(p -> p.state().is(ModBlocks.MARKET_COUNTER.get())), "the stall has a counter");
        helper.assertValueEqual(TownService.tier(10), 0, "struggling");
        helper.assertValueEqual(TownService.tier(25), 1, "steady");
        helper.assertValueEqual(TownService.tier(60), 2, "thriving");
        helper.assertValueEqual(TownService.tier(90), 3, "grand");
        helper.assertValueEqual(TownService.dividendPercent(3), 20, "a grand village pays a fifth of a task a day");
        var landlord = new com.middlemanagement.career.CareerData();
        helper.assertValueEqual(TownService.takeShare(landlord, 300L), 300L, "fifteen grand villages are all paid");
        helper.assertValueEqual(TownService.takeShare(landlord, 1_200L), 1_100L, "all villages together stop at fourteen tasks a real day");
        helper.assertValueEqual(TownService.takeShare(landlord, 20L), 0L, "and then nothing more that day");
        helper.assertValueEqual(TownService.dividend(6, 100), com.middlemanagement.career.CareerLevels.taskPay(6), "Level 6 villages pay by Level 6 tasks");
        helper.assertValueEqual(TownService.dividend(12, 100), com.middlemanagement.career.CareerLevels.taskPay(8), "past Level 8 they still pay by Level 8 tasks");
        helper.succeed();
    }

    @GameTest(template = "test_pad", batch = "round20")
    public static void crewsBuildAStallAndAHouse(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos bell = faraway(helper, 5000, 3000);
        TownData data = TownData.get(level.getServer());
        TownData.Town town = data.addTown(level.dimension(), bell, 0);
        try {
            helper.assertTrue(TownService.buildStall(level, data, town, level.getRandom()), "the stall goes up on open ground");
            helper.assertTrue(town.stall != null, "and the village remembers where");
            AABB around = new AABB(town.stall).inflate(4);
            boolean counter = false;
            for (BlockPos p : BlockPos.betweenClosed(town.stall.offset(-3, -1, -3), town.stall.offset(3, 3, 3))) {
                if (level.getBlockState(p).is(ModBlocks.MARKET_COUNTER.get())) counter = true;
            }
            helper.assertTrue(counter, "with a counter");
            helper.assertTrue(!level.getEntitiesOfClass(Villager.class, around).isEmpty(), "and someone moves in to run it");

            TownData.Build b = TownService.start(level, data, town, Builds.HOUSE, level.getRandom());
            helper.assertTrue(b != null, "a house finds a site");
            int steps = 0;
            while (!TownService.step(level, data, town, 50) && steps++ < 100) { }
            helper.assertTrue(town.build == null && town.grown == 1, "the crew finishes the house");
            boolean bed = false, door = false;
            for (BlockPos p : BlockPos.betweenClosed(b.origin.offset(-7, 0, -7), b.origin.offset(7, 6, 7))) {
                var st = level.getBlockState(p);
                if (st.getBlock() instanceof BedBlock) bed = true;
                if (st.getBlock() instanceof DoorBlock) door = true;
            }
            helper.assertTrue(bed && door, "with a bed and a door");
            AABB site = new AABB(bell).inflate(60, 16, 60);
            helper.assertTrue(level.getEntitiesOfClass(Villager.class, site, TownService::isContractor).isEmpty(), "and the contractor leaves");
            int score = TownService.score(level, data, town);
            helper.assertTrue(score >= 4 + 2 && town.population >= 2, "a stall, a house and its people count toward prosperity (" + score + ")");
            for (Villager v : level.getEntitiesOfClass(Villager.class, site)) v.discard();
        } finally {
            data.removeTown(town);
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad", batch = "round20")
    public static void newsSpreadsAndVillagersNameNames(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var server = level.getServer();
        TownData data = TownData.get(server);
        BlockPos here = helper.absolutePos(new BlockPos(2, 2, 2));
        UUID alex = UUID.randomUUID();
        String name = "Hero" + (alex.hashCode() & 0xffff);
        TownData.News n = NewsService.report(server, NewsService.DRAGON, name, alex, level.dimension(), here);
        TownData.Town far = data.addTown(level.dimension(), here.offset(2000, 0, 0), 0);
        try {
            helper.assertTrue(n != null, "a dragon kill is news");
            helper.assertTrue(NewsService.report(server, NewsService.DRAGON, name, alex, level.dimension(), here) == null,
                    "the same deed the same day is the same story");
            helper.assertTrue(NewsService.reached(server, n, level.dimension(), here, null), "it's known where it happened");
            helper.assertFalse(NewsService.reached(server, n, level.dimension(), here.offset(1000, 0, 0), null), "but not 1,000 blocks off yet");
            n.time -= 2 * 24000L;   // two days on: it has gone 1,600 blocks
            helper.assertTrue(NewsService.reached(server, n, level.dimension(), here.offset(1000, 0, 0), null), "two days later it has");
            helper.assertFalse(NewsService.reached(server, n, level.dimension(), far.bell, far), "but not 2,000 blocks");
            far.heard.add(n.id);
            helper.assertTrue(NewsService.reached(server, n, level.dimension(), far.bell, far), "unless a caravan brought it");
            helper.assertTrue(NewsService.known(server, level.dimension(), here, alex).stream().noneMatch(x -> x.id == n.id),
                    "nobody tells you your own news");

            ServerPlayer listener = TestPlayers.mock(helper);
            Villager v = helper.spawn(EntityType.VILLAGER, new BlockPos(2, 2, 2));
            v.setNoAi(true);
            boolean named = Remarks.topics(level, v, listener).stream()
                    .anyMatch(t -> t.key().equals("villager.news_dragon") && name.equals(t.arg()));
            helper.assertTrue(named, "a villager passes it on, by name");
            v.discard();
        } finally {
            if (n != null) data.news.remove(n);
            data.removeTown(far);
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad", batch = "round20")
    public static void caravansTravelArriveAndGetLost(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var server = level.getServer();
        TownData data = TownData.get(server);
        BlockPos a = faraway(helper, -5000, 3000);
        BlockPos bPos = faraway(helper, -4800, 3000);
        TownData.Town from = data.addTown(level.dimension(), a, 0);
        TownData.Town to = data.addTown(level.dimension(), bPos, 0);
        TownData.News n = NewsService.report(server, NewsService.WITHER, "Carrier" + from.id, null, level.dimension(), a);
        try {
            helper.assertTrue(CaravanService.destination(data, from, level.getRandom()) == to, "the only village in range is where it goes");
            TownData.Caravan c = CaravanService.depart(server, data, from, to);
            long now = server.overworld().getGameTime();
            c.updated = now - 20 * 100;   // 100 seconds on the road, nobody watching
            CaravanService.tick(server, data, c, now);
            helper.assertTrue(c.traveled > 40 && c.traveled < 200 && data.caravans.contains(c), "it moves along as a dot (" + c.traveled + ")");

            BlockPos at = BlockPos.containing(CaravanService.point(from, to, c.traveled));
            for (int cx = -2; cx <= 2; cx++) {
                for (int cz = -2; cz <= 2; cz++) level.getChunk((at.getX() >> 4) + cx, (at.getZ() >> 4) + cz);
            }
            at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at);
            WanderingTrader trader = CaravanService.materialize(level, c, from, to, at);
            helper.assertTrue(trader != null && trader.getUUID().equals(c.trader), "near a player it's out for real");
            AABB box = trader.getBoundingBox().inflate(16);
            helper.assertValueEqual(level.getEntitiesOfClass(com.middlemanagement.npc.GuardEntity.class, box,
                    g -> g.getTags().contains(CaravanService.TAG)).size(), CaravanService.ESCORTS, "four guards walk with it");
            helper.assertValueEqual(level.getEntitiesOfClass(TraderLlama.class, box,
                    l -> l.getTags().contains(CaravanService.TAG) && l.isLeashed()).size(), CaravanService.LLAMAS, "two llamas on leads");
            helper.assertTrue(!trader.getOffers().isEmpty(), "and it trades");
            CaravanService.dematerialize(level, c);
            helper.assertTrue(level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, box,
                    e -> e.getTags().contains(CaravanService.TAG) && !e.isRemoved()).isEmpty(), "out of sight it packs up");

            c.traveled = Math.sqrt(a.distSqr(bPos));
            c.updated = now;
            CaravanService.tick(server, data, c, now);
            helper.assertFalse(data.caravans.contains(c), "it arrives");
            helper.assertTrue(n == null || to.heard.contains(n.id), "and brings the news with it");
            helper.assertTrue(to.tradesThisWeek(com.middlemanagement.util.Days.gameDay(server)) >= 6, "it counts as trade");

            TownData.Caravan lost = CaravanService.depart(server, data, from, to);
            WanderingTrader t2 = CaravanService.materialize(level, lost, from, to, at);
            CaravanService.lose(level, data, lost, t2.blockPosition());
            helper.assertFalse(data.caravans.contains(lost), "a caravan whose trader dies is lost");
            helper.assertTrue(data.news.stream().anyMatch(x -> x.kind.equals(NewsService.CARAVAN_LOST) && x.subject.equals(from.name(server))),
                    "and that's news");
            t2.discard();
            for (var e : level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new AABB(at).inflate(32), e -> e.getTags().contains(CaravanService.TAG))) e.discard();
        } finally {
            data.news.removeIf(x -> x.subject.equals(from.name(server)) || (n != null && x.id == n.id));
            data.removeTown(from);
            data.removeTown(to);
        }
        helper.succeed();
    }
}
