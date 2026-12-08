package com.middlemanagement.gametest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.middlemanagement.MiddleManagement;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.town.Builds;
import com.middlemanagement.town.MarketDayService;
import com.middlemanagement.town.RequestService;
import com.middlemanagement.town.TownData;
import com.middlemanagement.town.TownService;
import com.middlemanagement.town.TownWatch;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.Reader;
import java.nio.file.Files;
import java.util.List;

/** Round 21: the market square, notice board requests, market day and festivals. */
@GameTestHolder(MiddleManagement.MODID)
@PrefixGameTestTemplate(false)
public class VillageLifeGameTests {
    private static BlockPos faraway(GameTestHelper helper, int dx, int dz) {
        ServerLevel level = helper.getLevel();
        BlockPos base = helper.absolutePos(BlockPos.ZERO).offset(dx, 0, dz);
        for (int cx = -4; cx <= 4; cx++) {
            for (int cz = -4; cz <= 4; cz++) level.getChunk((base.getX() >> 4) + cx, (base.getZ() >> 4) + cz);
        }
        return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, base);
    }

    @GameTest(template = "test_pad", batch = "round21")
    public static void requestsPostHandInAndPay(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos bell = faraway(helper, 7000, 3000);
        TownData data = TownData.get(level.getServer());
        TownData.Town town = data.addTown(level.dimension(), bell, 0);
        try {
            RequestService.refresh(level.getServer(), data, town, level.getRandom());
            var notes = RequestService.notes(town);
            helper.assertValueEqual(notes.size(), RequestService.MAX, "a fresh board has three notes");
            for (Tag t : notes) {
                CompoundTag n = (CompoundTag) t;
                helper.assertTrue(RequestService.VARIANTS.containsKey(n.getString("kind")), "a known kind: " + n.getString("kind"));
                helper.assertTrue(n.getInt("need") > 0 && n.getInt("emeralds") > 0, "it asks for something and pays");
            }
            // A delivery: 10 wheat for 3 emeralds.
            notes.clear();
            CompoundTag wheat = new CompoundTag();
            wheat.putInt("id", 900);
            wheat.putString("kind", RequestService.DELIVER);
            wheat.putString("item", "minecraft:wheat");
            wheat.putInt("need", 10);
            wheat.putInt("emeralds", 3);
            notes.add(wheat);
            ServerPlayer player = TestPlayers.mock(helper);
            player.getInventory().add(new ItemStack(Items.WHEAT, 6));
            helper.assertValueEqual(RequestService.handIn(player, data, town, 900), 6, "hands in what you carry");
            helper.assertTrue(!wheat.getBoolean("done"), "not done at 6 of 10");
            player.getInventory().add(new ItemStack(Items.WHEAT, 20));
            helper.assertValueEqual(RequestService.handIn(player, data, town, 900), 4, "only what's still needed");
            helper.assertTrue(wheat.getBoolean("done"), "done at 10");
            int emeralds = 0, wheatLeft = 0;
            for (ItemStack s : player.getInventory().items) {
                if (s.is(Items.EMERALD)) emeralds += s.getCount();
                if (s.is(Items.WHEAT)) wheatLeft += s.getCount();
            }
            helper.assertValueEqual(emeralds, 3, "the helper is paid");
            helper.assertValueEqual(wheatLeft, 16, "and keeps the rest of the wheat");
            helper.assertTrue(town.tradesThisWeek(com.middlemanagement.util.Days.gameDay(level.getServer())) >= RequestService.TRADE_CREDIT, "it counts toward prosperity");
            // A hunt split between helpers pays each by their share.
            CompoundTag hunt = new CompoundTag();
            hunt.putInt("id", 901);
            hunt.putString("kind", RequestService.HUNT);
            hunt.putInt("need", 4);
            hunt.putInt("emeralds", 8);
            notes.add(hunt);
            ServerPlayer other = TestPlayers.mock(helper);
            RequestService.progress(level.getServer(), data, town, hunt, player, 3);
            RequestService.progress(level.getServer(), data, town, hunt, other, 5);
            helper.assertTrue(hunt.getBoolean("done") && hunt.getInt("progress") == 4, "done, and counted no further");
            int otherPay = 0;
            for (ItemStack s : other.getInventory().items) if (s.is(Items.EMERALD)) otherPay += s.getCount();
            helper.assertValueEqual(otherPay, 2, "a quarter of the work, a quarter of the pay");
            player.discard();
            other.discard();
        } finally {
            data.removeTown(town);
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad", batch = "round21")
    public static void marketDayAndFestivals(GameTestHelper helper) {
        helper.assertTrue(MarketDayService.isMarketDay(0) && MarketDayService.isMarketDay(14) && !MarketDayService.isMarketDay(3), "every seventh day");
        helper.assertValueEqual(MarketDayService.daysToMarket(5), 2, "two days to go");
        helper.assertValueEqual(MarketDayService.daysToMarket(7), 0, "today");
        ServerLevel level = helper.getLevel();
        BlockPos bell = faraway(helper, 7200, 3300);
        TownData data = TownData.get(level.getServer());
        TownData.Town town = data.addTown(level.dimension(), bell, 0);
        try {
            BlockPos origin = bell.offset(4, 0, 4);
            for (BlockPos p : BlockPos.betweenClosed(origin.offset(-1, -3, -1), origin.offset(14, -1, 12))) level.setBlock(p, Blocks.STONE.defaultBlockState(), 2);
            for (BlockPos p : BlockPos.betweenClosed(origin.offset(-1, 0, -1), origin.offset(14, 5, 12))) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
            for (Builds.Place p : Builds.plan(Builds.MARKET, origin, Direction.NORTH, "oak", 5L)) level.setBlock(p.pos(), p.state(), 2);
            town.market = true;
            town.marketAt = origin;
            town.marketFacing = Direction.NORTH;
            boolean board = false;
            for (BlockPos p : BlockPos.betweenClosed(origin.offset(-14, 0, -14), origin.offset(14, 3, 14))) {
                if (level.getBlockState(p).is(ModBlocks.NOTICE_BOARD.get())) board = true;
            }
            helper.assertTrue(board, "the market square has a notice board");

            MarketDayService.startFestival(level, data, town, "dragon", "Steve", 0);
            helper.assertTrue(MarketDayService.festival(town) != null, "the festival is on");
            int cakes = 0;
            for (BlockPos p : BlockPos.betweenClosed(origin.offset(-14, 0, -14), origin.offset(14, 3, 14))) {
                if (level.getBlockState(p).is(Blocks.CAKE)) cakes++;
            }
            helper.assertTrue(cakes >= 2, "with cakes on the feast tables (" + cakes + ")");
            helper.assertTrue(MarketDayService.discount(level.getServer(), town) >= MarketDayService.FESTIVAL_DISCOUNT, "and 10% off");
            MarketDayService.endFestival(level, data, town);
            cakes = 0;
            for (BlockPos p : BlockPos.betweenClosed(origin.offset(-14, 0, -14), origin.offset(14, 3, 14))) {
                if (level.getBlockState(p).is(Blocks.CAKE)) cakes++;
            }
            helper.assertValueEqual(cakes, 0, "the tables go back in afterwards");
            helper.assertTrue(MarketDayService.festival(town) == null, "and the festival is over");
        } finally {
            data.removeTown(town);
        }
        helper.succeed();
    }

    /** Requests done earn titles up to Thane, which take a little off prices and pay a gift. */
    @GameTest(template = "test_pad", batch = "round21")
    public static void titlesUpToThane(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos bell = faraway(helper, 7400, 3600);
        TownData data = TownData.get(level.getServer());
        TownData.Town town = data.addTown(level.dimension(), bell, 0);
        try {
            java.util.UUID id = java.util.UUID.randomUUID();
            helper.assertValueEqual(RequestService.title(town, id), 0, "a stranger at first");
            RequestService.addFame(level.getServer(), town, id, "Alex");
            helper.assertValueEqual(RequestService.title(town, id), 1, "a friend after one request");
            for (int i = 0; i < 9; i++) RequestService.addFame(level.getServer(), town, id, "Alex");
            helper.assertValueEqual(RequestService.title(town, id), RequestService.TITLES.length - 1, "Thane after ten");
            helper.assertValueEqual(RequestService.titleDiscount(town, id), 15, "15% off for the Thane");
            helper.assertValueEqual(town.extra.getCompound("owed").getInt(id.toString()), RequestService.THANE_GIFT, "and a gift waiting");
            helper.assertTrue(RequestService.thanes(town).contains("Alex"), "the village knows its Thane");
            helper.assertTrue(MarketDayService.festival(town) != null, "and throws a festival");
            MarketDayService.endFestival(level, data, town);
        } finally {
            data.removeTown(town);
        }
        helper.succeed();
    }

    /** Every village keeps a watch with names; the company takes the watch over with the village. */
    @GameTest(template = "test_pad", batch = "round21")
    public static void villageWatchAndNames(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos bell = faraway(helper, 7600, 3900);
        TownData data = TownData.get(level.getServer());
        TownData.Town town = data.addTown(level.dimension(), bell, 0);
        try {
            helper.assertValueEqual(TownWatch.wanted(10), 2, "two on watch in a struggling village");
            helper.assertValueEqual(TownWatch.wanted(90), 4, "four in a grand one");
            com.middlemanagement.npc.GuardEntity g = TownWatch.spawn(level, town);
            helper.assertTrue(g != null && g.isWatch(), "a watch guard turns up");
            helper.assertTrue(g.getCustomName() != null && g.getCustomName().getString().startsWith("Sentry "), "with a name: " + g.getCustomName());
            helper.assertValueEqual(g.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE).getBaseValue(), 6.0, "as strong as the company's");
            TownWatch.enlist(g);
            helper.assertTrue(!g.isWatch() && g.getCustomName().getString().startsWith("Officer "), "and the company signs them up, name and all");
            net.minecraft.world.entity.npc.Villager v = net.minecraft.world.entity.EntityType.VILLAGER.create(level);
            v.moveTo(bell.getX() + 0.5, bell.getY(), bell.getZ() + 0.5);
            level.addFreshEntity(v);
            helper.assertTrue(v.hasCustomName(), "every villager has a name");
            v.discard();
            g.discard();
        } finally {
            data.removeTown(town);
        }
        helper.succeed();
    }

    /** Every note a board can show has its words, and every signer has a name. */
    @GameTest(template = "test_pad", batch = "round21")
    public static void everyNoteIsWritten(GameTestHelper helper) {
        JsonObject lang;
        try (Reader r = Files.newBufferedReader(ModList.get().getModFileById(MiddleManagement.MODID).getFile()
                .findResource("assets", MiddleManagement.MODID, "lang", "en_us.json"))) {
            lang = JsonParser.parseReader(r).getAsJsonObject();
        } catch (Exception ex) {
            helper.fail("can't read en_us.json: " + ex);
            return;
        }
        for (var e : RequestService.VARIANTS.entrySet()) {
            for (int i = 0; i < e.getValue(); i++) {
                helper.assertTrue(lang.has("middlemanagement.request." + e.getKey() + "." + i), "note text " + e.getKey() + "." + i);
            }
            helper.assertTrue(!lang.has("middlemanagement.request." + e.getKey() + "." + e.getValue()), "no unused note text past " + e.getKey());
        }
        for (List<String> signers : RequestService.SIGNERS.values()) {
            for (String s : signers) helper.assertTrue(lang.has("middlemanagement.request.from." + s), "signer " + s);
        }
        for (RequestService.Need n : RequestService.NEEDS) {
            if (n.item().startsWith("#")) {
                helper.assertTrue(lang.has("middlemanagement.request.tag." + n.item().substring(1).replace(':', '.')), "a name for " + n.item());
            }
        }
        for (String k : List.of("dragon", "wither", "warden", "elder_guardian", "herobrine", "management", "grand", "thane")) {
            helper.assertTrue(lang.has("middlemanagement.festival.reason." + k), "a reason to party: " + k);
        }
        helper.assertTrue(TownService.STEADY > 0, "sanity");
        helper.succeed();
    }
}
