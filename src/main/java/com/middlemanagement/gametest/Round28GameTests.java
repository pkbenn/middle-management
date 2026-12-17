package com.middlemanagement.gametest;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.places.Enlistment;
import com.middlemanagement.places.GoopHamletFeature;
import com.middlemanagement.places.HomeLandmarks;
import com.middlemanagement.places.HomeRecordItem;
import com.middlemanagement.places.MotherPool;
import com.middlemanagement.places.MotherPoolFeature;
import com.middlemanagement.places.RecruitmentHallFeature;
import net.minecraft.server.level.ServerPlayer;
import com.middlemanagement.places.GoopVillagerEntity;
import com.middlemanagement.places.Places;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(MiddleManagement.MODID)
@PrefixGameTestTemplate(false)
public class Round28GameTests {
    @GameTest(template = "test_pad", batch = "platform_aGoopHamletHasItsBellAndItsPeople")
    public static void aGoopHamletHasItsBellAndItsPeople(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = TestPlatforms.platform(helper, 100, 20);
        for (int dx = -32; dx <= 32; dx += 16) for (int dz = -32; dz <= 32; dz += 16) level.getChunk(at.offset(dx, 0, dz));
        BlockPos centre = at.atY(level.getHeight(Heightmap.Types.WORLD_SURFACE, at.getX(), at.getZ()));
        GoopHamletFeature.build(level, centre, level.getRandom(), true);
        AABB area = new AABB(centre).inflate(GoopHamletFeature.RADIUS + 2);
        try {
            helper.assertTrue(level.getBlockState(centre.above()).is(Blocks.BELL), "a bell in the square");
            long beds = BlockPos.betweenClosedStream(area).filter(p -> level.getBlockState(p).is(Blocks.WHITE_BED)).count();
            helper.assertTrue(beds >= 8, "four or more houses with their beds made, found " + beds / 2);
            long chests = BlockPos.betweenClosedStream(area).filter(p -> level.getBlockState(p).is(Blocks.CHEST)).count();
            helper.assertTrue(chests == 1, "one chest of what's left, found " + chests);
            long wheat = BlockPos.betweenClosedStream(area).filter(p -> level.getBlockState(p).is(Places.PALE_CROP.get())).count();
            helper.assertTrue(wheat >= 10, "a field of pale wheat, found " + wheat);
            var folk = level.getEntitiesOfClass(GoopVillagerEntity.class, area);
            helper.assertTrue(folk.size() >= 3, "three or more goop villagers, found " + folk.size());
            var offers = folk.get(0).getOffers();
            helper.assertTrue(offers.stream().anyMatch(o -> o.getResult().is(Places.HOME_OFFICE_BOND.get()))
                    && offers.stream().anyMatch(o -> o.getResult().is(Places.HOME_RECORD.get())), "they trade bonds and records for goop");
            helper.assertFalse(folk.get(0).removeWhenFarAway(1000), "and they stay put");
        } finally {
            level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, area, m -> m.getType() == Places.GOOP_VILLAGER.get()
                    || m.getType() == com.middlemanagement.registry.ModEntities.LIVING_GOOP.get()).forEach(m -> m.discard());
        }
        TestPlatforms.succeed(helper, 100, 20);
    }

    @GameTest(template = "test_pad")
    public static void theLandmarksSitWestToEast(GameTestHelper helper) {
        for (long seed : new long[] {0L, 42L, -7L, 123456789L}) {
            BlockPos cabin = HomeLandmarks.cabin(seed), breach = HomeLandmarks.breach(seed);
            helper.assertTrue(cabin.getX() < -500, "the cabin is out west: " + cabin);
            double front = HomeLandmarks.frontX(seed, breach.getZ());
            helper.assertTrue(cabin.getX() < front && front + 100 < breach.getX() - HomeLandmarks.BREACH_R, "the front lies between the cabin and the Breach");
            helper.assertTrue(breach.equals(HomeLandmarks.breach(seed)), "and they never move for a world");
        }
        helper.assertTrue(HomeRecordItem.PAGES == 10, "ten records to find");
        helper.succeed();
    }

    @GameTest(template = "test_pad", batch = "platform_theFoundersCabinHasHisPortalAndShrine")
    public static void theFoundersCabinHasHisPortalAndShrine(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = TestPlatforms.platform(helper, 130, 20);
        for (int dx = -32; dx <= 32; dx += 16) for (int dz = -32; dz <= 32; dz += 16) level.getChunk(at.offset(dx, 0, dz));
        BlockPos step = at.atY(level.getHeight(Heightmap.Types.WORLD_SURFACE, at.getX(), at.getZ()));
        HomeLandmarks.buildCabin(level, step, level.getRandom());
        AABB area = new AABB(step).inflate(13);
        helper.assertTrue(count(level, area, Blocks.OBSIDIAN) + count(level, area, Blocks.CRYING_OBSIDIAN) >= 14, "a portal frame by the cabin");
        helper.assertTrue(count(level, area, Blocks.GOLD_BLOCK) == 9 && count(level, area, Blocks.REDSTONE_TORCH) >= 4, "and the shrine");
        helper.assertTrue(count(level, area, Blocks.SNOW) > 50, "snow on the ground");
        helper.assertTrue(count(level, area, Blocks.CHEST) == 1, "a chest of his notes");
        TestPlatforms.succeed(helper, 130, 20);
    }

    @GameTest(template = "test_pad", batch = "platform_theRecruitmentHallInterviewsYou")
    public static void theRecruitmentHallInterviewsYou(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = TestPlatforms.platform(helper, 160, 20);
        for (int dx = 0; dx <= 32; dx += 16) for (int dz = 0; dz <= 16; dz += 16) level.getChunk(at.offset(dx, 0, dz));
        BlockPos base = at.atY(level.getHeight(Heightmap.Types.WORLD_SURFACE, at.getX(), at.getZ()));
        BlockPos terminal = RecruitmentHallFeature.build(level, base, level.getRandom());
        helper.assertTrue(level.getBlockState(terminal).is(Places.ENLISTMENT_TERMINAL.get()), "a terminal at the end of the hall");
        ServerPlayer eager = TestPlayers.survivor(helper), refuser = TestPlayers.survivor(helper);
        try {
            for (ServerPlayer p : new ServerPlayer[] {eager, refuser}) p.teleportTo(level, terminal.getX() + 0.5, terminal.getY(), terminal.getZ() + 2.5, 0, 0);
            Enlistment.start(eager, terminal);
            for (int q = 0; q < Enlistment.QUESTIONS; q++) Enlistment.answer(eager, 0);
            helper.assertTrue(eager.getInventory().countItem(Places.HOME_OFFICE_BOND.get()) == Enlistment.BONUS_BONDS, "the eager get a signing bonus");
            helper.assertTrue(Enlistment.done(eager, terminal), "once per hall");
            Enlistment.start(refuser, terminal);
            for (int q = 0; q < Enlistment.QUESTIONS; q++) Enlistment.answer(refuser, 2);
            var recruiters = level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, refuser.getBoundingBox().inflate(6),
                    m -> m.getType() == com.middlemanagement.registry.ModEntities.GOOPIFIED_ZOMBIE.get());
            helper.assertTrue(recruiters.size() == Enlistment.RECRUITERS, "refusing sends the recruiters, found " + recruiters.size());
            recruiters.forEach(m -> m.discard());
        } finally {
            level.getServer().getPlayerList().remove(eager);
            level.getServer().getPlayerList().remove(refuser);
        }
        TestPlatforms.succeed(helper, 160, 20);
    }

    @GameTest(template = "test_pad")
    public static void theMotherPoolLetsYouTakeTwice(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer p = TestPlayers.survivor(helper);
        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
        try {
            helper.assertFalse(MotherPool.took(p, at), "one bucket is fine");
            helper.assertFalse(MotherPool.took(p, at), "two is fine");
            helper.assertTrue(MotherPool.took(p, at), "three and it rises");
            var goop = level.getEntitiesOfClass(com.middlemanagement.ending.LivingGoopEntity.class, new AABB(at).inflate(8));
            helper.assertTrue(goop.size() == MotherPool.SWARM + 1, "a swarm and something big, found " + goop.size());
            helper.assertTrue(goop.stream().allMatch(g -> g.angryAt(p)), "all of it angry at you");
            goop.forEach(g -> g.discard());
        } finally {
            level.getServer().getPlayerList().remove(p);
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad", batch = "platform_aMotherPoolHoldsItsGoop")
    public static void aMotherPoolHoldsItsGoop(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = TestPlatforms.platform(helper, 190, 20);
        for (int dx = -16; dx <= 16; dx += 16) for (int dz = -16; dz <= 16; dz += 16) level.getChunk(at.offset(dx, 0, dz));
        BlockPos centre = at.atY(level.getHeight(Heightmap.Types.WORLD_SURFACE, at.getX(), at.getZ()));
        MotherPoolFeature.build(level, centre, level.getRandom(), false);
        helper.assertTrue(level.getFluidState(centre.below()).is(com.middlemanagement.goop.GoopFluids.ENRICHED.get()), "enriched goop in the middle");
        TestPlatforms.succeed(helper, 190, 20);
    }

    @GameTest(template = "test_pad", batch = "platform_aGuardPostHasItsChest")
    public static void aGuardPostHasItsChest(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = TestPlatforms.platform(helper, 220, 20);
        level.getChunk(at);
        BlockPos floor = at.atY(level.getHeight(Heightmap.Types.WORLD_SURFACE, at.getX(), at.getZ()));
        HomeLandmarks.post(level, floor, level.getRandom());
        helper.assertTrue(level.getBlockState(floor.offset(1, 0, 1)).is(Blocks.CHEST), "a chest in the post");
        TestPlatforms.succeed(helper, 220, 20);
    }

    private static long count(ServerLevel level, AABB area, net.minecraft.world.level.block.Block block) {
        return BlockPos.betweenClosedStream(area).filter(p -> level.getBlockState(p).is(block)).count();
    }

    @GameTest(template = "test_pad")
    public static void theTransferRequestIsSoldAtLevelNine(GameTestHelper helper) {
        var item = Places.HOME_TRANSFER.get();
        helper.assertValueEqual(com.middlemanagement.economy.ShopRules.check(item, 8, 65536, java.util.Map.of(), java.util.Set.of()),
                com.middlemanagement.economy.ShopRules.Verdict.GATED, "not before Level 9");
        helper.assertValueEqual(com.middlemanagement.economy.ShopRules.check(item, 9, 65536, java.util.Map.of(), java.util.Set.of()),
                com.middlemanagement.economy.ShopRules.Verdict.OK, "on the shelf at Level 9");
        helper.assertFalse(new net.minecraft.world.item.ItemStack(item).isDamageableItem(), "and it never wears out");
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void paleWheatOnlyGrowsInThePale(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos soil = helper.absolutePos(new BlockPos(1, 1, 1));
        level.setBlockAndUpdate(soil, Blocks.FARMLAND.defaultBlockState());
        level.setBlockAndUpdate(soil.above(), Places.PALE_CROP.get().defaultBlockState());
        for (int i = 0; i < 200; i++) {
            BlockState s = level.getBlockState(soil.above());
            s.randomTick(level, soil.above(), level.getRandom());
        }
        helper.assertTrue(level.getBlockState(soil.above()).getValue(com.middlemanagement.places.PaleCropBlock.AGE) == 0, "nothing grows outside the Pale");
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void aCompanyCardCashesInAtTheDesk(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer p = TestPlayers.survivor(helper);
        try {
            var data = com.middlemanagement.career.CareerService.get(p);
            data.hired = true;
            long before = data.credits;
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, com.middlemanagement.places.CompanyCardItem.of(500_000));
            helper.assertTrue(com.middlemanagement.places.CompanyCardItem.cashIn(p), "the desk takes it");
            helper.assertTrue(data.credits - before == 500_000, "and the balance moves over");
            helper.assertTrue(p.getMainHandItem().isEmpty(), "the card is used up");
        } finally {
            level.getServer().getPlayerList().remove(p);
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void packLootSkipsWhatIsNotInstalled(GameTestHelper helper) {
        var list = java.util.List.of(
                new com.middlemanagement.places.PackLootModifier.Entry(net.minecraft.resources.ResourceLocation.parse("minecraft:nether_star"), 1, 1, 1),
                new com.middlemanagement.places.PackLootModifier.Entry(net.minecraft.resources.ResourceLocation.parse("nosuchmod:nothing"), 1, 1, 1));
        helper.assertTrue(com.middlemanagement.places.PackLootModifier.available(list).size() == 1, "only installed items count");
        helper.succeed();
    }
}
